package com.ht.cloud.dto.param;

import com.ht.cloud.enums.AnalyzeTypeEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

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
    private ConditionalParam mainParam;

    /**
     * 关联参数id
     */
    private List<ConditionalParam> relatedParams;

    /**
     * 时间分割
     */
    private List<AnalyzeTimeDTO> timeList;

    /**
     * 统计方式
     */
    private AnalyzeTypeEnum analyzeType;

    /**
     * 时间格式
     */
    private String dateFmt;

    public AnalyzeDTO(Long satelliteId, List<AnalyzeTimeDTO> timeList, AnalyzeTypeEnum analyzeType, String dateFmt) {
        this.satelliteId = satelliteId;
        this.timeList = timeList;
        this.analyzeType = analyzeType;
        this.dateFmt = dateFmt;
    }
}
