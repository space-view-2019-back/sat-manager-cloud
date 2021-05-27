package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.bo.RRolePermissionBO;
import com.ht.cloud.entity.RRolePermission;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
public interface IRRolePermissionService extends IService<RRolePermission> {

    List<RRolePermissionBO> queryRolePermisison();
}
