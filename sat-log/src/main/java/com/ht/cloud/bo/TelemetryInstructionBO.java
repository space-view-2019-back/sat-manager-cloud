package com.ht.cloud.bo;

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
    private LocalDateTime insertTime;
    /**
     * 圈次ID
     */
    private Long telemetryId;
    /**
     * 指令内容
     */
    private String content;
    /**
     * 指令排序
     */
    private Integer sort;
    /**
     * 指令描述
     */
    private String description;
    /**
     * 发送状态描述
     */
    private String sendDesc;
    /**
     * 指令插入人员id
     */
    private Long insertUserId;
    /**
     * 圈次代码
     */
    private String telemetryCode;
    /**
     * 计划开始时间
     */
    private LocalDateTime scheduledStartTime;
    /**
     * 计划结束时间
     */
    private LocalDateTime scheduledEndTime;
    /**
     * 实际开始时间
     */
    private LocalDateTime actualStartTime;
    /**
     * 实际结束时间
     */
    private LocalDateTime actualEndTime;
    /**
     * 参数code
     */
    private String code;
    /**
     * 参数name
     */
    private String name;
    /**
     * 指令类型
     */
    private String category;

}
