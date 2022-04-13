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
    public static BaseTelemetryFrame makeTelemetryFrame(TcpDataMessage message) {
        final Long satelliteId = message.getSatelliteId();
        BTelemetryFormat telemetryFormat = JacksonUtil.parseObject(
                ServiceUtil.serviceUtil.redisService.hGet(RedisGlobalConstant.HASH_SMC_TELEMETRY_BTELEMETRYFORMAT, String.valueOf(satelliteId)).toString(),
                BTelemetryFormat.class
        );
        final String frameType = telemetryFormat.getFrameType();
        try {
            return (BaseTelemetryFrame) Class.forName(String.format("com.ht.cloud.bo.frame.%sTelemetryFrame", frameType))
                    .getConstructor(Long.class, String.class, Long.class, LocalDateTime.class, Boolean.class, Boolean.class, Boolean.class, Boolean.class)
                    .newInstance(satelliteId, message.getMessage(),
                            message.getTelemetryPlanId(), message.getInsertTime(),
                            message.getNeedCorrectTime(), message.getNeedHealthCheck(), message.getNeedPushByWebSocket(),
                            message.getSkipDelayedPackage());
        } catch (Exception e) {
            log.error("TelemetryFrameFactory创建子类失败！", e);
        }
        return null;
    }
}
