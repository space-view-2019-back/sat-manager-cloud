package com.ht.cloud.vo;

import java.time.LocalDateTime;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class InstructionDataMessageVo {

	private Long id;

	/**
	 * 卫星ID
	 */
	private Long satelliteId;

	/**
	 * 指令原内容
	 */
	private String rawContent;

	/**
	 * 指令描述
	 */
	private String description;

	/**
	 * 指令类型 1-直接指令 2-间接指令 3-程控指令块 4-程控数据库
	 */
	private Integer type;

	/**
	 * 指令执行顺序
	 */
	private Integer sort;

	/**
	 * 0-等待处理 11-等待前判 12-前判中 13-前判通过 14-前判失败 21-等待发送 22-发送中 23-发送成功 24-发送失败 31-等待后判
	 * 32-后判中 33-后判成功 34-后判失败
	 */
	private Integer status;

	/**
	 * 发送
	 */
	private String sendContent;

	/**
	 * 状态描述
	 */
	private String statusDesc;

	/**
	 * 发送时间
	 */
	private LocalDateTime updateTime;

	/**
	 * 卫星名称
	 */
	private String satelliteName;

	public InstructionDataMessageVo(String satelliteName) {
		super();
		this.satelliteName = satelliteName;
	}

}
