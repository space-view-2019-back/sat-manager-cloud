package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.model.dto.QueryParamRuleDto;
import com.ht.cloud.model.entity.BParamRule;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-08-02
 */
public interface BParamRuleMapper extends BaseMapper<BParamRule> {
    List<BParamRule> queryParamRule(@Param("query") QueryParamRuleDto query);
}
