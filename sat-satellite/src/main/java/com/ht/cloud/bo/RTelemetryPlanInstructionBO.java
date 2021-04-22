package com.ht.cloud.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class RTelemetryPlanInstructionBO {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 指令类型 1-直接指令 2-间接指令 3-程控指令块 4-程控数据库
     */
    private Integer type;

    /**
     * 指令描述
     */
    private String description;

    /**
     * 指令原内容
     */
    private String rawContent;

    /**
     * 指令处理后内容（加工成遥控指令要求格式）
     */
    private String content;

    /**
     * 指令发送到站点内容（加工成站点要求格式）
     */
    private String sendContent;

    /**
     * 指令执行顺序
     */
    private Integer sort;

    /**
     * 0-等待处理
     12-前判中 13-前判通过
     21-等待发送 22-发送中 23-发送成功 24-发送失败
     31-等待后判 32-后判中 33-后判成功 34-后判失败
     41-上注成功
     */
    private Integer status;

    /**
     * b_telemetry_plan表id
     */
    private Long telemetryPlanId;

    /**
     * 指令执行时间，程控数据块是第一条指令的时间，直接指令和间接指令是指令发送时间
     */
    private LocalDateTime execTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 状态描述
     */
    private String statusDesc;

    /**
     * 指令内容类型  1-直接指令 2-间接指令 3-程控指令块 4-程控数据库
     */
    private Integer instructionType;

    /**
     * b_data_transmission_task表id
     */
    private Long dataTransmissionTaskId;
    /**
     * 对应的b_satellite表id
     */
    private Long satelliteId;
}

