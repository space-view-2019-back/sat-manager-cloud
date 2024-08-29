package com.ht.cloud.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 
 * </p>
 *
 * @author wh
 * @since 2023-11-27
 */
@Getter
@Setter
@TableName("s_instruction_update_log")
public class SInstructionUpdateLog implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * ID
     */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 指令ID
     */
    private Long insId;

    /**
     * 指令状态
     */
    private Integer insStatus;

    /**
     * 操作状态
     */
    private Integer operateType;

    /**
     * 之前值
     */
    private String beforeInsInfo;

    /**
     * 之后值
     */
    private String afterInsInfo;

    /**
     * 描述
     */
    private String description;

    /**
     * 创建人
     */
    private Long createUserId;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 审核信息
     */
    private String applyInfo;
}
