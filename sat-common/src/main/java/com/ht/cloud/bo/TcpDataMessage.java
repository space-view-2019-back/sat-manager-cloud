package com.ht.cloud.bo;

import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * @program: sat-manager-cloud
 * @description: TCP数据信息
 * @author: JiachengLai
 * @create: 2021-03-31
 **/

@Data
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
}
