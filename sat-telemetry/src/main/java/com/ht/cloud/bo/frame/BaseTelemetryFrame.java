package com.ht.cloud.bo.frame;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.HealthCheckMessageBO;
import com.ht.cloud.bo.param.ProtocolParam;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BCustomizedParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.CustomizedParamHandleTypeEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.factory.CustomizedParamDataFactory;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;

/**
 * @program: sat_manager
 * @description: 遥测帧接口
 * @author: JiachengLai
 * @create: 2021-01-07
 **/
@Slf4j
@Data
public abstract class BaseTelemetryFrame {
    /**
     * 遥测帧所属卫星id
     */
    public Long satelliteId;

    /**
     * 遥测帧所属卫星中文名
     */
    public String satelliteCnName;

    /**
     * 遥测帧解包
     */
    public abstract void unpack() throws Exception;

    /**
     * 根据正则提取字段
     */
    public abstract void extract();

    /**
     * 有时候无法判断数据到底是加密的还是解密的，需要配合校验数据正确性才能判断出来
     */
    public abstract Boolean decryptAndVerify();

    /**
     * 遥测帧解扰（去双字节异或加扰处理等）
     */
    public abstract void decrypt();

    /**
     * 校验数据正确性
     */
    public abstract boolean verify();

    /**
     * 获取用于计算checkSum的数据
     */
    public abstract void getCalcCheckSumData();

    /**
     * 计算checkSum确认数据完整性正确性
     */
    public abstract void calcCheckSum();

    /**
     * 判断遥测帧连续性
     */
    public abstract Boolean checkContinuous();

    /**
     * 当遥测帧连续时进行操作
     */
    public abstract void doIfContinuous();

    /**
     * 判断帧数据域中是否无数据包WebSocketMessage
     */
    public abstract Boolean checkPackageDataEmpty();

    /**
     * 获取遥测帧中遥测包
     */
    public abstract void getTelemetryPackage();

    /**
     * 输出遥测帧解析出的遥测包
     */
    public abstract void printTelemetryPackages();

    /**
     * 解析遥测包
     */
    public abstract HealthCheckMessageBO unpackPackages();

    /**
     * 生产自定义遥测参数
     */
    public List<BParamData> produceCustomizedParamDatas(BSatellite satellite, ProtocolParam.ParamDataConfig paramDataConfig) {
        List<BParamData> paramDatas = Collections.synchronizedList(new ArrayList<>());

        /* 获取自定义遥测参数 */
        List<BCustomizedParam> customizedParams = ServiceUtil.getCustomRedisService().getBCustomizedParams(satelliteId);
        if (CollectionUtil.isEmpty(customizedParams)) {
            return paramDatas;
        }

        /* 开始解析自定义遥测参数 */
        CountDownLatch countDownLatch = new CountDownLatch(customizedParams.size());
        customizedParams.forEach(param -> {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                if (CustomizedParamHandleTypeEnum.PROTOCOL.equals(param.getHandleType())) {
                    countDownLatch.countDown();
                    return;
                }

                try {
                    BParamData paramData = CustomizedParamDataFactory.produce(satellite, param, paramDataConfig);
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

        return paramDatas;
    }

    /**
     * 缓存遥测帧数据
     */
    public void cacheTelemetryFrame(SuSatTypeTelemetryFrame frame) {
        /* 仅仅缓存需要使用的字段提升性能 */
        SuSatTypeTelemetryFrame cacheFrame = new SuSatTypeTelemetryFrame();
        cacheFrame.setFrameCount(frame.getFrameCount());
        cacheFrame.setRemainingData(frame.getRemainingData());
        cacheFrame.setFrameInsertTime(frame.getFrameInsertTime());

        ServiceUtil.serviceUtil.redisService.hSet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, frame.getSatelliteId()),
                "telemetryFrame",
                JacksonUtil.toJsonString(cacheFrame));
    }

    /**
     * 发送健康判读消息
     *
     * @param frameMessage 用于健康判读的参数/遥测帧消息
     */
    public void sendHealthCheckMessage(HealthCheckMessageBO frameMessage) {
        String satelliteId = frameMessage.getSatelliteId().toString();
        ServiceUtil.serviceUtil.rocketMQService.syncSendOrderly(RocketMQGlobalConstant.TOPIC_PARAM_DATA_HEALTH_MSG.concat(satelliteId), frameMessage);
    }

    /**
     * 校验遥测帧是否重复
     * true-重复 false-不重复
     *
     * @param satelliteId 卫星ID
     * @param frame       遥测帧内容
     */
    public Boolean isDuplicated(Long satelliteId, String frame) {
        Object unpackedFlag = ServiceUtil.serviceUtil.redisService.hGet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_UNPACKED_FRAME, satelliteId), frame);
        int frameExpireTime = Integer.parseInt(ServiceUtil.serviceUtil.redisService.get(RedisGlobalConstant.STRING_SMC_TELEMETRY_FRAME_EXPIRE_TIME).toString());
        if (ObjectUtil.isNotNull(unpackedFlag)) {
            /* 重新计时 */
            ServiceUtil.serviceUtil.redisService.hSet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_UNPACKED_FRAME, satelliteId), frame, 1, frameExpireTime);
            return true;
        }
        /* 记录已解析帧 */
        ServiceUtil.serviceUtil.redisService.hSet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_UNPACKED_FRAME, satelliteId), frame, 1, frameExpireTime);
        return false;
    }
}
