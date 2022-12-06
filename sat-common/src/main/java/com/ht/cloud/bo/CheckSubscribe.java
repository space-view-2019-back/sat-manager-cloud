package com.ht.cloud.bo;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.*;

/**
 * @program: sat-manager-cloud
 * @description: 健康检查订阅
 * @author: JiachengLai
 * @create: 2022-05-19
 **/

@Data
public class CheckSubscribe {

    /**
     * 订阅id，雪花算法生成的随机id
     */
    private Long id;

    /**
     * 判读订阅描述
     */
    private String description;

    /**
     * 判读表达式
     */
    private String exp;

    /**
     * 成功callback
     */
    private Callback successCallback;

    /**
     * 失败callback
     */
    private Callback failCallback;

    /**
     * 超时时间（毫秒值）,满足条件，默认回调失败的处置方法
     */
    private Long timeout;

    public static CheckSubscribe makeSubscribe(String description,
                                               String exp,
                                               Callback successCallback,
                                               Callback failCallback,
                                               Long timeout) {
        CheckSubscribe subscribe = new CheckSubscribe();
        subscribe.setDescription(description);
        subscribe.setExp(exp);
        subscribe.setSuccessCallback(successCallback);
        subscribe.setFailCallback(failCallback);
        subscribe.setTimeout(timeout);
        return subscribe;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Callback {

        /**
         * callbackParam类型
         * 1-application/x-www-form-urlencoded
         * 2-application/json
         */
        private CallbackTypeEnum type;

        /**
         * 回调接口地址，例如/sat-information/dataTransmission/end/notify
         */
        private String url;

        /**
         * 回调接口参数（JSON）
         */
        private String param;
    }

    @AllArgsConstructor
    public enum CallbackTypeEnum {
        FORM(1, "x-www-form-urlencoded"),
        JSON(2, "application/json");

        @Setter
        @EnumValue
        private Integer type;

        @Setter
        @Getter
        private String desc;

        @JsonCreator
        public static CallbackTypeEnum getByType(int type) {
            for (CallbackTypeEnum messageTypeEnum : CallbackTypeEnum.values()) {
                if (messageTypeEnum.getType() == type) {
                    return messageTypeEnum;
                }
            }
            return null;
        }

        @JsonValue
        public Integer getType() {
            return type;
        }
    }
}