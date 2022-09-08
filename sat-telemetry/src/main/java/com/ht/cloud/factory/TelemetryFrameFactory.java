package com.ht.cloud.factory;

import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.bo.frame.BaseTelemetryFrame;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat-manager-cloud
 * @description: 遥测帧处理类的简单工厂模式
 * @author: JiachengLai
 * @create: 2021-04-06
 **/

@Slf4j
public class TelemetryFrameFactory {
    public static BaseTelemetryFrame makeTelemetryFrame(TcpDataMessage message) {
        final Long satelliteId = message.getSatelliteId();
        BSatellite satellite = ServiceUtil.getCustomRedisService().getSatellite(satelliteId);
        final String handlerType = (String) satellite.getTelemetryParseConfig("处理器类型", String.class);
        try {
            return (BaseTelemetryFrame) Class.forName(String.format("com.ht.cloud.bo.frame.%sTelemetryFrame", handlerType))
                    .getConstructor(Long.class, String.class, TelemetryParseConfig.class)
                    .newInstance(satelliteId, message.getMessage(), message.getParseConfig());
        } catch (Exception e) {
            log.error("TelemetryFrameFactory创建子类失败！", e);
        }
        return null;
    }
}
