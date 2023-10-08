package com.ht.cloud.service;

import com.ht.cloud.model.entity.BInstructionRule;
import com.ht.cloud.model.entity.BParam;
import com.ht.cloud.model.entity.BParamData;

/**
 * @author WangHuan
 * @date 2021年4月27日
 */
public interface InstructionValidateService {

    String validateParamInfo(BParamData paramData, BInstructionRule instructionRule);

    BParamData getNewParamData(Long paramId);

    BParamData getHistoryParamData(Long telemetryPlanId, BParam param);

    BParam getParamByCache(Long paramId);

    String validateEvalExpression(BInstructionRule instructionRule);

}
