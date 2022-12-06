package com.ht.cloud.config.function;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.config.function.base.BaseFunction;
import com.ht.cloud.bo.ParamVerifyInfo;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.enums.ParamJudgeTypeEnum;
import com.ht.cloud.utils.ValidateUtil;

public class RemainFunction extends BaseFunction {

    @Override
    protected boolean verify(ParamVerifyInfo verifyDTO) {
        BParamData historyData = getHistoryParamData(verifyDTO);
        if (ObjectUtil.isEmpty(historyData)) {
            return true;
        }
        return ValidateUtil.remain(historyData.getParamValue(), verifyDTO.getParamData().getParamValue());
    }

    @Override
    protected ParamJudgeTypeEnum judgeType() {
        return ParamJudgeTypeEnum.REMAIN;
    }
}