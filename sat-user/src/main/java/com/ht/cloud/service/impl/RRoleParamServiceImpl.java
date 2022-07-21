package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.RRoleParamMapper;
import com.ht.cloud.entity.RRoleParam;
import com.ht.cloud.service.IRRoleParamService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * <p>
 *  服务实现类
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
    public List<String> getAssignInfoByRoleId(Long roleId) {
        return roleParamMapper.getAssignInfoByRoleIds(Arrays.asList(roleId));
    }

    @Override
    public List<String> getAssignInfoByRoleIds(List<Long> roleIds) {
        return roleParamMapper.getAssignInfoByRoleIds(roleIds);
    }

    @Override
    public Set<String> getAssignByRRoleIds(List<Long> roleIds) {
        return roleParamMapper.getAssignByRRoleIds(roleIds);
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
    public Set<String> getAssignInfoByUserId(Long userId, boolean onlySat, List<Long> satelliteIds) {
         return roleParamMapper.getAssignInfoByUserId(userId,onlySat,satelliteIds);
    }

}
