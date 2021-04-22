package com.ht.cloud.vo.instruction;

import lombok.Data;

/**
 * @program: sat_manager
 * @description: 被监控
 * @author: JiachengLai
 * @create: 2020-06-05
 **/

@Data
public class LogParam {
    private String paramCode;
    private Integer delayFlag;
    private Long satelliteId;
    private Double minThreshold;
    private Double maxThreshold;
    private boolean needRange;
    private boolean needAverage;
    private boolean needTimeSeriesChart;
}
