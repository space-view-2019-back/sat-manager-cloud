package com.ht.info.vo.response;

import com.ht.info.enums.ErrorEnum;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * @program: sat_manager
 * @description: 后端请求返回的对象
 * @author: JiachengLai
 * @create: 2020-08-03
 **/

@Data
@AllArgsConstructor
public class Response {
    /**
     * 返回状态 true：成功 false：失败
     */
    private boolean status;

    /**
     * 错误编码(404等...)
     */
    private String code;

    /**
     * 错误消息(缺少必填参数等...)
     */
    private String msg;

    /**
     * 返回数据
     */
    private Object info;

    /**
     * 自定义构造函数，用于生成错误Response
     */
    public Response(ErrorEnum errorEnum) {
        this.status = false;
        this.code = errorEnum.getErrorCode();
        this.msg = errorEnum.getErrorMsg();
        this.info = null;
    }
}
