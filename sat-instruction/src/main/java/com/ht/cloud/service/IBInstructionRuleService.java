package com.ht.cloud.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BInstructionRule;
import com.ht.cloud.enums.InstructionStageTypeEnum;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author wh
 * @since 2021-03-24
 */
public interface IBInstructionRuleService extends IService<BInstructionRule> {

    public List<BInstructionRule> getEntityByCache(InstructionStageTypeEnum typeEnum, Long satelliteId, Long instructionId, Integer instructionType);
    
    public List<BInstructionRule> getCommonEntityByCache(Long satelliteId);
    
    String getCommonBeforExp(Long satelliteId);
}
