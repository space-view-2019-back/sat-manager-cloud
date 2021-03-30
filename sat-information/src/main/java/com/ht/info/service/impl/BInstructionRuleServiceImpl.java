package com.ht.info.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BInstructionRule;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.info.dao.mapper.BInstructionRuleMapper;
import com.ht.info.service.IBInstructionRuleService;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author wh
 * @since 2021-03-24
 */
@Service
public class BInstructionRuleServiceImpl extends ServiceImpl<BInstructionRuleMapper, BInstructionRule> implements IBInstructionRuleService {

	@Autowired
	private IRedisService redisService;
	
	@Override
	public BInstructionRule getEntityByCache(Long id) {
		String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_BINSTRUCTION_RULE_ID, id);
		Object redisObj =   redisService.get(redisKey);
		if(ObjectUtils.isEmpty(redisObj)) {
			BInstructionRule ety = lambdaQuery().eq(BInstructionRule::getId, id).one();
			redisService.set(redisKey,  JacksonUtil.toJsonString(redisObj));
			return ety;
		}
		return JacksonUtil.parseObject(redisService.get(redisKey).toString(), BInstructionRule.class);
	}
}
