package com.ht.cloud.config;

import com.ht.cloud.bo.CommonResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;

@ControllerAdvice
public class GlobalExceptionHandler {
    
    @ResponseBody
    @ExceptionHandler(value = MethodArgumentNotValidException.class)
    public CommonResponse<Object> errorHandler(MethodArgumentNotValidException e) {
        return CommonResponse.error(e.getBindingResult().getFieldError().getDefaultMessage());
    }
    
    @ResponseBody
    @ExceptionHandler(value = Exception.class)
    public  CommonResponse<Object> errorHandler(Exception e) {
        e.printStackTrace();
        return CommonResponse.error(e.getMessage());
    }

}
