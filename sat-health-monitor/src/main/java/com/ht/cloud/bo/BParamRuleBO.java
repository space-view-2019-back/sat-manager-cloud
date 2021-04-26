package com.ht.cloud.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * <p>
 *
 * </p>
 *
 * @author LJH
 * @since 2021-04-15
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BParamRuleBO implements Serializable {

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
1 - 阈值
2 - 状态(rule_desc中存正常值)
3 - 状态(rule_desc中存异常值)
4 - 随时间不变
5 - 随时间递减
6 - 随时间递增
7 - 关联计算
8 - 模加
     */
    private Integer ruleType;

    /**
     * 判读描述
     * 描述值为rule_type字段
     */
    private String ruleDesc;

    /**
     * b_instruction表id
     */
    private Long associatedInstructionId;

    /**
     * 关键规则id
     */
    private String associatedRuleId;

    /**
     * 允许最小偏差范围
     */
    private String errorRange;

    /**
     * 1-前判 2-后判 3-公共前判 4-公共后判
     */
    private Integer stageType;

    /**
     * 超时时间(ms)
     */
    private Integer timeOut;

    /**
     * 卫星id
     */
    private Long satelliteId;


}
