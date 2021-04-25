package com.ht.cloud.entity;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-08
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SCaretakerLogApproval implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 值班计划ID
     */
    private Long caretakerPlanId;

    /**
     * 生成时间
     */
    private LocalDateTime insertTime;

    /**
     * 审批用户ID
     */
    private Long approvalUserId;

    /**
     * 审批时间
     */
    private LocalDateTime approvalTime;

    /**
     * 审批回复
     */
    private String approvalReply;

    /**
     * 审批状态 0：待审批 1：批准   2:拒绝
     */
    private Integer approvalStatus;

    
    @TableField(exist = false)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    LocalDateTime[] timeRange;
    
    @TableField(exist = false)
    List<SCaretakerLog> caretakerLogList;
    
}
