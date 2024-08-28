package com.ht.cloud.config;

import com.ht.cloud.exception.InvalidParamException;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.enums.ErrorResponseEnum;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;

@ControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ResponseBody
    @ExceptionHandler(value = Exception.class)
    public CommonResponse<String> handleException(Exception e) {
        log.error(e.getMessage(), e);
        return CommonResponse.error(ErrorResponseEnum.FAILED, e.getMessage());
    }

    @ResponseBody
    @ExceptionHandler(value = MethodArgumentNotValidException.class)
    public CommonResponse<String> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        FieldError fieldError = e.getBindingResult().getFieldError();
        return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED, fieldError.getField() + ":" + fieldError.getDefaultMessage());
    }

    @ResponseBody
    @ExceptionHandler(value = HttpMessageNotReadableException.class)
    public CommonResponse<String> handleHttpMessageNotReadableException(HttpMessageNotReadableException e) {
        return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED, e.getMessage());
    }

    @ResponseBody
    @ExceptionHandler(value = InvalidParamException.class)
    public CommonResponse<String> handleInvalidParamException(InvalidParamException e) {
        log.error(e.getMessage());
        return CommonResponse.error(ErrorResponseEnum.FAILED, e.getMessage());
    }

}

