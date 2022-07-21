package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.RRoleResource;
import com.ht.cloud.entity.SMenu;
import com.ht.cloud.entity.SMenuResource;

import java.util.List;
import java.util.Set;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author wh
 * @since 2022-06-06
 */
public interface IRRoleResourceService extends IService<RRoleResource> {
    /**
     * 获取角色菜单
     */
    List<SMenuResource> getRoleMenuResources(Set<Long> roleIds);

    /**
     * 获取角色菜单
     */
    List<SMenu> getRoleMenus(Set<Long> roleIds);

    Set<String> getAssignByRRoleIds(List<Long> collect);
}
