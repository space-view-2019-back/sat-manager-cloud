package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.SUserMapper;
import com.ht.cloud.model.entity.SUser;
import com.ht.cloud.service.ISUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Set;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-04-30
 */
@Service
public class SUserServiceImpl extends ServiceImpl<SUserMapper, SUser> implements ISUserService {

    @Autowired
    private SUserMapper userMapper;

    @Override
    public Set<Long> queryHyPushParamSet() {
        return userMapper.queryPushParamSet("PUSH_HY_PARAM_USER");
    }

    @Override
    public Set<Long> queryEfPushParamSet() {
        return userMapper.queryPushParamSet("PUSH_8511_PARAM_USER");
    }

}
