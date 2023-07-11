package com.ht.cloud.utils;

import com.ht.cloud.dto.ParamDataQueryConditionDTO;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.enums.AnalyzeTypeEnum;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.enums.TimeTypeEnum;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.*;

/**
 * @program: sat-manager-cloud
 * @description: 遥测参数统计工具类
 * @author: JiachengLai
 * @create: 2023-07-05
 **/
@Data
@NoArgsConstructor
public class ParamStatistics {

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
     * 统计方式
     */
    private AnalyzeTypeEnum analyzeType;

    /**
     * 分析结果
     */
    private Map<String, Double> result;

    public ParamStatistics(Long satelliteId, Long paramId, Long[] relatedParamIds, LocalDateTime startTime, LocalDateTime endTime, AnalyzeTypeEnum analyzeType) {
        this.satelliteId = satelliteId;
        this.paramId = paramId;
        this.relatedParamIds = relatedParamIds;
        this.startTime = startTime;
        this.endTime = endTime;
        this.analyzeType = analyzeType;
    }

    public Map<String, Double> analyze() {
        switch (analyzeType) {
            case VALUE: {
                result = analyzeValueEnum();
                break;
            }
            case CHANGE:

            case PROPORTION:

            default:
                throw new RuntimeException("暂不支持的统计方式！");
        }
        return result;
    }

    /**
     * 开始统计
     */
    public Map<String, Double> analyzeValueEnum() {
        // 将统计时间范围按天分割，避免过长
        List<LocalDateTime[]> splitByDay = DateUtil.splitByDay(startTime, endTime, 1);
        List<Long> paramIds;
        if (relatedParamIds == null) {
            paramIds = new ArrayList<>();
        } else {
            paramIds = new ArrayList<>(Arrays.asList(relatedParamIds));
        }
        paramIds.add(paramId);
        ParamDataQueryConditionDTO conditionDTO = ParamDataQueryConditionDTO.builder()
                .satelliteId(this.satelliteId)
                .paramIds(paramIds.toArray(new Long[0]))
                .paramType(DelayFlagEnum.ALL)
                .timeType(TimeTypeEnum.SATELLITE_TIME)
                .showParamValue(true)
                .build();

        final int fieldNum = paramIds.size() + 1;
        ValueStatistics statistics = new ValueStatistics();
        splitByDay.forEach(time -> {
            conditionDTO.setSearchTimeRange(new LocalDateTime[]{startTime, endTime});
            List<Map<String, Object>> queryResult = ServiceUtil.getParamDataController()
                    .queryForTable(conditionDTO)
                    .getInfo();
            final String paramIdStr = paramId.toString();
            queryResult.forEach(result -> {
                if (result.size() != fieldNum) {
                    return;
                }
                BParamData paramData = (BParamData) result.get(paramIdStr);
                statistics.update(paramData.getParamValue());
            });
        });
        return new HashMap<String, Double>() {{
            put("max", statistics.getMaximum());
            put("min", statistics.getMinimum());
            put("avg", statistics.getAverage());
        }};
    }
}
