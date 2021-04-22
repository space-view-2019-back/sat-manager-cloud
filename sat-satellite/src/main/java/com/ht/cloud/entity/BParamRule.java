package com.ht.cloud.entity;

import java.io.Serializable;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author LJH
 * @since 2021-04-19
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BParamRule implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键int8-雪花算法
     */
    private Long id;

    /**
     * b_param表id
     */
    private Long paramId;

    /**
     * 判读规则 
1 - 阈值 
2 - 状态(rule_desc中存正常值) 
3 - 状态(rule_desc中存异常值) 
4 - 随时间不变
5 - 随时间递减
6 - 随时间递增
7 - 关联计算
     */
    private Integer ruleType;

    /**
     * 判读描述
描述值为rule_type字段
     */
    private String ruleDesc;

    /**
     * 关联参数id
     */
    private String associatedParamId;

    /**
     * 关键规则id
     */
    private String associatedRuleId;

    /**
     * 允许最小偏差范围
     */
    private String errorRange;


}
