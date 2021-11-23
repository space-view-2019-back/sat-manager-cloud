package com.ht.cloud.bo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud
 * @description: TCP数据信息
 * @author: JiachengLai
 * @create: 2021-03-31
 **/

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TcpDataMessage {
    /**
     * 卫星ID
     */
    private Long satelliteId;

    /**
     * 遥测帧内容
     */
    private String message;

    /**
     * 遥测圈次id
     */
    private Long telemetryPlanId;

    /**
     * 遥测帧插入时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss:SSS")
    private LocalDateTime insertTime;

    /**
     * 是否需要进行星时校准
     */
    private Boolean needCorrectTime = true;

    /**
     * 是否需要健康判读
     */
    private Boolean needHealthCheck = true;

    /**
     * 是否需要WebSocket推送
     */
    private Boolean needPushByWebSocket = true;
}
