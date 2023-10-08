package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dao.mapper.BInstructionRuleMapper;
import com.ht.cloud.model.entity.BInstructionRule;
import com.ht.cloud.model.enums.InstructionStageTypeEnum;
import com.ht.cloud.service.IBInstructionRuleService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StringUtil;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author wh
 * @since 2021-03-24
 */
@Service
public class BInstructionRuleServiceImpl extends ServiceImpl<BInstructionRuleMapper, BInstructionRule>
        implements IBInstructionRuleService {

    @Autowired
    private IRedisService redisService;
    
    @Autowired
    private BInstructionRuleMapper instructionRuleMapper;

    @Override
    public List<BInstructionRule> getEntityByCache(InstructionStageTypeEnum typeEnum, Long satelliteId,
                                                   Long instructionId, Integer instructionType) {
//        String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INSTRUCTION_INSTRUCTION_RULE_TYPE_ID, satelliteId,
//                String.format(StringUtil.RULE_KEY_FMT, typeEnum.getStageType(), instructionType), instructionId);
//        Object redisObj = redisService.get(redisKey);
//        if (ObjectUtils.isEmpty(redisObj)) {
            List<BInstructionRule> ety = lambdaQuery().eq(BInstructionRule::getStageType, typeEnum.getStageType())
                    .eq(BInstructionRule::getSatelliteId, satelliteId)
                    .eq(ObjectUtils.isNotEmpty(instructionId), BInstructionRule::getAssociatedInstructionId, instructionId)
                    .eq(BInstructionRule::getInstructionType, instructionType)
//                    .eq(BInstructionRule::getStatus, true)
                    .orderByAsc(BInstructionRule::getSort).list();
//            if (CollectionUtil.isNotEmpty(ety)) {
//                redisService.set(redisKey, JacksonUtil.toJsonString(ety));
//            }
            return ety;
//        }
//        return JacksonUtil.parseObject(redisObj.toString(), new TypeReference<List<BInstructionRule>>() {
//        });
    }

    @Override
    public List<BInstructionRule> getCommonEntityByCache(Long satelliteId) {
        String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INSTRUCTION_INSTRUCTION_RULE_TYPE_ID, satelliteId,
            String.format(StringUtil.RULE_KEY_FMT, 100000 + InstructionStageTypeEnum.COMMON_BEFOR_JUDGE.getStageType(),
                InstructionStageTypeEnum.COMMON_AFTER_JUDGE.getStageType()),
            0);
        Object redisObj = redisService.get(redisKey);
        if (ObjectUtils.isEmpty(redisObj)) {
            List<BInstructionRule> ety = lambdaQuery()
                .in(BInstructionRule::getStageType,
                    Arrays.asList(InstructionStageTypeEnum.COMMON_BEFOR_JUDGE.getStageType(),
                        InstructionStageTypeEnum.COMMON_AFTER_JUDGE.getStageType()))
                .eq(BInstructionRule::getSatelliteId, satelliteId).orderByAsc(BInstructionRule::getSort).list();
            if (CollectionUtil.isNotEmpty(ety)) {
                redisService.set(redisKey, JacksonUtil.toJsonString(ety),60*60*6);
            }
            return ety;
        }
        return JacksonUtil.parseObject(redisObj.toString(), new TypeReference<List<BInstructionRule>>() {});
    }

    @Override
    public String getCommonBeforExp(Long satelliteId) {
         return instructionRuleMapper.getCommonBeforExp(satelliteId);
    }
}
