package com.ht.info.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BInstructionRule;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wh
 * @since 2021-03-24
 */
public interface IBInstructionRuleService extends IService<BInstructionRule> {
	
	public BInstructionRule getEntityByCache(Long id);
}
