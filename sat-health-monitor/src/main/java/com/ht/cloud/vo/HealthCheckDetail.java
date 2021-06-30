package com.ht.cloud.vo;

import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.enums.ParamValidateEnum;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class HealthCheckDetail {

    private ParamValidateEnum paramValidateEnum;
    private String message;
    private BParamRule paramRule;

    public HealthCheckDetail(ParamValidateEnum paramValidateEnum, String message, BParamRule paramRule) {
        this.paramValidateEnum = paramValidateEnum;
        this.message = message;
        this.paramRule = paramRule;
    }
}
