package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.RRoleMapper;
import com.ht.cloud.entity.RRole;
import com.ht.cloud.entity.RUserRole;
import com.ht.cloud.service.IRRoleService;
import com.ht.cloud.service.IRUserRoleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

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

    @Autowired
    private IRUserRoleService userRoleService;

    @Override
    public List<RRole> getRoleList() {
        return roleMapper.getRoleList();
    }

    @Override
    public List<RRole> getRoleAssignInfo(Long userId) {
        return roleMapper.getRoleAssignInfo(userId);
    }

    @Override
    public Set<Long> getUserIdByTemplateId(Long templateId) {
        List<RRole> roleList = lambdaQuery().eq(RRole::getTemplateId, templateId).list();
        if (CollectionUtil.isNotEmpty(roleList)) {
            List<RUserRole> userRoleList = this.userRoleService.lambdaQuery().in(RUserRole::getRoleId, roleList.stream().map(item -> item.getId()).collect(Collectors.toList())).list();
            if (CollectionUtil.isNotEmpty(userRoleList)) {
                return userRoleList.stream().map(item -> item.getUserId()).collect(Collectors.toSet());
            }
        }
        return new HashSet<>();
    }

}
