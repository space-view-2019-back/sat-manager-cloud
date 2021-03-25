package com.ht.cloud.entity;

import java.io.Serializable;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author wh
 * @since 2021-03-24
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BInstructionRule implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_UUID)
    private Long id;

    /**
     * 参数代号
     */
    private String paraCode;

    /**
     * 判读规则 
1 - 固定值
2 - 随时间变化
     */
    private Integer ruleType;

    /**
     * 关联参数id
     */
    private String associatedRuleId;

    /**
     * 预期值
     */
    private String ruleValue;


}
