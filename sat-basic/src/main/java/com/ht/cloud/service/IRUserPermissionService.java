package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.RUserPermission;
import com.ht.cloud.enums.UserPermissionTypeEnum;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author wh
 * @since 2022-06-06
 */
public interface IRUserPermissionService extends IService<RUserPermission> {

    List<RUserPermission> getAssignInfoByUserId(Long userId, UserPermissionTypeEnum type, List<Long> satIds);

    List<RUserPermission> getAssignInfoByUserId(List<Long> userId, UserPermissionTypeEnum type, List<Long> satIds);

    List<RUserPermission> getAssignInfoByUserId(List<Long> userId, List<UserPermissionTypeEnum> types, List<Long> satIds);

    List<RUserPermission> getUserPermissionByMenuId(List<Long> menuList,Long satelliteId);
}
