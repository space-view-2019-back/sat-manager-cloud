package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.RUserPermissionMapper;
import com.ht.cloud.model.entity.RUserPermission;
import com.ht.cloud.model.enums.UserPermissionTypeEnum;
import com.ht.cloud.service.IRUserPermissionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author wh
 * @since 2022-06-06
 */
@Service
public class RUserPermissionServiceImpl extends ServiceImpl<RUserPermissionMapper, RUserPermission> implements IRUserPermissionService {

    @Autowired
    private RUserPermissionMapper userPermissionMapper;


    @Override
    public List<RUserPermission> getAssignInfoByUserId(Long userId, UserPermissionTypeEnum type, List<Long> satIds) {
        return getAssignInfoByUserId(Arrays.asList(userId), type, satIds);
    }

    @Override
    public List<RUserPermission> getAssignInfoByUserId(List<Long> userIds, UserPermissionTypeEnum type,
                                                       List<Long> satIds) {
        return getAssignInfoByUserId(userIds, Arrays.asList(type), satIds);
    }

    @Override
    public List<RUserPermission> getAssignInfoByUserId(List<Long> userIds, List<UserPermissionTypeEnum> types,
                                                       List<Long> satIds) {
        return userPermissionMapper.getAssignInfoByUserId(userIds, types.stream().map(item -> item.getType()).collect(Collectors.toList()), satIds);
    }

    @Override
    public List<RUserPermission> getUserPermissionByMenuId(List<Long> menuList, Long satelliteId) {
        return userPermissionMapper.getUserPermissionByMenuId(menuList,satelliteId);
    }

}
