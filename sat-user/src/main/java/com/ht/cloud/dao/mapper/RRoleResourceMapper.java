package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.RRoleResource;
import com.ht.cloud.entity.SMenu;
import com.ht.cloud.entity.SMenuResource;

import java.util.List;
import java.util.Set;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author wh
 * @since 2022-06-06
 */
public interface RRoleResourceMapper extends BaseMapper<RRoleResource> {

    /**
     * 获取角色菜单
     */
    List<SMenu> getRoleMenus(Set<Long> roleIds);

    /**
     * 获取角色菜单资源
     */
    List<SMenuResource> getRoleMenuResources(Set<Long> roleIds);
}
