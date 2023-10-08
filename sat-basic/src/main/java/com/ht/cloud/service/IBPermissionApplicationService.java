package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.dto.permission.QueryUserPermissionDTO;
import com.ht.cloud.model.entity.BPermissionApplication;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author wh
 * @since 2022-06-10
 */
public interface IBPermissionApplicationService extends IService<BPermissionApplication> {

    Page<BPermissionApplication> queryUserApplyPermission(QueryUserPermissionDTO query);
}
