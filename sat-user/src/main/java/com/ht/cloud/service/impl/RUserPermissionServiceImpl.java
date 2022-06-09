package com.ht.cloud.service.impl;

import com.ht.cloud.entity.RUserPermission;
import com.ht.cloud.dao.mapper.RUserPermissionMapper;
import com.ht.cloud.service.IRUserPermissionService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 *  服务实现类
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
    public List<RUserPermission> getAssignInfoByUserId(Long userId,Integer type,List<Long> satIds) {
         return userPermissionMapper.getAssignInfoByUserId(userId,type,satIds);
    }

}
