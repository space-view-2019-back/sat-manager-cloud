package com.ht.cloud.bo;

import java.io.Serializable;

import com.ht.cloud.enums.WebSocketPushEnum;

import lombok.Data;


@Data
public class WebSocketMessage implements Serializable{
	
    /**
	 * 
	 */
	private static final long serialVersionUID = 1L;
	
	/**
	 * 卫星ID
	 */
	private Long satelliteId;
	
	/**
	 * 推给具体的某个websocket订阅者
	 */
	private String userId;
	
	/**
	 *  内容
	 */
	private String content;
	
	/**
	 *  默认0 推送给所有用户
	 *  详见 WebSocketPushEnum
	 */
    private Integer type = 0;

	public WebSocketMessage(Long satelliteId, String content) {
		super();
		this.satelliteId = satelliteId;
		this.content = content;
		this.type = WebSocketPushEnum.USER_PARAMS.getType();
	}

	public WebSocketMessage(String userId, String content) {
		super();
		this.userId = userId;
		this.content = content;
		this.type = WebSocketPushEnum.USER_ID.getType();
	}

	public WebSocketMessage(String content) {
		super();
		this.content = content;
		this.type = WebSocketPushEnum.ALL.getType();
	}
	
	public WebSocketMessage() {
	}
}
