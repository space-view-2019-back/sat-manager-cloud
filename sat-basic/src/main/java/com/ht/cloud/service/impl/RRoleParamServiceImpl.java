package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.RRoleParamMapper;
import com.ht.cloud.model.entity.RRoleParam;
import com.ht.cloud.service.IRRoleParamService;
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
public class RRoleParamServiceImpl extends ServiceImpl<RRoleParamMapper, RRoleParam> implements IRRoleParamService {
    @Autowired
    private RRoleParamMapper roleParamMapper;

    @Override
    public List<String> getAssignInfoByRoleIds(List<Long> roleIds) {
        return roleParamMapper.getAssignInfoByRoleIds(roleIds);
    }

    @Override
    public Set<String> getAssignByRRoleIds(List<Long> roleIds) {
        if(CollectionUtil.isNotEmpty(roleIds)){
            return roleParamMapper.getAssignByRRoleIds(roleIds);
        }
        return new HashSet<>();
    }

    @Override
    public Set<String> getAssignInfoByUserId(Long userId, List<Long> satelliteIds) {
        return roleParamMapper.getAssignInfoByUserId(userId, false, satelliteIds);
    }

    @Override
    public void deleteRoleSatParam(Long roleId) {
        roleParamMapper.deleteRoleSatParam(roleId);

    }

    @Override
    public List<String> getRoleParam(Set<Long> roleIds) {
        return roleParamMapper.getRoleParam(roleIds);
    }


    @Override
    public Set<String> getAssignInfoByUserId(Long userId, boolean onlySat, List<Long> satelliteIds) {
        return roleParamMapper.getAssignInfoByUserId(userId, onlySat, satelliteIds);
    }

}
