package com.ht.cloud.bo;

import java.io.Serializable;

import com.ht.cloud.enums.WebSocketPushEnum;

import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@NoArgsConstructor
public class WebSocketMessage implements Serializable{
	
    /**
	 * 
	 */
	private static final long serialVersionUID = 1L;
	
	
	/**
	 * 用户ID，Param ID 等,如果为空，推送当前类型下所有已经连接的客户端
	 */
	private String target;
	
	/**
	 *  内容
	 */
	private String content;
	
	/**
	 *  详见 WebSocketPushEnum
	 */
    private String type;

	public WebSocketMessage(WebSocketPushEnum push,Object target, String content) {
		super();
		this.content = content;
		this.target = null == target ? null:String.valueOf(target);
		this.type = push.getType();
	}
}
