package com.ht.cloud.model.enums;


import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum WebSocketPushEnum {

    /**
     * 推送WebSocket心跳
     */
    HEART("heart", "心跳"),
    /**
     * 推送指令更新情况
     */
    INSTRUCTION("instruction", "指令"),
    /**
     * 推送参数更新情况
     */
    PARAM("param", "参数"),
    /**
     * 推送用户信息
     */
    USER("user", "用户"),
    /**
     * 推送遥测帧信息
     */
    TELEMETRY_FRAME("telemetryFrame", "遥测帧"),
    /**
     * 推送参数判读规则变更信息
     */
    PARAM_RULE("paramRule","参数判读规则"),
    /**
     * 推送版本日志
     */
    RELEASE_LOG("releaseLog","版本日志");;

    private String type;

    private String description;


    public static WebSocketPushEnum getEnum(String type) {
        WebSocketPushEnum[] enums = WebSocketPushEnum.values();
        for (WebSocketPushEnum temp : enums) {
            if (temp.getType().equals(type)) {
                return temp;
            }
        }
        return null;
    }
}
