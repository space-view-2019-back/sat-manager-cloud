package com.ht.cloud.dto.param;

import com.ht.cloud.enums.ConditionEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConditionalParam {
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