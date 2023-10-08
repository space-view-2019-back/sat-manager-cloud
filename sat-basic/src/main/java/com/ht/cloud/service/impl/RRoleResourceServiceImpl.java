package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.RRoleResourceMapper;
import com.ht.cloud.model.entity.RRoleResource;
import com.ht.cloud.model.entity.SMenuResource;
import com.ht.cloud.service.IRRoleResourceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author wh
 * @since 2022-06-06
 */
@Service
public class RRoleResourceServiceImpl extends ServiceImpl<RRoleResourceMapper, RRoleResource> implements IRRoleResourceService {

    @Autowired
    private RRoleResourceMapper roleResourceMapper;

    @Override
    public List<SMenuResource> getRoleMenuResources(Set<Long> roleIds) {
        return roleResourceMapper.getRoleMenuResources(roleIds);
    }

    @Override
    public Set<String> getAssignByRRoleIds(List<Long> roleIds) {
        if(CollectionUtil.isNotEmpty(roleIds)){
            return roleResourceMapper.getAssignByRRoleIds(roleIds);
        }
       return new HashSet<>();
    }

}
