package com.ht.cloud.vo;

import java.time.LocalDateTime;
import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.entity.BTelemetryPlan;

import lombok.Data;

@Data
public class QueryTelemetryPlanVo {
	
	/**
     * 卫星ID
     */
    private Long satelliteId;
    
    private List<Long> satIds;
    
    /**
     * 地面站ID
     */
    private Long stationId;
    
    /**
     * 状态
     */
    private Integer status;
    
    /**
     * 圈次计划结束时间范围
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime startTime;
    
    /**
     * 圈次计划结束时间范围
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime endTime;
    
    /**
     *  任务类型
     * 0:  测控任务；
       1：数传任务；
       2：成像任务
     */
    private Integer missionType;
    
    /**
     * 任务类型
     */
    private Boolean isPass;
    
    /**
     * 分页信息
     */
    private Page<BTelemetryPlan> page;  

}
