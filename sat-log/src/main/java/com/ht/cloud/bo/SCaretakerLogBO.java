package com.ht.cloud.bo;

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
public class SCaretakerLogBO implements Serializable {

    private static final long serialVersionUID = 1L;
    /**
     * 主键,雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 创建时间
     */
    private LocalDateTime insertTime;

    /**
     * 创建人ID
     */
    private Long insertUserId;

    /**
     * 日志内容
     */
    private String content;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 日志类型
     */
    private String logType;

    /**
     * 值班计划ID
     */
    private Long caretakerPlanId;

    /**
     * 1 可修改，0 不可修改
     */
    private Integer flag;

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
    /**
     * 值班人员ID
     */
    private Long caretakerUserId;
    /**
     * 任务类型 1-遥测任务 2-数传任务
     */
    private Integer planType;
    /**
     * 实际开始时间
     */
    private LocalDateTime startTime;
    /**
     * 实际结束时间
     */
    private LocalDateTime endTime;
    /**
     * 值班计划产生时间
     */
    private LocalDateTime planInsertTime;
    /**
     * 操作人员姓名
     */
    private String userName;
    /**
     * 任务对应的卫星名
     */
    private String satelliteName;

}
