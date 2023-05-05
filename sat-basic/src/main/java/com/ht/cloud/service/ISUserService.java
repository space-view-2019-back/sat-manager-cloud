package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.bo.user.UserCacheInfo;
import com.ht.cloud.bo.user.UserCachePackage;
import com.ht.cloud.bo.user.UserCacheParam;
import com.ht.cloud.dto.user.QueryUserDTO;
import com.ht.cloud.entity.BParam;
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
 * @since 2020-06-18
 */
public interface ISUserService extends IService<SUser> {

    List<SUser> getUserByRoleId(Long roleId);

    SUser getUser(Long caretakerUserId);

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
     *
     * @param idsMenuMap 菜单id-菜单对象Map
     * @parma userMenus 用户菜单
     * @parma userResources 用户拥有的资源
     */
    List<RouterVO> getRouters(List<SMenu> userMenus, List<SMenuResource> userResources, Map<Long, SMenu> idsMenuMap);

    /**
     * 获取用户资源（角色资源+用户申请资源）
     */
    List<SMenuResource> getMenuResources(Long userId);

    /**
     * 获取用户参数（角色参数+用户申请参数）
     */
    UserCacheInfo getParamCacheInfo(Long userId, Set<Long> roleIds);

    /**
     * 根据资源代号，获取对应的用户
     *
     * @param resourceCode
     * @return
     */
    Set<Long> getUserIdByResource(String resourceCode);

    List<SUser> getUserByRoleName(String roleName,Long satelliteId);

    List<SUser> getUserIdsByCode(List<String> codeList,Long satelliteId);
}
