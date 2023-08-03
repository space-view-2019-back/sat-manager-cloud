package com.ht.cloud.factory;

import com.ht.cloud.bo.TelemetryFrameDataMessage;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.telemetry.frame.AlnesTypeTelemetryFrame;
import com.ht.cloud.telemetry.frame.BaseTelemetryFrame;
import com.ht.cloud.telemetry.frame.RegularTelemetryFrame;
import com.ht.cloud.utils.CacheService;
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
    public static BaseTelemetryFrame makeTelemetryFrame(TelemetryFrameDataMessage message) {
        BSatellite satellite = CacheService.getSatellite(message.getSatelliteId());
        TelemetryParseConfig parseConfig = message.getParseConfig();
        BSatellite.FrameTypeEnum frameType = satellite.getFrameType();
        try {
            switch (frameType) {
                case REGULAR:
                    return new RegularTelemetryFrame(satellite, parseConfig, message.getFrameHex());
                case ALNES:
                    return new AlnesTypeTelemetryFrame(satellite, parseConfig, message.getFrameHex());
                default:
                    log.error("TelemetryFrameFactory创建子类失败，错误的frameType类型");
            }
        } catch (Exception e) {
            log.error("TelemetryFrameFactory创建子类失败！", e);
        }
        return null;
    }
}
