package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.List;

/**
 * <p>
 *
 * </p>
 *
 * @author
 * @since 2021-03-16
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BParamRule implements Serializable {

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
     * 4 - 随时间变化(rule_desc中 0-随时间递减 1-随时间不变 2-随时间递增)
     * 5 - 关联计算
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
     * 允许偏差范围
     */
    private String errorRange;

    /**
     * b_satellite表id
     */
    private Long satelliteId;

    /**
     * 是否被关联
     */
    private Boolean isAssociated;

    /**
     * t-启用 f-禁用
     */
    private Boolean status;

    /**
     * 参数代号
     */
    @TableField(exist = false)
    private String paraCode;
    /**
     * 参数名
     */
    @TableField(exist = false)
    private String paraName;

    /**
     * 规则对应的参数是否被用户订阅
     */
    @TableField(exist = false)
    private Boolean isParamSubscribed;

    /**
     * 参数处理描述
     */
    @TableField(exist = false)
    private String paramProcDesc;


    /**
     * 新增时供前端使用的伪id
     */
    @TableField(exist = false)
    private Long fakeId;

    /**
     *  proc_id  处理方法
     */
    @TableField(exist = false)
    private Integer procId;

    /**
     * 关联判读规则列表
     */
    @TableField(exist = false)
    private List<BParamRule> associateRules;
}
