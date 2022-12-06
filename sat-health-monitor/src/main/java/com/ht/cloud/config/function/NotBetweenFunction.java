package com.ht.cloud.config.function;

import com.ht.cloud.config.function.base.BaseFunction;
import com.ht.cloud.bo.ParamVerifyInfo;
import com.ht.cloud.enums.ParamJudgeTypeEnum;
import com.ht.cloud.utils.ValidateUtil;

public class NotBetweenFunction extends BaseFunction {

    @Override
    protected boolean verify(ParamVerifyInfo verifyDTO) {
        return ValidateUtil.notBetween(verifyDTO.getParamData().getParamValue()
                , new Double(verifyDTO.getValueList().get(0).toString())
                , new Double(verifyDTO.getValueList().get(1).toString()));
    }

    @Override
    protected ParamJudgeTypeEnum judgeType() {
        return ParamJudgeTypeEnum.NOT_BETWEEN;
    }
}