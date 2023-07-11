package com.ht.cloud.dto.response;

import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2023-07-02
 **/

public class AnalyzeResultRespDTO {

    /**
     * 最大值
     */
    private Double max;

    /**
     * 最小值
     */
    private Double min;

    /**
     * 平均值
     */
    private Double avg;

    /**
     * 状态占比统计Map
     */
    private Map<String, Double> proportionMap;

    /**
     * 最大值
     */
    private Integer change;
}
