package com.ht.cloud.enums;


import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum WebSocketPushEnum {
	
	HEART("heart", "心跳"), 
	
	INSTRUCTION("instruction", "指令"), //推指令更新情况
	
	PARAM("param", "参数"),//推参数更新情况
	
	USER("user", "用户"); //推用户信息

    private String type;
    
    private String description;
    
    
    public static WebSocketPushEnum getEnum(Integer type) {
    	WebSocketPushEnum[] enums = WebSocketPushEnum.values();
        for (WebSocketPushEnum temp : enums) {
            if (temp.getType().equals(type)) {
                return temp;
            }
        }
        return null;
    }
}
