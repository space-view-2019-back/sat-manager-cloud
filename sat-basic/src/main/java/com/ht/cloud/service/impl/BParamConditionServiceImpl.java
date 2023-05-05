package com.ht.cloud.service.impl;

import com.ht.cloud.entity.BParamCondition;
import com.ht.cloud.dao.mapper.BParamConditionMapper;
import com.ht.cloud.entity.BParamReport;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.service.IBParamConditionService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author wang
 * @since 2023-03-28
 */
@Service
public class BParamConditionServiceImpl extends ServiceImpl<BParamConditionMapper, BParamCondition> implements IBParamConditionService {

    @Autowired
    private  BParamConditionMapper paramConditionMapper;

    @Override
    public List<BParamCondition> getParamConditionList(Long conditionId, SUser loginUser) {
        return getParamConditionList(conditionId,null, loginUser);
    }

    @Override
    public List<BParamCondition> getParamConditionList(Long conditionId, Long satelliteId, SUser loginUser) {
        Set<Long> assignIdSet = loginUser.getRoleIds();
        assignIdSet.add(loginUser.getId());
        return paramConditionMapper.getParamConditionList(conditionId,satelliteId, assignIdSet);
    }
}
