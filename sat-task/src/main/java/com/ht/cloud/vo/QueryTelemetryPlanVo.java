package com.ht.cloud.vo;

import java.time.LocalDateTime;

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
    
    /**
     * 状态
     */
    private Integer status;
    
    /**
     * 圈次计划结束时间范围
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime[] timeRange;
    
    /**
     * 任务类型集合
     */
    private Integer[] taskType;
    
    /**
     * 任务类型
     */
    private Integer queryTaskType;
    
    /**
     * 分页信息
     */
    private Page<BTelemetryPlan> page;  

}
