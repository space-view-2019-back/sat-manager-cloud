package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.dto.user.QueryUserDTO;
import com.ht.cloud.entity.SMenu;
import com.ht.cloud.entity.SMenuResource;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.vo.RouterVO;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
public interface ISUserService extends IService<SUser> {

    Page<SUser> listPage(QueryUserDTO query);

    List<String> getUserSourceList();

    /**
     * 获取用户拥有权限的卫星id
     */
    Set<Long> getSatelliteIds(long userId);

    /**
     * 获取用户拥有权限的卫星id
     *
     * @param userId  用户id
     * @param roleIds 用户拥有的角色id
     */
    Set<Long> getSatelliteIds(long userId, Set<Long> roleIds);

    /**
     * 获取用户角色id
     */
    Set<Long> getRoleIds(Long userId);

    /**
     * 获取用户菜单（角色菜单+用户申请菜单）
     */
    List<SMenu> getMenus(List<SMenuResource> menuResources);

    /**
     * 获取用户菜单树
     */
    List<SMenu> getMenuTrees(List<SMenu> userMenus, Map<Long, SMenu> idsMenuMap);

    /**
     * 获取用户路由
     */
    List<RouterVO> getRouters(List<SMenu> userMenus, Map<Long, SMenu> idsMenuMap);

    /**
     * 获取用户资源（角色资源+用户申请资源）
     */
    List<SMenuResource> getMenuResources(Long userId);
}
