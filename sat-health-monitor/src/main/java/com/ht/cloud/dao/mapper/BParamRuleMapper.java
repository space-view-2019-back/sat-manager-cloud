package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.bo.BParamRuleBO;
import com.ht.cloud.entity.BParamRule;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author LJH
 * @since 2021-03-19
 */
public interface BParamRuleMapper extends BaseMapper<BParamRule> {

    List<BParamRuleBO> getBySatelliteId(Long satelliteId);
}
