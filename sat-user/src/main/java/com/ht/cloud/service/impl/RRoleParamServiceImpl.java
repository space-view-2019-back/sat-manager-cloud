package com.ht.cloud.service.impl;

import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.RRoleParamMapper;
import com.ht.cloud.entity.RRoleParam;
import com.ht.cloud.service.IRRoleParamService;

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
         return roleParamMapper.getAssignInfoByRoleId(roleId);
    }

    @Override
    public Set<String> getAssignInfoByUserId(Long userId,List<Long> satelliteIds) {
         return roleParamMapper.getAssignInfoByUserId(userId,false,satelliteIds);
    }

    @Override
    public void deleteRoleParam(Long roleId) {
        roleParamMapper.deleteRoleParam(roleId);
         
    }

    @Override
    public Set<String> getAssignInfoByUserId(Long userId, boolean onlySat, List<Long> satelliteIds) {
         return roleParamMapper.getAssignInfoByUserId(userId,onlySat,satelliteIds);
    }

}
