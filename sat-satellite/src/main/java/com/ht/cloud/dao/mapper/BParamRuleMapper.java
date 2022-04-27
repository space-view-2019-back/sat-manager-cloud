package com.ht.cloud.dao.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.dto.QueryParamRuleDto;
import com.ht.cloud.entity.BParamRule;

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
    
//    Page<BParamRule> queryParamRule(@Param("query") QueryParamRuleDto query,@Param(Constants.WRAPPER) Wrapper<BParamRule> queryWrapper);
    
    List<BParamRule> queryParamRule(@Param("query") QueryParamRuleDto query);
    
}
