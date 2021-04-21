package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ErrorResponseEnum {
    ERROR_400("400", "请求处理异常，请稍后再试"),
    ERROR_500("500", "请求方式有误,请检查 GET/POST"),
    ERROR_501("501", "请求路径不存在"),
    ERROR_502("502", "权限不足"),
    ERROR_10008("10008", "角色删除失败,尚有用户属于此角色"),
    ERROR_10009("10009", "账户已存在"),
    ERROR_20011("20011", "用户未登录或登陆已过期,请重新登陆"),
    ERROR_90003("90003", "缺少必填参数"),
    ERROR_90004("90004", "该数据不可修改"),
    ERROR_99999("99999", "其他错误");


    private String errorCode;
    private String errorMsg;
}
