package com.ht.cloud.config;

import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.enums.ErrorResponseEnum;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;

@ControllerAdvice
public class GlobalExceptionHandler {

    @ResponseBody
    @ExceptionHandler(value = MethodArgumentNotValidException.class)
    public CommonResponse<String> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        FieldError fieldError = e.getBindingResult().getFieldError();
        return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED, fieldError.getField() + ":" + fieldError.getDefaultMessage());
    }

    @ResponseBody
    @ExceptionHandler(value = Exception.class)
    public CommonResponse<Object> errorHandler(Exception e) {
        e.printStackTrace();
        return CommonResponse.error(e.getMessage());
    }

}
