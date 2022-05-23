package com.ht.cloud.bo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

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
     * 判读期望结果,期望为true/false
     */
    private Boolean expectedResult;

    /**
     * callbackParam类型
     * 1-application/x-www-form-urlencoded
     * 2-application/json
     */
    private CallbackTypeEnum callbackType;

    /**
     * 回调接口地址，例如/sat-information/dataTransmission/end/notify
     */
    private String callbackUrl;

    /**
     * 回调接口参数（JSON）
     */
    private String callbackParam;

    public static CheckSubscribe makeSubscribe(String description, String exp, Boolean expectedResult,
                CallbackTypeEnum callbackType, String callbackUrl, String callbackParam) {
        CheckSubscribe subscribe = new CheckSubscribe();
        subscribe.setDescription(description);
        subscribe.setExp(exp);
        subscribe.setExpectedResult(expectedResult);
        subscribe.setCallbackType(callbackType);
        subscribe.setCallbackUrl(callbackUrl);
        subscribe.setCallbackParam(callbackParam);
        return subscribe;
    }

    @AllArgsConstructor
    public enum CallbackTypeEnum {
        FORM(1, "x-www-form-urlencoded"),
        JSON(2, "application/json");

        private Integer type;
        private String desc;
    }
 }
