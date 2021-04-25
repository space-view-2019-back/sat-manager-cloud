package com.ht.cloud.entity;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;

import java.io.Serializable;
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
public class SCaretakerPlanManaage implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 值班人员ID
     */
    private Long caretakerUserId;

    /**
     * 任务id，对应b_telemetry_plan、b_data_transmission_task等表id
     */
    private Long planId;

    /**
     * 任务类型 1-遥测任务 2-数传任务
     */
    private Integer planType;
    
    /**
     * 对应satellite表主键
     */
    private Long satelliteId;
    
    /**
     * 生成时间
     */
    private LocalDateTime insertTime;

    /**
     * 实际开始时间
     */
    private LocalDateTime startTime;

    /**
     * 实际结束时间
     */
    private LocalDateTime endTime;

}
