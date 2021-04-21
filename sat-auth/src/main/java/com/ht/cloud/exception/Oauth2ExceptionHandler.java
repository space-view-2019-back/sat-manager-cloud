package com.ht.cloud.exception;

import com.ht.cloud.response.Response;
import com.ht.cloud.utils.ResponseUtil;
import org.springframework.security.oauth2.common.exceptions.OAuth2Exception;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * @program: sat-manager-cloud
 * @description: 全局处理Oauth2抛出的异常
 * @author: JiachengLai
 * @create: 2021-04-16
 **/
@ControllerAdvice
public class Oauth2ExceptionHandler {
    @ResponseBody
    @ExceptionHandler(value = OAuth2Exception.class)
    public Response handleOauth2(OAuth2Exception e) {
        return ResponseUtil.errorResponse(e.getMessage());
    }
}

