package com.ht.cloud.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BParamRuleMapper;
import com.ht.cloud.dto.QueryParamRuleDto;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.service.IBParamRuleService;

import lombok.extern.slf4j.Slf4j;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-03-19
 */
@Slf4j
@Service
public class BParamRuleServiceImpl extends ServiceImpl<BParamRuleMapper, BParamRule> implements IBParamRuleService {
    @Autowired
    private BParamRuleMapper paramRuleMapper;

    @Override
    public IPage<BParamRule> queryRulePaging(Page<BParamRule> page, Long satelliteId, List<Long> paramIds) {
        return paramRuleMapper.queryRulePaging(page, satelliteId, paramIds);
    }

    @Override
    public IPage<BParamRule> queryParamRulePaging(Page<BParamRule> page, Long satelliteId) {
        return paramRuleMapper.queryParamRulePaging(page, satelliteId);
    }

    @Override
    public List<BParamRule> queryParamRule(QueryParamRuleDto query) {
        return paramRuleMapper.queryParamRule(query);
    }
}
