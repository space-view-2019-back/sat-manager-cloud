package com.ht.cloud.service;

import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.bo.RTelemetryPlanInstructionBO;
import com.ht.cloud.entity.BInstruction;
import com.ht.cloud.entity.BInstructionRule;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BTelemetryPlan;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author LJH
 * @since 2021-04-15
 */
public interface IBInstructionRuleService extends IService<BInstructionRule> {

    String startPreJudge(BTelemetryPlan telemetryPlan) throws InterruptedException;

    BInstructionRule getEntityByCache(Long id);

    void stopInstruction(InstructionDataMessage msgInfo);

    String startBackJudge(BTelemetryPlan telemetryPlan) throws InterruptedException;

    void paulse(InstructionDataMessage msgInfo);

    void goon(InstructionDataMessage msgInfo);
}
