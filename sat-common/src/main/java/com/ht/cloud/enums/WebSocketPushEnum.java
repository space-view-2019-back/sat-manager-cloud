package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum WebSocketPushEnum {
	
	ALL(0), 		//所有用户
	USER_ID(1), 	//指定用户
	SATELLITE(0),;		//指定卫星
	
    private Integer type;
}
