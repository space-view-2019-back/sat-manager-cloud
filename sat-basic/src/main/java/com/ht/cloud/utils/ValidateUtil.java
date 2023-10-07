package com.ht.cloud.utils;

import cn.hutool.core.collection.CollectionUtil;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class ValidateUtil {

    /**
     * 校验器
     * @param list         参数
     * @param <T>       参数类型
     * @return
     */
    public static <T> String valid(List<T> list){
        Validator validatorFactory = Validation.buildDefaultValidatorFactory().getValidator();
        for (T t: list) {
            Set<ConstraintViolation<T>> errors = validatorFactory.validate(t);
            List<String> errorList = errors.stream().map(error -> error.getMessage()).collect(Collectors.toList());
            if(CollectionUtil.isNotEmpty(errorList)){
                return errorList.get(0);
            }
        }
        return StrUtil.EMPTY;
    }

}
