package com.ht.cloud.bo;

import java.io.Serializable;
import java.time.LocalDateTime;

import lombok.Data;

@Data
public class TcpTelemetryInfo implements Serializable {
	/**
	 * 
	 */
	private static final long serialVersionUID = 1L;

	/**
	 * 开始时间
	 */
	private LocalDateTime startTime;

	/**
	 * 结束时间
	 */
	private LocalDateTime endTime;

	/**
	 * 卫星名称（中文）
	 */
	private String satelliteName;

	public TcpTelemetryInfo(String satelliteName) {
		super();
		this.satelliteName = satelliteName;
	}

}
