package com.ht.cloud.vo;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.entity.BImagingTask;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description: 用于成像任务的VO
 * @author: JiachengLai
 * @create: 2021-08-26
 **/

@Data
public class ImagingTaskVo {

    /**
     * 成像任务id
     */
    private Long id;

    /**
     * 任务类型
     */
    private String type;


    /**
     * 需求id
     */
    private Long demandId;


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
     * 卫星id
     */
    private Long satelliteId;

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
     * 成像任务描述
     */
    private String description;

    /**
     * 侧摆角
     */
    private Double rollAngle;

    /**
     * 偏航角
     */
    private Double headingAngle;

    /**
     * 俯仰角
     */
    private Double pitchAngle;

    /**
     * 分页条件
     */
    private Page<BImagingTask> page;
}
