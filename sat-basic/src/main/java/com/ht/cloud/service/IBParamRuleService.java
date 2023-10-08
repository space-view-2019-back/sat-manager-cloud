package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.dto.QueryParamRuleDto;
import com.ht.cloud.model.entity.BParamRule;

import java.util.List;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-08-02
 */
public interface IBParamRuleService extends IService<BParamRule> {
    List<BParamRule> queryParamRule(QueryParamRuleDto query);
}
