package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.RRoleParamMapper;
import com.ht.cloud.entity.RRoleParam;
import com.ht.cloud.service.IRRoleParamService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-12
 */
@Service
public class RRoleParamServiceImpl extends ServiceImpl<RRoleParamMapper, RRoleParam> implements IRRoleParamService {

    @Autowired
    RRoleParamMapper roleParamMapper;

    @Override
    public List<Long> queryUserParam(Long userId) {
        return roleParamMapper.queryUserParam(userId);
    }
}
