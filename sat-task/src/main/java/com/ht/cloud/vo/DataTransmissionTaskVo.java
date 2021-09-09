package com.ht.cloud.vo;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.entity.BDataTransmissionTask;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description: 用于数传任务的VO
 * @author: JiachengLai
 * @create: 2021-08-26
 **/

@Data
public class DataTransmissionTaskVo {

    /**
     * 数传任务id
     */
    private Long id;

    /**
     * 预计开始时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime scheduledStartTime;

    /**
     * 预计结束时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime scheduledEndTime;

    /**
     * 实际开始时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualStartTime;

    /**
     * 实际结束时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualEndTime;

    /**
     * 最高仰角
     */
    private Float maxElevation;

    /**
     * 最低仰角
     */
    private Float minElevation;

    /**
     * 卫星id
     */
    private Long satelliteId;

    /**
     * 地面站id
     */
    private Long stationId;

    /**
     * 数传对应指令指令上注测控圈次id
     */
    private Long telemetryPlanId;

    /**
     * 是否需要生成数传指令
     */
    private Boolean isNeedInstruction = true;

    /**
     * 数传指令模板id
     */
    private Long templateId;

    /**
     * 数传指令模板配置
     */
    private Map<String, String> templateOptions;

    /**
     * 数传任务描述
     */
    private String description;

    /**
     * 分页条件
     */
    private Page<BDataTransmissionTask> page;
}
