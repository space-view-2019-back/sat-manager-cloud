package com.ht.cloud.vo;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.entity.BImagingTask;
import com.ht.cloud.utils.JacksonUtil;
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
     * 分页条件
     */
    private Page<BImagingTask> page;

    public static void main(String[] args) {
        ImagingTaskVo imagingTaskVo = new ImagingTaskVo();
        imagingTaskVo.setType("1,2");
        imagingTaskVo.setDemandId(1L);
        imagingTaskVo.setScheduledStartTime(LocalDateTime.now());
        imagingTaskVo.setScheduledEndTime(LocalDateTime.now().plusMinutes(10));
        imagingTaskVo.setActualStartTime(LocalDateTime.now());
        imagingTaskVo.setActualEndTime(LocalDateTime.now().plusMinutes(10));
        imagingTaskVo.setSatelliteId(9L);
        imagingTaskVo.setTelemetryPlanId(1439208059340247041L);
        imagingTaskVo.setIsNeedInstruction(true);
        imagingTaskVo.setTemplateId(1412652287121297413L);
        Map<String, String> options = JacksonUtil.parseObject("{\"1412652287121297412\":\"不侧摆\",\"1412652287121297413\":\"1\",\"1412489422196314134\":\"+y侧相机用户选择默认\",\"1412489422196314135\":\"-y侧相机用户选择默认\"}", Map.class);
        imagingTaskVo.setDescription("我是任务的描述");
        imagingTaskVo.setTemplateOptions(options);
        String s = JacksonUtil.toJsonString(imagingTaskVo);
        System.out.println(s);
    }
}
