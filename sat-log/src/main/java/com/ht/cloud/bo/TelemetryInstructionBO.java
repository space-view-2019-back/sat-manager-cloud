package com.ht.cloud.bo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 *
 * </p>
 *
 * @author ljh
 * @since 2021-05-26
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class TelemetryInstructionBO implements Serializable {

    private static final long serialVersionUID = 1L;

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
     * 日志入库时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime logInsertTime;
    /**
     * 指令内容
     */
    private String planInstructionContent;

    /**
     * 指令描述
     */
    private String planInstructionDescription;
    /**
     * 发送状态描述
     */
    private String planInstructionSendStatus;
    /**
     * 圈次代码
     */
    private String telemeteyPlanCode;
    /**
     * 计划开始时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime telemeteyScheduledStartTime;
    /**
     * 计划结束时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime telemeteyScheduledEndTime;
    /**
     * 实际开始时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime telemeteyActualStartTime;
    /**
     * 实际结束时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime telemeteyActualEndTime;
    /**
     * 指令code
     */
    private String instrucitonCode;
    /**
     * 指令name
     */
    private String instructionName;
    /**
     * 指令类型
     */
    private String instructionType;
    /**
     * 指令内容
     */
    private String instructionContent;
    /**
     * 指令分类
     */
    private String instructionCategory;

}
