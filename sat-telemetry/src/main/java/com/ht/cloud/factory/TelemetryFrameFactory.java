package com.ht.cloud.factory;

import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.bo.frame.BaseTelemetryFrame;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BTelemetryFormat;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud
 * @description: TelemetryFrame工厂类
 * @author: JiachengLai
 * @create: 2021-04-06
 **/

@Slf4j
public class TelemetryFrameFactory {
    public static BaseTelemetryFrame makeTelemetryFrame(TcpDataMessage tcpData) {
        final Long satelliteId = tcpData.getSatelliteId();
        BTelemetryFormat telemetryFormat = JacksonUtil.parseObject(
                ServiceUtil.serviceUtil.redisService.hGet(RedisGlobalConstant.HASH_SMC_TELEMETRY_BTELEMETRYFORMAT, String.valueOf(satelliteId)).toString(),
                BTelemetryFormat.class
        );
        final String frameType = telemetryFormat.getFrameType();
        try {
            return (BaseTelemetryFrame) Class.forName("com.ht.cloud.bo.frame." + frameType + "TelemetryFrame")
                    .getConstructor(Long.class, String.class, LocalDateTime.class, Boolean.class, Boolean.class, Boolean.class, Long.class)
                    .newInstance(tcpData.getSatelliteId(), tcpData.getMessage(), tcpData.getInsertTime()
                            , tcpData.getNeedCorrectTime(), tcpData.getNeedHealthCheck(), tcpData.getNeedPushByWebSocket()
                            , tcpData.getTelemetryPlanId());
        } catch (Exception e) {
            log.error("TelemetryFrameFactory创建子类失败！", e);
        }
        return null;
    }
}
