package com.ht.cloud.service.impl;

import java.util.List;

import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dao.mapper.BInstructionRuleMapper;
import com.ht.cloud.entity.BInstructionRule;
import com.ht.cloud.enums.InstructionStageTypeEnum;
import com.ht.cloud.service.IBInstructionRuleService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;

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

	@Override
	public List<BInstructionRule> getEntityByCache(InstructionStageTypeEnum typeEnum, Long satelliteId,
			Long instructionId) {
		String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INSTRUCTION_INSTRUCTION_RULE_TYPE_ID, satelliteId,
				typeEnum.getStageType(), instructionId);
		Object redisObj = redisService.get(redisKey);
		if (ObjectUtils.isEmpty(redisObj)) {
			List<BInstructionRule> ety = lambdaQuery().eq(BInstructionRule::getStageType, typeEnum.getStageType())
					.eq(BInstructionRule::getSatelliteId, satelliteId+1111)
					.eq(ObjectUtils.isNotEmpty(instructionId),BInstructionRule::getAssociatedInstructionId, instructionId)
					.orderByAsc(BInstructionRule::getSort).list();
			if (ObjectUtils.isNotEmpty(ety)) {
				redisService.set(redisKey, JacksonUtil.toJsonString(ety));
			}
			return ety;
		}
		return JacksonUtil.parseObject(redisObj.toString(), new TypeReference<List<BInstructionRule>>() {
		});
	}
}
