package com.ht.info.utils;

import com.ht.info.enums.ErrorEnum;
import com.ht.info.vo.response.Response;

/**
 * @program: sat_manager
 * @description: 后端返回值到前端工具类
 * @author: JiachengLai
 * @create: 2020-08-04
 **/

public class ResponseUtil {
    /**
     * 返回一个info为null的成功消息对象
     */
    public static Response successResponse() {
        return successResponse(null);
    }

    /**
     * 返回一个info为指定对象的成功消息对象
     */
    public static Response successResponse(Object info) {
        return new Response(true, "", "", info);
    }

    /**
     * 返回错误信息JSON
     */
    public static Response errorResponse(ErrorEnum errorEnum) {
        return new Response(errorEnum);
    }

    /**
     * 返回错误信息JSON
     */
    public static Response errorResponse(String errorMsg) {
        return new Response(false, "99999", errorMsg, null);
    }

    /**
     * 返回错误信息JSON
     */
    public static Response errorResponse(String errorCode, String errorMsg) {
        return new Response(false, errorCode, errorMsg, null);
    }
}
