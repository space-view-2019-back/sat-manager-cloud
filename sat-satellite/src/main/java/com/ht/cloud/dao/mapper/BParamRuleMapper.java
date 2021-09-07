package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.entity.BParamRule;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author LJH
 * @since 2021-04-19
 */
public interface BParamRuleMapper extends BaseMapper<BParamRule> {

    IPage<BParamRule> queryRulePaging(Page<BParamRule> page, Long satelliteId, List<Long> paramIds);

    IPage<BParamRule> queryParamRulePaging(Page<BParamRule> page, Long satelliteId);
}
