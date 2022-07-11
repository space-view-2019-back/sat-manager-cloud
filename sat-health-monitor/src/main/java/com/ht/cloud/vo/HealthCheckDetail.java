package com.ht.cloud.vo;

import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.enums.RuleTypeEnum;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class HealthCheckDetail {

    private RuleTypeEnum errorEnum;
    private String message;
    private BParamRule paramRule;
    private BParamData paramData;

    public HealthCheckDetail(BParamData paramData,RuleTypeEnum errorEnum, String message, BParamRule paramRule) {
        this.errorEnum = errorEnum;
        this.message = message;
        this.paramRule = paramRule;
        if(null != paramData && null != errorEnum) {
            paramData.setErrorFlag(errorEnum.getType().shortValue());
            this.paramData = paramData;
        }
    }

	public HealthCheckDetail(BParamData paramData) {
		super();
		this.paramData = paramData;
	}
    
}
