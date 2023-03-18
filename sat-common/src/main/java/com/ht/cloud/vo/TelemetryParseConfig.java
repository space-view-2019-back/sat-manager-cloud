package com.ht.cloud.vo;

import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud-automatic-service
 * @description: 遥测解析配置
 * @author: JiachengLai
 * @create: 2022-08-25
 **/

@Getter
@Setter
@NoArgsConstructor
public class TelemetryParseConfig {

    /**
     * 测控圈次id
     */
    private Long telemetryPlanId;

    /**
     * 遥测帧接收时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    public LocalDateTime frameInsertTime;

    /**
     * 是否星时校准
     */
    private Boolean correctSatelliteTime = true;

    /**
     * 是否参数健康判读
     */
    private Boolean healthCheck = true;

    /**
     * 是否WebSocket推送
     */
    private Boolean pushByWebsocket = true;

    /**
     * 是否跳过延时遥测解析（一般用于CAN遥测帧解析）
     */
    private Boolean skipDelayedPackage = false;

    /**
     *  是否解析参数
     */
    private boolean parseParam = true;

    public TelemetryParseConfig(Long telemetryPlanId, LocalDateTime frameInsertTime) {
        this.telemetryPlanId = telemetryPlanId;
        this.frameInsertTime = frameInsertTime;
    }

    public TelemetryParseConfig(Long telemetryPlanId, LocalDateTime frameInsertTime, Boolean correctSatelliteTime, Boolean healthCheck, Boolean pushByWebsocket, Boolean skipDelayedPackage) {
        this.telemetryPlanId = telemetryPlanId;
        this.frameInsertTime = frameInsertTime;
        this.correctSatelliteTime = correctSatelliteTime;
        this.healthCheck = healthCheck;
        this.pushByWebsocket = pushByWebsocket;
        this.skipDelayedPackage = skipDelayedPackage;
    }

    public void setFrameInsertTimeIfNull(LocalDateTime frameInsertTime) {
        if (ObjectUtil.isNull(this.frameInsertTime)) {
            this.frameInsertTime = frameInsertTime;
        }
    }
}
