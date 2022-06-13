 package com.ht.cloud.config;

import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;

import com.ht.cloud.bo.CommonResponse;

import lombok.extern.slf4j.Slf4j;

@ControllerAdvice
@Slf4j
public class GlobalExceptionHandler {
    
    @ResponseBody
    @ExceptionHandler(value = MethodArgumentNotValidException.class)
    public CommonResponse<Object> errorHandler(MethodArgumentNotValidException e) {
        return CommonResponse.error(e.getBindingResult().getFieldError().getDefaultMessage());
    }
    
    @ResponseBody
    @ExceptionHandler(value = Exception.class)
    public  CommonResponse<Object> errorHandler(Exception e) {
        log.error(e.getMessage(), e);
        return CommonResponse.error(e.getMessage());
    }

}
