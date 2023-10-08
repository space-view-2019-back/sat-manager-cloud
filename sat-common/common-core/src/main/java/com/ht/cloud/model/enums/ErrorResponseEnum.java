package com.ht.cloud.model.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ErrorResponseEnum {
    WRONG_REQUEST_METHOD("500", "请求方式有误,请检查 GET/POST"),
    URL_NOT_EXIST("501", "请求路径不存在"),
    FORBIDDEN("502", "权限不足"),
    UNAUTHORIZED("20011", "用户未登录或登陆已过期,请重新登陆"),
    VALIDATE_FAILED("90003", "参数校验失败"),
    UPDATE_FAILED("90004", "数据修改失败"),
    FAILED("99999", "其他错误");


    private String errorCode;
    private String errorMsg;
}
