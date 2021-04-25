package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum WebSocketPushEnum {
	
	ALL(0), 		//所有用户推送普通消息
	USER_ID(1), 	//指定用户
	USER_PARAMS(2);		//推送ParamsData给订阅用户
	
    private Integer type;
    
    public static WebSocketPushEnum getEtyByType(Integer type) {
    	WebSocketPushEnum[] enums = WebSocketPushEnum.values();
        for (WebSocketPushEnum temp : enums) {
            if (temp.getType().equals(type)) {
                return temp;
            }
        }
        throw new RuntimeException("type 错误");
    }
}
