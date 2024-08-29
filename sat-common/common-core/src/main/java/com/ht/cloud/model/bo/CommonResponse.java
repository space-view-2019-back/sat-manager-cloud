package com.ht.cloud.model.bo;

import cn.dev33.satoken.util.SaResult;
import com.ht.cloud.model.enums.ErrorResponseEnum;
import com.ht.cloud.utils.RegexUtil;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat_manager
 * @description: 后端请求返回的对象
 * @author: JiachengLai
 * @create: 2020-08-03
 **/
@Slf4j

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CommonResponse<T> {
    /**
     * 返回状态 true：成功 false：失败
     */
    private boolean status;

    /**
     * 错误编码(404等...)，详见ErrorResponseEnum
     */
    private String code;

    /**
     * 错误消息(缺少必填参数等...)
     */
    private String msg;

    /**
     * 返回数据
     */
    private T info;

    /**
     * 成功返回结果，不带任何数据
     */
    public static <T> CommonResponse<T> success() {
        return CommonResponse.success(null);
    }

    /**
     * 成功返回结果，带数据
     *
     * @param data 接口返回的数据
     */
    public static <T> CommonResponse<T> success(T data) {
        return new CommonResponse<>(true, null, null, data);
    }

    /**
     * 失败返回结果
     *
     * @param errorMessage 错误消息
     */
    public static <T> CommonResponse<T> error(String errorMessage) {
        return new CommonResponse<>(
                false,
                ErrorResponseEnum.FAILED.getErrorCode(),
                errorMessage,
                null
        );
    }

    public static <T> CommonResponse<T> errorMsg(String errorMessage) {
        log.error(errorMessage);
        return new CommonResponse<>(
                false,
                ErrorResponseEnum.FAILED.getErrorCode(),
                errorMessage,
                null
        );
    }

    public static <T> CommonResponse<T> error(ErrorResponseEnum errorResponseEnum, String errorMessage) {
        return new CommonResponse<>(
                false,
                errorResponseEnum.getErrorCode(),
                errorMessage,
                null
        );
    }

    /**
     * 失败返回结果
     *
     * @param errorResponseEnum 错误类型枚举类
     */
    public static <T> CommonResponse<T> error(ErrorResponseEnum errorResponseEnum) {
        return new CommonResponse<>(
                false,
                errorResponseEnum.getErrorCode(),
                errorResponseEnum.getErrorMsg(),
                null
        );
    }

    /**
     * 失败返回结果
     *
     * @param saResult Sa-Token报错消息
     */
    public static <T> CommonResponse<T> error(SaResult saResult) {
        return new CommonResponse<>(
                false,
                saResult.getCode().toString(),
                String.format("权限拦截：%s", saResult.getMsg()),
                null
        );
    }

    /**
     * 参数验证失败返回结果
     *
     * @param message 参数校验失败返回消息
     */
    public static <T> CommonResponse<T> validateError(String message) {
        return new CommonResponse<>(
                false,
                ErrorResponseEnum.VALIDATE_FAILED.getErrorCode(),
                message,
                null
        );
    }

    /**
     * 判断一个JSON是否为CommonResponse对象
     *
     * @param json json串
     */
    public static Boolean testJson(String json) {
        return RegexUtil.test(json, "\\{\"status\":(.*?,)(\"info\":(.*?))?(\"code\":(.*?))?(\"msg\":(.*?))?\\}");
    }



}
