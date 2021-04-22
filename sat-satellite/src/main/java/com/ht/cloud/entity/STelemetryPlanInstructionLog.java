package com.ht.cloud.entity;

import java.time.LocalDateTime;
import java.io.Serializable;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author LJH
 * @since 2021-04-19
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class STelemetryPlanInstructionLog implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    private Long id;

    /**
     * 指令原始状态
     */
    private Integer oldValue;

    /**
     * 指令原始描述
     */
    private String oldDesc;

    /**
     * 指令当前状态
     */
    private Integer newValue;

    /**
     * 指令当前描述
     */
    private String newDesc;

    /**
     * 星上时间
     */
    private LocalDateTime satelliteTime;

    /**
     * 插入时间
     */
    private LocalDateTime insertTime;

    /**
     * r_telemetry_plan_instruction表id
     */
    private Long instructionId;

    /**
     * b_satellite表id
     */
    private Long satelliteId;


}
