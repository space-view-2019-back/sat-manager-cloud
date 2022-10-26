package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.dto.rule.QueryJudeRuleDTO;
import com.ht.cloud.entity.BWatchRule;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2022-08-11
 */
public interface BWatchRuleMapper extends BaseMapper<BWatchRule> {

    List<BWatchRule> queryList(@Param("query") QueryJudeRuleDTO dto);
}
