package com.ht.cloud.bo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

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
    private Long satelliteId;
    private String message;
    private Long telemetryPlanId;
    /**
     * 是否需要推送钉钉和用户消息
     */
    private Boolean needPushMessage;
}
