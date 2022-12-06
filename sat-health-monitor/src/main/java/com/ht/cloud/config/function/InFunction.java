package com.ht.cloud.config.function;

import com.ht.cloud.config.function.base.BaseFunction;
import com.ht.cloud.bo.ParamVerifyInfo;
import com.ht.cloud.enums.ParamJudgeTypeEnum;
import com.ht.cloud.utils.ValidateUtil;

import java.util.stream.Collectors;

public class InFunction extends BaseFunction {

    @Override
    protected boolean verify(ParamVerifyInfo verifyDTO) {
        return ValidateUtil.in(verifyDTO.getParamData().getParamValue(),
                verifyDTO.getValueList().stream().map(item-> new Double(item.toString())).toArray(Double[]::new));
    }

    @Override
    protected ParamJudgeTypeEnum judgeType() {
        return ParamJudgeTypeEnum.IN;
    }
}