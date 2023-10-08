package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BPermissionApplicationMapper;
import com.ht.cloud.model.dto.permission.QueryUserPermissionDTO;
import com.ht.cloud.model.entity.BPermissionApplication;
import com.ht.cloud.service.IBPermissionApplicationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author wh
 * @since 2022-06-10
 */
@Service
public class BPermissionApplicationServiceImpl extends ServiceImpl<BPermissionApplicationMapper, BPermissionApplication> implements IBPermissionApplicationService {

    @Autowired
    private BPermissionApplicationMapper permissionApplicationMapper;

    @Override
    public Page<BPermissionApplication> queryUserApplyPermission(QueryUserPermissionDTO query) {
        return permissionApplicationMapper.queryUserApplyPermission(query);
    }

}
