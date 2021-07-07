package com.ht.cloud.entity;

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
 * @author JiachengLai
 * @since 2021-07-06
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BInstructionBlockCategoryDetail implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 指令描述
     */
    private String description;

    /**
     * 指令类型，1-固定指令 2-可选指令 3-用户输入指令
     */
    private Integer instructionType;

    /**
     * 指令选项，值取决于instruction_type。
     * 固定指令：值为instruction_id
     * 可选指令：值为可选指令项
     */
    private String instructionOption;

    /**
     * 1-时间偏移基于任务开始时间 2-时间偏移基于任务结束时间
     */
    private Integer offsetTimeType;

    /**
     * 指令相对于星时的偏移量
     */
    private Integer offsetTime;

    /**
     * 指令块种类表id，对应b_block_category表id
     */
    private Long categoryId;

    /**
     * 固定指令对应的BInstruction对象
     */
    @TableField(exist = false)
    private BInstruction instruction;
}
