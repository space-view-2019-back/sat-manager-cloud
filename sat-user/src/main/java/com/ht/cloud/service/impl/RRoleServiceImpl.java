package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.RRoleMapper;
import com.ht.cloud.entity.RRole;
import com.ht.cloud.service.IRRoleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author wh
 * @since 2022-05-26
 */
@Service
public class RRoleServiceImpl extends ServiceImpl<RRoleMapper, RRole> implements IRRoleService {


    @Autowired
    private RRoleMapper roleMapper;

    @Override
    public List<RRole> getRoleList() {
        return roleMapper.getRoleList();
    }

    @Override
    public List<RRole> getRoleAssignInfo(Long userId) {
        return roleMapper.getRoleAssignInfo(userId);
    }

}
