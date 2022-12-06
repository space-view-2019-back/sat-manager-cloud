package com.ht.cloud.bo;

import com.ht.cloud.enums.InsSendTypeEnum;
import lombok.Data;

import java.io.Serializable;


@Data
public class InstructionSendDataMessage implements Serializable{

    /**
	 *
	 */
	private static final long serialVersionUID = 1L;

	/**
	 * 上注指令的遥测圈次id
	 */
	private Long telemetryPlanId;

	/**
	 * 是否为上注圈次
	 */
	private Boolean isUploadFlag = false;

	/**
	 * 卫星ID
	 */
	private Long satelliteId;

	/**
	 * 供应商ID
	 */
	private Long providerId;

	 /**
     * 指令原内容
     */
    private String rawContent;
	
	/**
     * 指令描述
     */
    private String description;

    /**
	 * 上注指令的遥测圈次指令id
	 */
	private Long insId;

	/**
	 * 指令发送类型
	 */
	private InsSendTypeEnum sendType;

	/**
	 * 是否发送成功，仅是做为日志记录用
	 */

	private boolean isSuccess = false;
}
