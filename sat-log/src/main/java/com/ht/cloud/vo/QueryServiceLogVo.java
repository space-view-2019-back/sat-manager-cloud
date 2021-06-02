package com.ht.cloud.vo;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.bo.SCaretakerLogBO;
import com.ht.cloud.bo.SServiceLogBO;
import com.ht.cloud.bo.TelemetryInstructionBO;
import com.ht.cloud.entity.SDingTalkLog;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class QueryServiceLogVo {

    /**
     * 日志类型
     */
    private Integer type;

    /**
     * 日志开始时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime startTime;

    /**
     * 日志结束时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime endTime;

    /**
     * 钉钉消息类型,用于查询钉钉消息有关的日志
     */
    private Integer dingTalkType;

    /**
     * 卫星ID,用于查询卫星有关的日志
     */
    private Long satelliteId;

    /**
     * 指令ID
     */
    private Long instructionId;

    /**
     * 日志类型关联ID
     */
    private Integer typeInfo;

    /**
     * 操作人ID
     */
    private Long userId;
    /**
     * 圈次ID
     */
    private Long telemetryPlanId;
    /**
     * 普通日志分页
     */
    private Page<SServiceLogBO> serviceLogPage;
    /**
     * 指令判读日志分页
     */
    private Page<TelemetryInstructionBO> telemeInsLogPage;
    /**
     * 值班日志分页
     */
    private Page<SCaretakerLogBO> caretakerLogPage;
    /**
     * 钉钉日志分页
     */
    private Page<SDingTalkLog> dingTalkLogPage;

}
