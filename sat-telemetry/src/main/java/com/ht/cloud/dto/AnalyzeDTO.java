package com.ht.cloud.dto;

import com.ht.cloud.enums.AnalyzeTypeEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2023-07-05
 **/
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalyzeDTO {
    /**
     * 卫星id
     */
    private Long satelliteId;

    /**
     * 主参数id
     */
    private Long paramId;

    /**
     * 关联参数id
     */
    private Long[] relatedParamIds;

    /**
     * 统计开始时间
     */
    private LocalDateTime startTime;

    /**
     * 统计结束时间
     */
    private LocalDateTime endTime;

    /**
     * 分割时间(秒)
     */
    private Integer interval;

    /**
     * 统计方式
     */
    private AnalyzeTypeEnum analyzeType;
}
