package com.ht.cloud.utils;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.ht.cloud.dto.ParamDataQueryConditionDTO;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.enums.AnalyzeTypeEnum;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.enums.TimeTypeEnum;
import com.ht.cloud.utils.statistics.CountChangeStatistics;
import com.ht.cloud.utils.statistics.ProportionStatistics;
import com.ht.cloud.utils.statistics.ValueStatistics;
import lombok.*;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description: 遥测参数统计工具类
 * @author: JiachengLai
 * @create: 2023-07-05
 **/
@Data
@Slf4j
@NoArgsConstructor
public class ParamStatistics {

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

    /**
     * 待分析器消费队列
     */
    private BlockingQueue<BParamData> dataQueue = new LinkedBlockingQueue<>();

    /**
     * 数据查询完毕标识
     */
    private boolean isQueryCompleted = false;

    /**
     * 数据消费完毕标识
     */
    private CountDownLatch consumeCountDownLatch = new CountDownLatch(1);


    public ParamStatistics(Long satelliteId,
                           ConditionalParam mainParam, List<ConditionalParam> relatedParams,
                           LocalDateTime startTime, LocalDateTime endTime, AnalyzeTypeEnum analyzeType) {
        this.satelliteId = satelliteId;
        this.mainParam = mainParam;
        this.relatedParams = relatedParams;
        this.startTime = startTime;
        this.endTime = endTime;
        this.analyzeType = analyzeType;
    }

    public Map<String, Double> analyse() {
        // 启动查询数据线程
        new Thread(this::queryConditionalData).start();
        // 启动消费数据线程
        new Thread(() -> {
            try {
                consumeConditionalData();
            } catch (Exception e) {
                log.error("数据统计器消费失败！", e);
            }
        }).start();

        ThreadUtil.safeAwait(consumeCountDownLatch);
        return result;
    }

    /**
     * 消费符合条件的数据
     */
    private Map<String, Double> consumeConditionalData() throws Exception {
        switch (analyzeType) {
            case VALUE: {
                ValueStatistics statistics = new ValueStatistics();
                while (!isQueryCompleted || !dataQueue.isEmpty()) {
                    BParamData paramData = dataQueue.poll(1, TimeUnit.SECONDS);
                    if (paramData == null) {
                        ThreadUtil.safeSleep(100);
                        continue;
                    }
                    statistics.update(paramData.getParamValue());
                }
                result = new HashMap<String, Double>() {{
                    put("max", statistics.getMaximum());
                    put("min", statistics.getMinimum());
                    put("avg", statistics.getAverage());
                }};
                consumeCountDownLatch.countDown();
                return result;
            }
            case CHANGE: {
                BParam mainParam = CacheService.getBParam(this.mainParam.getParamId());
                int modulus = (2 << (mainParam.getBitEnd() - mainParam.getBitStart() - 1));
                CountChangeStatistics statistics = new CountChangeStatistics(modulus);
                while (!isQueryCompleted || !dataQueue.isEmpty()) {
                    BParamData paramData = dataQueue.poll(1, TimeUnit.SECONDS);
                    if (paramData == null) {
                        ThreadUtil.safeSleep(1000);
                        continue;
                    }
                    statistics.update(Long.parseLong(paramData.getParamValue().toString()));
                }
                result = new HashMap<String, Double>() {{
                    put("total", (double) statistics.getTotal());
                }};
                break;
            }
            case PROPORTION: {
                ProportionStatistics statistics = new ProportionStatistics();
                while (!isQueryCompleted || !dataQueue.isEmpty()) {
                    BParamData paramData = dataQueue.poll(1, TimeUnit.SECONDS);
                    if (paramData == null) {
                        ThreadUtil.safeSleep(1000);
                        continue;
                    }
                    statistics.update(paramData.getParamValueDetail());
                }
                result = statistics.calcProportion();
                consumeCountDownLatch.countDown();
                return result;
            }
            default:
                throw new RuntimeException("暂不支持的统计方式！");
        }

        return result;
    }

    /**
     * 查询符合条件的数据并将数据置入处理队列
     */
    private void queryConditionalData() {
        /* 遥测参数查询 */
        // 将统计时间范围按天分割，避免过长
        List<LocalDateTime[]> splitByDay = DateUtil.splitByDay(startTime, endTime, 1);
        // 收集待查询参数id
        List<Long> paramIds = new ArrayList<>();
        if (CollectionUtil.isNotEmpty(relatedParams)) {
            paramIds = relatedParams.stream().map(ConditionalParam::getParamId).collect(Collectors.toList());
        }
        Long mainParamId = mainParam.getParamId();
        paramIds.add(mainParamId);
        // 构建参数历史查询条件
        ParamDataQueryConditionDTO conditionDTO = ParamDataQueryConditionDTO.builder()
                .satelliteId(this.satelliteId)
                .paramIds(paramIds.toArray(new Long[0]))
                .paramType(DelayFlagEnum.ALL)
                .timeType(TimeTypeEnum.SATELLITE_TIME)
                .showParamValue(true)
                .build();
        final int fieldNum = paramIds.size();
        splitByDay.forEach(time -> {
            // 进行历史查询
            conditionDTO.setSearchTimeRange(new LocalDateTime[]{startTime, endTime});
            List<Map<String, Object>> queryResult = ServiceUtil
                    .getParamDataController()
                    .queryForTable(conditionDTO)
                    .getInfo();
            final String mainParamStr = mainParamId.toString();
            // 进行数据统计
            queryResult.forEach(result -> {
                // 判断参数是否同时出现
                if (result.size() != fieldNum + 1) {
                    return;
                }
                // 判断主参数是否符合条件
                BParamData paramData = (BParamData) result.get(mainParamStr);
                Double mainParamValue = paramData.getParamValue();
                if (!checkCondition(mainParam, mainParamValue)) {
                    return;
                }
                // 判断关联参数是否符合条件
                if (relatedParams != null) {
                    for (ConditionalParam relatedParam : relatedParams) {
                        BParamData relatedParamData = (BParamData) result.get(relatedParam.getParamId().toString());
                        if (!checkCondition(relatedParam, relatedParamData.getParamValue())) {
                            return;
                        }
                    }
                }
                // 所有条件均符合，进行数据统计
                dataQueue.offer(paramData);
            });
        });
        isQueryCompleted = true;
    }

    /**
     * 判断参数是否符合条件
     */
    private static Boolean checkCondition(ConditionalParam param, Double paramValue) {
        ConditionEnum condition = param.getCondition();
        if (condition == null) {
            return true;
        }
        switch (condition) {
            case RANGE: {
                // 存在剔野最小值且当前值小于剔野值
                Double minValue = param.getMinValue();
                if (minValue != null && paramValue < minValue) {
                    return false;
                }
                // 存在剔野最大值且当前值大于最大值
                Double maxValue = param.getMaxValue();
                if (maxValue != null && paramValue > maxValue) {
                    return false;
                }
                return true;
            }
            case STATUS: {
                Set<Double> statusSet = param.getStatusSet();
                if (statusSet.isEmpty()) {
                    return false;
                }
                return statusSet.contains(paramValue);
            }
            default:
                throw new RuntimeException("参数筛选条件不存在！");
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConditionalParam {
        /**
         * 参数id
         */
        private Long paramId;

        /**
         * 参数条件
         */
        private ConditionEnum condition;

        /**
         * 最小值
         */
        private Double minValue;

        /**
         * 最大值
         */
        private Double maxValue;

        /**
         * 状态值Set
         */
        private Set<Double> statusSet;
    }


    @Getter
    @AllArgsConstructor
    public enum ConditionEnum {
        RANGE(1), // 在一定范围内
        STATUS(2); // 处于某状态

        @Setter
        @EnumValue
        private Integer type;

        @JsonCreator
        public static ConditionEnum getEnumByType(Integer type) {
            ConditionEnum[] enums = ConditionEnum.values();
            for (ConditionEnum temp : enums) {
                if (temp.type.equals(type)) {
                    return temp;
                }
            }
            return null;
        }

        @JsonValue
        public Integer getType() {
            return type;
        }
    }
}
