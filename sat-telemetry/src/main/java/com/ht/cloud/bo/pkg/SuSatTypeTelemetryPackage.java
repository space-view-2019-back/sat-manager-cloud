package com.ht.cloud.bo.pkg;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ht.cloud.bo.frame.SuSatTypeTelemetryFrame;
import com.ht.cloud.bo.param.ProtocolParam;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BPackage;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.enums.NumberSystemEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.utils.CacheUtil;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;

/**
 * @program: sat-manager-cloud
 * @description: 苏丹一号遥测包对象
 * @author: JiachengLai
 * @create: 2021-01-08
 **/

@Getter
@Setter
@Slf4j
public class SuSatTypeTelemetryPackage extends BaseTelemetryPackage {
    /* 包识别区 */
    private String version;                     // 版本号(Bin)
    private String type;                        // 类型，用于与遥控包区分(Bin)
    private String subHeaderSign;               // 副导头标识(Bin)

    /* 应用过程识别中包含字段 */
    private String packageContentType;          // 应用过程识别(包内容种类),二进制
    private String delayFlag;                   // 延时遥测标志(Bin)
    private String packageType;                 // 遥测包种类(Bin)

    /* 包顺序控制区 */
    private String groupSign;                   // 分组标志(Bin)
    private String packageCount;                // 包顺序计数(Bin)

    /* 包长 */
    private String packageLen;                  // 包长(Bin)

    /* 包数据域 */
    private String packageData;                 // 包数据域(Bin)

    /* 自定义参数 */
    private boolean isDelayed;                  // 是否是延遥,true-延时 false-实时
    private BPackage pkg;                       // 对应的遥测包
    private String satelliteCnName;             // 卫星中文名

    @JsonIgnore
    private SuSatTypeTelemetryFrame frame;      // 所属遥测帧
    List<BParam> params = new ArrayList<>();    // 遥测数据包中的参数表

    public SuSatTypeTelemetryPackage() {
    }

    @Override
    public List<BParamData> unpack(LocalDateTime paramInsertTime) {
        /* 根据遥测数据包类型获取相应的遥测数据包内参数表 */
        long satelliteId = this.frame.getSatelliteId();
        List<BParam> params = ServiceUtil.getCustomRedisService().getPkgParams(satelliteId, this.pkg.getPkgCode());
        if (CollectionUtil.isEmpty(params)) {
            log.error("{},无此类型包（{}）参数", satelliteCnName, this.pkg.getPkgCode());
            return new ArrayList<>();
        }

        /* 如果是固定遥测包，且所解析参数为星时，则将最新星时放到Redis中备用 */
        if (this.packageType.equals(this.frame.getFixedPackageCode())) {
            try {
                getSatelliteTime();
            } catch (Exception e) {
                log.error(String.format("[%s]获取星时失败！", satelliteCnName), e);
                return new ArrayList<>();
            }
        }

        /* 获取当时星时 */
        Object satelliteTimeJson = ServiceUtil.serviceUtil.redisService.hGet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, satelliteId), this.isDelayed ? "delayedSatelliteTime" : "satelliteTime");
        if (satelliteTimeJson == null) { // 若项目刚启动可能存在暂无延时遥测星时问题
            log.error("{},当前暂无delayedSatelliteTime，当前遥测帧延时遥测包已被丢弃！", satelliteCnName);
            return new ArrayList<>();
        }
        LocalDateTime satelliteTime = DateUtil.toLocalDateTime(satelliteTimeJson.toString(), "yyyy-MM-dd HH:mm:ss.SSS");

        /* 遥测包各参数解析 */
        int bParamListLength = params.size();
        List<BParamData> paramDataList = Collections.synchronizedList(new ArrayList<>());
        final CountDownLatch latch = new CountDownLatch(bParamListLength);

        // 提取一些参数解析公共配置
        LocalDateTime frameInsertTime = this.frame.getFrameInsertTime();
        Long telemetryPlanId = this.frame.getTelemetryPlanId();
        Boolean needHealthCheck = this.frame.getNeedHealthCheck();
        Boolean needCorrectTime = this.frame.getNeedCorrectTime();
        Boolean needPushByWebSocket = this.frame.getNeedPushByWebSocket();
        BParamData.SaveDataSource saveDataSource = BParamData.SaveDataSource.TD_ENGINE;

        for (int i = 0; i < bParamListLength; i++) {
            int finalI = i;
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                BParam bParam = params.get(finalI);
                try {
                    ProtocolParam.ParamDataConfig paramDataConfig = new ProtocolParam.ParamDataConfig(
                            this.isDelayed, satelliteTime, paramInsertTime, frameInsertTime,
                            telemetryPlanId, needCorrectTime, needHealthCheck, needPushByWebSocket, saveDataSource);

                    ProtocolParam protocolParam = ProtocolParam.make(this.frame.getSatellite(), bParam, this.packageData, NumberSystemEnum.BIN, paramDataConfig);
                    BParamData paramData = protocolParam.unpack();

                    if (ObjectUtil.isNotNull(paramData)) {
                        if (!this.isDelayed) {
                            // 仅缓存实遥数据
                            CacheUtil.cacheParamData(satelliteId, bParam.getId(), paramData);
                        }
                        paramDataList.add(paramData);
                    }
                } catch (Exception e) {
                    log.error(String.format("%s中参数%s解析异常", satelliteCnName, bParam.getParaCode()), e);
                } finally {
                    latch.countDown();
                }
            });
        }

        try {
            latch.await();
        } catch (Exception e) {
        }

        return paramDataList;
    }

    public void getSatelliteTime() throws Exception {
        /* 获取星时配置 */
        Long satelliteId = this.frame.getSatelliteId();
        ObjectNode packageConfig = this.frame.getPackageConfig();
        JsonNode satelliteTimeCode = packageConfig.get("星时参数代号");
        JsonNode satelliteTimeMillisecondCode = packageConfig.get("星时毫秒值参数代号");
        JsonNode baseTime = packageConfig.get("星时基准时间");
        if (satelliteTimeCode.isNull()) {
            throw new RuntimeException("packageConfig中未配置星时参数代号");
        }
        if (satelliteTimeMillisecondCode.isNull()) {
            throw new RuntimeException("packageConfig中未配置星时毫秒值参数代号");
        }
        if (baseTime.isNull()) {
            throw new RuntimeException("packageConfig中未配置星时基准时间");
        }
        /* 获取星时参数解析规则 */
        BParam secondParam = ServiceUtil.getCustomRedisService().getBParam(satelliteId, satelliteTimeCode.asText());
        String second = ProtocolParam.extractRawValue(this.packageData, NumberSystemEnum.BIN, secondParam);
        BParam millisecondParam = ServiceUtil.getCustomRedisService().getBParam(satelliteId, satelliteTimeMillisecondCode.asText());
        String millisecond = ProtocolParam.extractRawValue(this.packageData, NumberSystemEnum.BIN, millisecondParam);
        /* 获取当前星时 */
        LocalDateTime baseLocalDateTime = DateUtil.toLocalDateTime(baseTime.asText(), "yyyy-MM-dd HH:mm:ss");
        LocalDateTime satelliteTime = baseLocalDateTime
                .plusSeconds(Long.parseLong(second, 16))
                .plusNanos(Long.parseLong(millisecond, 16) * 1000000);
        /* 将星时放入缓存 */
        ServiceUtil.serviceUtil.redisService.hSet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, satelliteId)
                , this.isDelayed ? "delayedSatelliteTime" : "satelliteTime"
                , DateUtil.format(satelliteTime, "yyyy-MM-dd HH:mm:ss.SSS"), 600);
    }
}
