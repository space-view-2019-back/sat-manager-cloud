package com.ht.cloud.bo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud
 * @description: 可见性分析结果
 * @author: JiachengLai
 * @create: 2021-04-25
 **/

@Data
public class VisibilityResult {
    /**
     * 目标名称
     */
    private String targetName;

    /**
     * 目标类型，例如地面站、成像点目标
     */
    private Integer targetType;

    /**
     * 目标id，例如地面站类型则对应b_station表id
     */
    private Long targetId;

    /**
     * 开始时间
     */
    private LocalDateTime startTime;

    /**
     * 结束时间
     */
    private LocalDateTime endTime;

    /**
     * 可见时间，单位为s
     */
    private Double duration;

    /**
     * 最大仰角
     */
    private Double maxElevation;

    /**
     * 最小仰角
     */
    private Double minElevation;

    /**
     * 执行的任务类型（例如：测控、数传）
     */
    private String taskType;
}
