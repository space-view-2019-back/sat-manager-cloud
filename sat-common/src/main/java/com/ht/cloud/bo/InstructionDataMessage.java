package com.ht.cloud.bo;

import java.io.Serializable;

import com.ht.cloud.enums.QueueStatusEnum;
import com.ht.cloud.enums.QueueTypeEnum;
import com.ht.cloud.utils.JacksonUtil;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InstructionDataMessage implements Serializable{
	
    /**
	 * 
	 */
	private static final long serialVersionUID = 1L;

	/**
	 * 卫星ID
	 */
	private Long satelliteId;

	/**
	 * 供应商ID
	 */
	private Long providerId;
	
	/**
	 * 上注指令的遥测圈次id
	 */
	private Long telemetryPlanId;

	/**
	 * 队列名称
	 */
	private String queueName;

	/**
	 * 队列状态
	 */
	private QueueStatusEnum queueStatus;

	/**
	 * 队列类型
	 */
	private QueueTypeEnum queueType;

	/**
	 * 队列异常描述
	 */
	private String queueDesc;

	/**
	 * 故障传参用
	 */
	private  Integer priority = 0;

}
