package com.ht.cloud.bo;

import com.ht.cloud.vo.TelemetryParseConfig;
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
    /**
     * 卫星ID
     */
    private Long satelliteId;

    /**
     * 遥测帧内容
     */
    private String message;

    /**
     * 遥测帧解析配置
     */
    private TelemetryParseConfig parseConfig;

    /**
     * 是否是实时数据
     */
    private Boolean realtimeData = false;

    public TcpDataMessage(Long satelliteId, String message, TelemetryParseConfig parseConfig) {
        this.satelliteId = satelliteId;
        this.message = message;
        this.parseConfig = parseConfig;
    }
}
