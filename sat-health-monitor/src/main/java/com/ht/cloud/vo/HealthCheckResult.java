package com.ht.cloud.vo;

import com.ht.cloud.entity.BParamData;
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

    public HealthCheckResult(ParamValidateEnum paramValidateEnum, String message) {
        this.paramValidateEnum = paramValidateEnum;
        this.message = message;
    }
}
