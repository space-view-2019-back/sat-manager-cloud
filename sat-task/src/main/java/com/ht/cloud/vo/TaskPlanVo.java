package com.ht.cloud.vo;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class TaskPlanVo {
	
	/**
	 * 任务圈次ID
	 */
	private Long id;
	
	 /**
     * b_satellite表id
     */
    private Long satelliteId;
    
    /**
     * 站点Id
     */
    private Long stationId;
    
    /**
     * 最高仰角
     */
    private String maxElevation;

    /**
     * 最低仰角
     */
    private String minElevation;
    
    /**
     * 计划开始时间
     */
    private LocalDateTime scheduledStartTime;

    /**
     * 计划结束时间
     */
    private LocalDateTime scheduledEndTime;
    
    /**
     * 预计过境时长
     */
    private String scheduledDuration;
    
    /**
	 * 任务类型
	 */
	private Integer taskType;
	
    /**
     * 需要添加的指令列表详情
     */
    List<TaskPlanDetailVo> detailList;
    
    /**
     * 数传模式：顺序回放/按地址回放/视频回放
     */
    private Integer mode;

    /**
     * 数传速率
     */
    private Double transmissionRate;
    
    /**
     * 上注圈次信息
     */
    private TaskPlanVo telemetryPlanInfo;
    
    /**
     * 需要添加的指令模板
     */
    Map<String, String> templateConfig;
    
    /**
     * 模板ID
     */
    private Long templateId;
    
    /**
	 * 随机数标识，做入库去重
	 */
	private Integer random;

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		TaskPlanVo other = (TaskPlanVo) obj;
		if (random == null) {
			if (other.random != null)
				return false;
		} else if (!random.equals(other.random))
			return false;
		return true;
	}

	@Override
	public int hashCode() {
		final int prime = 31;
		int result = 1;
		result = prime * result + ((random == null) ? 0 : random.hashCode());
		return result;
	}
	
}
