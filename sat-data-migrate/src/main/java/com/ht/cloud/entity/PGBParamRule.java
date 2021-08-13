package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-08-13
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("b_param_rule")
public class PGBParamRule implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键int8-雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * b_param表id
     */
    private Long paramId;

    /**
     * 判读规则
     * 1 - 阈值
     * 2 - 状态(rule_desc中存正常值)
     * 3 - 状态(rule_desc中存异常值)
     * 4 - 随时间不变
     * 5 - 随时间递减
     * 6 - 随时间递增
     * 7 - 关联计算
     */
    private Integer ruleType;

    /**
     * 判读描述
     * 描述值为rule_type字段
     */
    private String ruleDesc;

    /**
     * 关联参数id
     */
    private String associateParamId;

    /**
     * 关键规则id
     */
    private String associateRuleId;

    /**
     * 允许最小偏差范围
     */
    private String errorRange;

    /**
     * b_satellite表id
     */
    private Long satelliteId;

    /**
     * 是否为关联判断
     */
    private Boolean isAssociated;

    /**
     * t-启用 f-禁用
     */
    private Boolean status;


}
