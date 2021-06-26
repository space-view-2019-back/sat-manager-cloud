package com.ht.cloud.vo;

import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.enums.ParamValidateEnum;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class HealthCheckResult {

    private ParamValidateEnum paramValidateEnum;
    private String message;
    private BParamData paramData;
    private BParamRule paramRule;

    public HealthCheckResult(ParamValidateEnum paramValidateEnum, String message, BParamRule paramRule) {
        this.paramValidateEnum = paramValidateEnum;
        this.message = message;
        this.paramRule = paramRule;
    }
}
