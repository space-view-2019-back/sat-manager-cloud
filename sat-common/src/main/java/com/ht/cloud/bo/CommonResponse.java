package com.ht.cloud.bo;

import com.ht.cloud.enums.ErrorResponseEnum;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @program: sat_manager
 * @description: 后端请求返回的对象
 * @author: JiachengLai
 * @create: 2020-08-03
 **/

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
        return new CommonResponse<T>(true, null, null, data);
    }

    /**
     * 失败返回结果
     *
     * @param errorMessage 错误消息
     */
    public static <T> CommonResponse<T> error(String errorMessage) {
        return new CommonResponse<T>(false, ErrorResponseEnum.FAILED.getErrorCode(), errorMessage, null);
    }

    /**
     * 失败返回结果
     *
     * @param errorResponseEnum 错误类型枚举类
     */
    public static <T> CommonResponse<T> error(ErrorResponseEnum errorResponseEnum) {
        return new CommonResponse<T>(false, errorResponseEnum.getErrorCode(), errorResponseEnum.getErrorMsg(), null);
    }

    /**
     * 参数验证失败返回结果
     *
     * @param message 参数校验失败返回消息
     */
    public static <T> CommonResponse<T> validateError(String message) {
        return new CommonResponse<T>(false, ErrorResponseEnum.VALIDATE_FAILED.getErrorCode(), message, null);
    }

    /**
     * 自定义构造函数，用于生成错误Response
     */
    public CommonResponse(ErrorResponseEnum errorResponseEnum) {
        this.status = false;
        this.code = errorResponseEnum.getErrorCode();
        this.msg = errorResponseEnum.getErrorMsg();
        this.info = null;
    }
}
