package com.ht.cloud.config;

import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.enums.ErrorResponseEnum;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;

@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler {

    @ResponseBody
    @ExceptionHandler(value = MethodArgumentNotValidException.class)
    public CommonResponse<String> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        printError(e);
        FieldError fieldError = e.getBindingResult().getFieldError();
        return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED, fieldError.getField() + ":" + fieldError.getDefaultMessage());
    }

    @ResponseBody
    @ExceptionHandler(value = Exception.class)
    public CommonResponse<Object> errorHandler(Exception e) {
        printError(e);
        return CommonResponse.error(ErrorResponseEnum.FAILED, "请求失败，请稍后尝试");
    }

    private  void printError(Exception e){
        log.error(e.getMessage(), e);
    }

}
