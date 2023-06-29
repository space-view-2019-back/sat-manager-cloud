package com.ht.cloud.bo.frame;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.HealthCheckMessageBO;
import com.ht.cloud.bo.param.factory.CustomizedParamDataFactory;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.CustomizedParamHandleTypeEnum;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.impl.CacheService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.vo.FrameUnpackResult;
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description: 遥测帧对象公共父类
 * @author: JiachengLai
 * @create: 2021-01-07
 **/
@Data
@Slf4j
public abstract class BaseTelemetryFrame {

    /**
     * 遥测帧数据(hex)
     */
    protected String frame;

    /**
     * 遥测帧所属卫星id
     */
    protected Long satelliteId;

    /**
     * 遥测帧所属卫星
     */
    protected BSatellite satellite;

    /**
     * 遥测帧所属卫星中文名
     */
    protected String satelliteCnName;

    /**
     * 遥测帧解析配置
     */
    protected TelemetryParseConfig parseConfig;

    /**
     * 遗留给下一帧的数据域
     */
    protected String leftData;

    /**
     * 帧计数
     */
    protected Integer frameCount;

    /**
     * 星上时间
     */
    protected LocalDateTime satelliteTime;

    /**
     * 插入时间
     */
    protected LocalDateTime insertTime;

    /**
     * 遥测帧所属任务id
     */
    protected Long taskId;

    /**
     * 遥测帧延遥标识
     */
    protected DelayFlagEnum delayFlag;

    /**
     * 遥测帧是否正确
     */
    protected Boolean valid = true;

    /**
     * 遥测帧解包
     */
    public abstract FrameUnpackResult unpack() throws Exception;

    /**
     * 解析遥测包
     *
     * @return
     */
    public abstract FrameUnpackResult unpackPackages();

    public BaseTelemetryFrame(BSatellite satellite, TelemetryParseConfig parseConfig, String frameHex) {
        this.satelliteId = satellite.getId();
        this.delayFlag = DelayFlagEnum.NORMAL;

        /* 设置遥测帧解析配置 */
        this.parseConfig = parseConfig;
        if (parseConfig.getFrameInsertTime() == null) {
            LocalDateTime now = LocalDateTime.now();
            this.parseConfig.setFrameInsertTime(now);
        }
        this.insertTime = parseConfig.getFrameInsertTime();
        this.taskId = parseConfig.getTelemetryPlanId();

        /* 获取当前星详情与解析规则 */
        this.satellite = satellite;
        this.satelliteCnName = satellite.getCnName();

        /* 设置帧数据 */
        this.frame = frameHex;

        /* 输出解析日志 */
        log.info("[{}]：卫星[{}]开始遥测帧解析[{}]", parseConfig.getDataTypeEnum().getDesc(), this.satelliteCnName, frameHex);
    }

    /**
     * 生产自定义遥测参数
     */
    public List<BPackageData> produceCustomizedParamDatas(
            LocalDateTime satelliteTime, LocalDateTime insertTime, Long taskId) {
        /* 获取自定义遥测参数 */
        List<BCustomizedParam> customizedParams = CacheService.getCustomizedParam(satelliteId);
        if (CollectionUtil.isEmpty(customizedParams)) {
            return new ArrayList<>();
        }
        List<BParamData> paramDatas = Collections.synchronizedList(new ArrayList<>());

        /* 开始解析自定义遥测参数 */
        CountDownLatch countDownLatch = new CountDownLatch(customizedParams.size());
        customizedParams.forEach(param -> {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                if (CustomizedParamHandleTypeEnum.PROTOCOL.equals(param.getHandleType())) {
                    countDownLatch.countDown();
                    return;
                }
                try {
                    CustomizedParamDataFactory factory = CacheService.getCustomizedParamDataFactory(param.getId());
                    BParamData paramData = factory.produce(param.getHandleType(), satelliteTime, insertTime, taskId);
                    if (ObjectUtil.isNotNull(paramData)) {
                        paramDatas.add(paramData);
                    }
                } catch (Exception e) {
                    log.error(String.format("自定义参数：[%s]%s解析失败！", param.getParaCode(), param.getParaName()), e);
                } finally {
                    countDownLatch.countDown();
                }
            });
        });

        try {
            countDownLatch.await();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        List<BPackageData> packageDataList = new ArrayList<>();
        /*   如果存在自定义参数 ,按包聚合  */
        if (CollectionUtil.isNotEmpty(paramDatas)) {
            Map<Long, List<BParamData>> paramDataMap = paramDatas.stream().collect(Collectors.groupingBy(BParamData::getPackageId));
            paramDataMap.forEach((packageId, paramDataList) -> {
                BCustomizedPackage customizedPackage = CacheService.getCustomizedPackage(packageId);
                if (customizedPackage != null) {
                    BParamData firstParamData = paramDataList.get(0);
                    BPackageData pkgData = new BPackageData();
                    pkgData.setSatelliteTime(firstParamData.getSatelliteTime());
                    pkgData.setDelayFlag(firstParamData.getDelayFlag());
                    pkgData.setPackageId(customizedPackage.getId());
                    pkgData.setBPackage(BPackage.convertBCustomizedPackage(customizedPackage));
                    pkgData.setSatelliteId(firstParamData.getSatelliteId());
                    pkgData.setTaskId(parseConfig.getTelemetryPlanId());
                    pkgData.setInsertTime(firstParamData.getInsertTime());
                    pkgData.setValidFlag(Boolean.TRUE);
                    pkgData.setParamDataList(paramDataList);
                    packageDataList.add(pkgData);
                }
            });
        }
        return packageDataList;
    }

    /**
     * 发送健康判读消息
     *
     * @param frameMessage 用于健康判读的参数/遥测帧消息
     */
    public void sendHealthCheckMessage(HealthCheckMessageBO frameMessage) {
        TimeInterval timer = DateUtil.timer(true);
        timer.start("发送健康判读消息计时");
        String satelliteId = frameMessage.getSatelliteId().toString();
        ServiceUtil.util.rocketMQService.syncSendOrderly(RocketMQGlobalConstant.TOPIC_PARAM_DATA_HEALTH_MSG.concat(satelliteId), frameMessage);
        log.info(String.format("发送健康判读:%s ms", DateUtil.nano2ms(timer.interval("发送健康判读消息计时"))));
    }

    /**
     * 校验遥测帧是否重复
     * true-重复 false-不重复
     *
     * @param satelliteId 卫星ID
     * @param frame       遥测帧内容
     */
    public static Boolean isDuplicated(Long satelliteId, String frame) {
        if (CacheService.isFrameExist(satelliteId, frame)) {
            return true;
        }
        CacheService.recordFrame(satelliteId, frame);
        return false;
    }


    /**
     * 创建BFrameData
     */
    public BFrameData makeBFrameData() {
        return new BFrameData(
                this.frame, this.frameCount,
                this.delayFlag.getType(), this.valid,
                this.satelliteTime, this.insertTime,
                this.satelliteId, this.taskId
        );
    }

    /**
     * 创建HealthCheckMessageBO
     */
    public HealthCheckMessageBO makeHealthCheckMessageBO(FrameUnpackResult unpackResult) {
        HealthCheckMessageBO frameMsg = new HealthCheckMessageBO();
        frameMsg.setSatelliteId(this.satelliteId);
        frameMsg.setPackageDataList(unpackResult.getPackageDataList());
        frameMsg.setDelayedPackageDataList(unpackResult.getDelayedPackageDataList());
        frameMsg.setSatelliteTime(this.satelliteTime);
        frameMsg.setFrameInsertTime(this.insertTime);
        frameMsg.setFrameData(unpackResult.getFrameData());
        frameMsg.setParseConfig(this.parseConfig);
        return frameMsg;
    }
}
