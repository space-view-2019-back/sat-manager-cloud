package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.RRolePermissionBO;
import com.ht.cloud.dao.mapper.RRolePermissionMapper;
import com.ht.cloud.entity.RRolePermission;
import com.ht.cloud.service.IRRolePermissionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
@Service
public class RRolePermissionServiceImpl extends ServiceImpl<RRolePermissionMapper, RRolePermission> implements IRRolePermissionService {
    @Autowired
    private RRolePermissionMapper rolePermissionMapper;

    @Override
    public List<RRolePermissionBO> queryRolePermisison() {
        return rolePermissionMapper.queryRolePermisison();
    }
}
