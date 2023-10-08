package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BParamRuleMapper;
import com.ht.cloud.model.dto.QueryParamRuleDto;
import com.ht.cloud.model.entity.BParamRule;
import com.ht.cloud.service.IBParamRuleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-08-02
 */
@Service
public class BParamRuleServiceImpl extends ServiceImpl<BParamRuleMapper, BParamRule> implements IBParamRuleService {
    @Autowired
    private BParamRuleMapper paramRuleMapper;

    @Override
    public List<BParamRule> queryParamRule(QueryParamRuleDto query) {
        return paramRuleMapper.queryParamRule(query);
    }
}
