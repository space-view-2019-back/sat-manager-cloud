package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.dao.mapper.SUserMapper;
import com.ht.cloud.dto.user.QueryUserDTO;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.UserPermissionModifyTypeEnum;
import com.ht.cloud.enums.UserPermissionTypeEnum;
import com.ht.cloud.enums.UserStatusEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.vo.RouterVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
@Service
public class SUserServiceImpl extends ServiceImpl<SUserMapper, SUser> implements ISUserService {

    @Autowired
    private IRRoleParamService roleParamService;

    @Autowired
    private IRUserPermissionService userPermissionService;

    @Autowired
    private IRUserRoleService userRoleService;

    @Autowired
    private IRRoleResourceService roleResourceService;

    @Autowired
    private ISMenuResourceService menuResourceService;

    @Autowired
    private ISMenuService menuService;

    @Autowired
    private SUserMapper userMapper;

    @Override
    public Page<SUser> listPage(QueryUserDTO query) {
        return userMapper.listPage(query);
    }

    @Override
    public List<String> getUserSourceList() {
        return userMapper.getUserSourceList();
    }

    @Override
    public Set<Long> getSatelliteIds(long userId) {
        Set<Long> satelliteIds = roleParamService.getAssignInfoByUserId(userId, true, null)
                .stream().map(item -> Long.parseLong(item.substring(3)))
                .collect(Collectors.toSet());
        userPermissionService.lambdaQuery()
                .eq(RUserPermission::getUserId, userId)
                .eq(RUserPermission::getType, UserPermissionTypeEnum.SATELLITE)
                .list()
                .forEach(item -> {
                    switch (item.getModifyType()) {
                        case ADD:
                            satelliteIds.add(item.getSatelliteId());
                            break;
                        case REMOVE:
                            satelliteIds.remove(item.getSatelliteId());
                            break;
                        default:
                    }
                });
        return satelliteIds;
    }

    @Override
    public Set<Long> getSatelliteIds(long userId, Set<Long> roleIds) {
        Set<Long> satelliteIds = roleParamService.lambdaQuery()
                .select(RRoleParam::getSatelliteId)
                .in(RRoleParam::getRoleId, roleIds)
                .isNull(RRoleParam::getParamId)
                .list()
                .stream()
                .map(RRoleParam::getSatelliteId)
                .collect(Collectors.toSet());

        userPermissionService.lambdaQuery()
                .eq(RUserPermission::getUserId, userId)
                .eq(RUserPermission::getType, UserPermissionTypeEnum.SATELLITE)
                .list()
                .forEach(item -> {
                    switch (item.getModifyType()) {
                        case ADD:
                            satelliteIds.add(item.getSatelliteId());
                            break;
                        case REMOVE:
                            satelliteIds.remove(item.getSatelliteId());
                            break;
                        default:
                    }
                });
        return satelliteIds;
    }

    @Override
    public Set<Long> getRoleIds(Long userId) {
        return userRoleService.lambdaQuery()
                .select(RUserRole::getRoleId)
                .eq(RUserRole::getUserId, userId)
                .eq(RUserRole::getStatus, UserStatusEnum.ENABLED)
                .list()
                .stream()
                .map(RUserRole::getRoleId)
                .collect(Collectors.toSet());
    }

    @Override
    public List<SMenu> getMenus(List<SMenuResource> menuResources) {
        Set<Long> menuIds = menuResources
                .stream()
                .map(SMenuResource::getMenuId)
                .collect(Collectors.toSet());
        /* 获取资源菜单 */
        return menuService.lambdaQuery()
                .in(SMenu::getId, menuIds)
                .eq(SMenu::getStatus, true)
                .list();
    }

    @Override
    public List<SMenu> getMenuTrees(List<SMenu> userMenus, Map<Long, SMenu> idsMenuMap) {
        /* 组装MenuTrees */
        List<SMenu> parentMenuList = new ArrayList<>();
        Map<Long, List<SMenu>> parentIdMenusMap = new HashMap<>();
        userMenus.stream()
                .collect(Collectors.groupingBy(SMenu::getParentId))
                .forEach((parentId, children) -> {
                    List<SMenu> sortedChildren = children.stream()
                            .sorted(Comparator.comparing(SMenu::getSort))
                            .collect(Collectors.toList());
                    parentIdMenusMap.put(parentId, sortedChildren);
                });
        parentIdMenusMap.forEach((parentMenuId, childrenMenu) -> {
            if (!SystemGlobalConstant.TOP_MENU_ID.equals(parentMenuId)) {
                SMenu parentMenu = idsMenuMap.get(parentMenuId);
                parentMenu.setChildren(childrenMenu);
                parentMenuList.add(parentMenu);
            } else {
                parentMenuList.addAll(childrenMenu);
            }
        });
        if (CollectionUtil.isEmpty(parentMenuList)) {
            return new ArrayList<>();
        }
        if (parentIdMenusMap.size() == 1 && ObjectUtil.isNotNull(parentIdMenusMap.get(SystemGlobalConstant.TOP_MENU_ID))) {
            return parentMenuList;
        }
        return getMenuTrees(parentMenuList, idsMenuMap);
    }

    @Override
    public List<RouterVO> getRouters(List<SMenu> userMenus, Map<Long, SMenu> idsMenuMap) {
        List<SMenu> normalMenus = new ArrayList<>();
        List<SMenu> layoutMenus = new ArrayList<>();

        /* 菜单分类 */
        for (SMenu userMenu : userMenus) {
            /* 外链不生成路由 */
            if (userMenu.getExternal()) {
                continue;
            }
            if (userMenu.getHidden()) {
                normalMenus.add(userMenu);
            } else {
                layoutMenus.add(userMenu);
            }
        }

        /*  构建路由 */
        List<RouterVO> routers = new ArrayList<>();
        normalMenus.forEach(normalMenu -> {
            RouterVO routerVO = new RouterVO();
            routerVO.setName(normalMenu.getName());
            routerVO.setPath(normalMenu.getUrl());
            routerVO.setComponent(normalMenu.getComponent());
            routers.add(routerVO);
        });
        // 构建layout
        RouterVO layoutRouter = new RouterVO();
        layoutRouter.setName("layout");
        layoutRouter.setPath("/");
        layoutRouter.setComponent("system/layout/Layout");
        layoutRouter.setRedirect("/dashboard");
        List<RouterVO> layoutChildren = new ArrayList<>();
        layoutMenus.forEach(layoutMenu -> {
            RouterVO routerVO = new RouterVO();
            routerVO.setName(layoutMenu.getName());
            routerVO.setPath(layoutMenu.getUrl());
            routerVO.setComponent(layoutMenu.getComponent());
            layoutChildren.add(routerVO);
        });
        layoutRouter.setChildren(layoutChildren);
        routers.add(layoutRouter);

        return routers;
    }

    @Override
    public List<SMenuResource> getMenuResources(Long userId) {
        Set<Long> roleIds = getRoleIds(userId);
        /* 获取角色资源 */
        List<SMenuResource> menuResources = roleResourceService.getRoleMenuResources(roleIds);

        /* 获取用户资源 */
        List<RUserPermission> userResources = userPermissionService.lambdaQuery()
                .eq(RUserPermission::getUserId, userId)
                .eq(RUserPermission::getType, UserPermissionTypeEnum.RESOURCE)
                .list();
        List<RUserPermission> userAddResources = new ArrayList<>();
        List<RUserPermission> userRemoveResources = new ArrayList<>();
        userResources.forEach(userResource -> {
            if (UserPermissionModifyTypeEnum.ADD.equals(userResource.getModifyType())) {
                userAddResources.add(userResource);
            } else if (UserPermissionModifyTypeEnum.REMOVE.equals(userResource.getModifyType())) {
                userRemoveResources.add(userResource);
            }
        });

        /* 基于角色资源移除或新增资源 */
        // 新增资源
        if (CollectionUtil.isNotEmpty(userAddResources)) {
            Set<Long> addResourceIds = userAddResources.stream()
                    .map(RUserPermission::getTypeDesc)
                    .collect(Collectors.toSet());
            Map<Long, SMenuResource> idMenuResourceMap = menuResourceService.lambdaQuery()
                    .in(SMenuResource::getId, addResourceIds)
                    .list()
                    .stream()
                    .collect(Collectors.toMap(SMenuResource::getId, e -> e));
            for (RUserPermission userAddResource : userAddResources) {
                Long resourceId = userAddResource.getTypeDesc();
                SMenuResource menuResource = idMenuResourceMap.get(resourceId);
                menuResource.setSatelliteId(userAddResource.getSatelliteId());
                menuResources.add(menuResource);
            }
        }
        // 删除资源
        if (CollectionUtil.isNotEmpty(userRemoveResources)) {
            Set<String> resourceIdSatIdSet = userAddResources.stream()
                    .map(e -> String.format("%s_%s", e.getTypeDesc(), e.getSatelliteId()))
                    .collect(Collectors.toSet());
            menuResources = menuResources.stream()
                    .filter(e -> {
                        String resourceIdSatId = String.format("%s_%s", e.getId(), e.getSatelliteId());
                        return !resourceIdSatIdSet.contains(resourceIdSatId);
                    })
                    .collect(Collectors.toList());
        }

        return menuResources;
    }
}
