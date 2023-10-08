package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.model.dto.rule.QueryJudeRuleDTO;
import com.ht.cloud.model.entity.BWatchRule;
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
