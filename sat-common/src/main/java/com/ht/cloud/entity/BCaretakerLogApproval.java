package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 * 
 * </p>
 *
 * @author lijinghua
 * @since 2021-05-25
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BCaretakerLogApproval implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键,雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 值班计划ID
     */
    private Long caretakerPlanId;

    /**
     * 生产时间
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


}
