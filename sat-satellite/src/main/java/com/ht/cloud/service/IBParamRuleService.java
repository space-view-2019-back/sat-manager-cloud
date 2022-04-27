package com.ht.cloud.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.dto.QueryParamRuleDto;
import com.ht.cloud.entity.BParamRule;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author LJH
 * @since 2021-04-19
 */
public interface IBParamRuleService extends IService<BParamRule> {
    IPage<BParamRule> queryRulePaging(Page<BParamRule> page, Long satelliteId, List<Long> paramIds);

    IPage<BParamRule> queryParamRulePaging(Page<BParamRule> page, Long satelliteId);
    
//    Page<BParamRule> queryParamRule(QueryParamRuleDto query);
    
    List<BParamRule> queryParamRule(QueryParamRuleDto query);
    
}
