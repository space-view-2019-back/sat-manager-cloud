package com.ht.cloud.bo;

import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @program: sat-manager-cloud
 * @description: 遥测数据信息
 * @author: JiachengLai
 * @create: 2021-03-31
 **/

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TelemetryFrameDataMessage {
    /**
     * 卫星ID
     */
    private Long satelliteId;

    /**
     * 遥测帧内容
     */
    private String frameHex;

    /**
     * 遥测帧解析配置
     */
    private TelemetryParseConfig parseConfig;
}
