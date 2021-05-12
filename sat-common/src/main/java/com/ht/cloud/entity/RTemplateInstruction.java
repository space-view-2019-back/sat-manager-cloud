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
 * @since 2021-05-10
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class RTemplateInstruction implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 指令相对于星时偏移量
     */
    private Integer offsetTime;

    /**
     * 1-固定指令 2-可选指令 3-用户入参指令
     */
    private Integer instructionType;

    /**
     * 指令ID，对应b_instruction表ID
     */
    private Long instructionId;

    /**
     * 指令选项
     */
    private String instructionOption;

    /**
     * 指令说明
     */
    private String description;

    /**
     * 卫星ID，对应b_satellite表ID
     */
    private Long satelliteId;

    /**
     * 指令模板ID，对应b_instruction_template表
     */
    private Long templateId;

    /**
     * 1-时间偏移基于任务开始时间 2-时间偏移基于任务结束时间
     */
    private Integer offsetTimeType;
}
