package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.toolkit.SerializationUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.dao.mapper.SUserMapper;
import com.ht.cloud.model.bo.user.UserCacheInfo;
import com.ht.cloud.model.bo.user.UserCachePackage;
import com.ht.cloud.model.bo.user.UserCacheParam;
import com.ht.cloud.model.bo.user.UserCacheSatellite;
import com.ht.cloud.model.dto.user.QueryUserDTO;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.UserPermissionModifyTypeEnum;
import com.ht.cloud.model.enums.UserPermissionTypeEnum;
import com.ht.cloud.model.enums.UserStatusEnum;
import com.ht.cloud.model.vo.RouterVO;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.extern.slf4j.Slf4j;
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
 * @since 2020-06-18
 */
@Slf4j
@Service
public class SUserServiceImpl extends ServiceImpl<SUserMapper, SUser> implements ISUserService {
    @Autowired
    private SUserMapper userMapper;

    private Map<Long, SUser> satMap = Collections.synchronizedMap(new HashMap<>());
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
    private IBParamService paramService;

    @Autowired
    private IBCustomizedParamService customizedParamService;

    @Autowired
    private ICustomRedisService customRedisService;

    @Autowired
    private IBPackageService packageService;

    @Autowired
    private IBCustomizedPackageService customizedPackageService;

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
        Set<Long> satelliteIds = new HashSet<>();
        if (CollectionUtil.isNotEmpty(roleIds)) {
            satelliteIds.addAll(roleParamService.lambdaQuery()
                    .select(RRoleParam::getSatelliteId)
                    .in(RRoleParam::getRoleId, roleIds)
                    .isNull(RRoleParam::getParamId)
                    .list()
                    .stream()
                    .map(RRoleParam::getSatelliteId)
                    .collect(Collectors.toSet()));
        }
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
        if (CollectionUtil.isEmpty(menuResources)) {
            return new ArrayList<>();
        }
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
                if(ObjectUtil.isNull(parentMenu)){
                    log.error("错误的ID {}",parentMenuId);
                    childrenMenu.forEach(item->{
                        log.error("错误的 childrenMenu ID {}", JacksonUtil.toJsonString(item));
                    });
                    return;
                }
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
    public List<RouterVO> getRouters(List<SMenu> userMenus, List<SMenuResource> userResources, Map<Long, SMenu> idsMenuMap) {
        List<SMenu> normalMenus = new ArrayList<>();
        List<SMenu> layoutMenus = new ArrayList<>();

        /* 分组用户资源 */
        Map<Long, Map<String, Integer>> menuIdSatResMap = new HashMap<>();
        // 根据菜单id分组
        Map<Long, List<SMenuResource>> menuIdResourcesMap = userResources.stream()
                .collect(Collectors.groupingBy(SMenuResource::getMenuId));
        // 根据卫星id与资源名构建Map
        menuIdResourcesMap.forEach((menuId, resources) -> {
            SMenu menu = idsMenuMap.get(menuId);
            if (ObjectUtil.isNull(menu)) {
                return;
            }
            Map<String, Integer> satResMap = new HashMap<>();
            resources.forEach(resource -> {
                String resCode = resource.getCode();
                if (menu.getSatelliteRelated()) {
                    Long satelliteId = resource.getSatelliteId();
                    satResMap.put(String.format("%s_%s", satelliteId, resCode), 1);
                } else {
                    satResMap.put(resCode, 1);
                }
            });
            menuIdSatResMap.put(menuId, satResMap);
        });

        /* 菜单分类 */
        for (SMenu userMenu : userMenus) {
            /* 外链不生成路由 */
            if (userMenu.getExternal()) {
                continue;
            }
            if (userMenu.getLayoutContent()) {
                layoutMenus.add(userMenu);
            } else {
                normalMenus.add(userMenu);
            }
        }

        /*  构建路由 */
        List<RouterVO> routers = new ArrayList<>();
        normalMenus.forEach(normalMenu -> {
            RouterVO routerVO = new RouterVO();
            routerVO.setName(normalMenu.getName());
            routerVO.setPath(normalMenu.getUrl());
            routerVO.setComponent(normalMenu.getComponent());
            /* 设置路由元信息 */
            Map<String, Object> meta = new HashMap<>();
            meta.put("satelliteRelated", normalMenu.getSatelliteRelated());
            meta.put("resourceCodeMap", menuIdSatResMap.get(normalMenu.getId()));
            meta.put("menuId", normalMenu.getId());
            routerVO.setMeta(meta);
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
            /* 设置路由元信息 */
            Map<String, Object> meta = new HashMap<>();
            meta.put("satelliteRelated", layoutMenu.getSatelliteRelated());
            meta.put("resourceCodeMap", menuIdSatResMap.get(layoutMenu.getId()));
            meta.put("menuId", layoutMenu.getId());
            routerVO.setMeta(meta);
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
        List<SMenuResource> menuResources = new ArrayList<>();
        if (CollectionUtil.isNotEmpty(roleIds)) {
            List<SMenuResource> roleMenuResources = roleResourceService.getRoleMenuResources(roleIds);
            menuResources.addAll(roleMenuResources);
        }
        /* 获取用户资源 */
        List<RUserPermission> userResources = userPermissionService.lambdaQuery()
                .eq(RUserPermission::getUserId, userId)
                .eq(RUserPermission::getType, UserPermissionTypeEnum.RESOURCE)
                .list();
        // 区分要新增与移除的资源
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
                SMenuResource menuResource = SerializationUtils.clone(idMenuResourceMap.get(resourceId));
                menuResource.setSatelliteId(userAddResource.getSatelliteId());
                menuResources.add(menuResource);
            }
        }
        // 删除资源
        if (CollectionUtil.isNotEmpty(userRemoveResources)) {
            Set<String> resourceIdSatIdSet = userRemoveResources.stream()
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

    @Override
    public UserCacheInfo getParamCacheInfo(Long userId, Set<Long> roleIds) {
        Set<Long> paramIds = new HashSet<>();
        Set<Long> cusParamIds = new HashSet<>();
        TimeInterval timeInterval = DateUtil.timer();
        if (CollectionUtil.isNotEmpty(roleIds)) {
            List<String> roleParamList = roleParamService.getRoleParam(roleIds);
            log.info("roleParamList 耗时 {} ms",timeInterval.intervalMs());
            timeInterval.restart();
            timeInterval.restart();
            if (CollectionUtil.isNotEmpty(roleParamList)) {
                /* 区分系统参数 和自定义参数 */
                roleParamList.forEach(item->{
                    if(StrUtil.isNotEmpty(item)){
                        String customized =  item.substring(0,1);
                        Long paramId =  Long.valueOf(item.substring(2));
                        if(SystemGlobalConstant.ONE.equals(customized)){
                            cusParamIds.add(paramId);
                        }else{
                            paramIds.add(paramId);
                        }
                    }
                });
            }
            log.info("查询角色系统参数 耗时 {} ms",timeInterval.intervalMs());
            timeInterval.restart();
        }
        /* 查询用户申请的参数 */
        userPermissionService.lambdaQuery()
                .eq(RUserPermission::getUserId, userId)
                .in(RUserPermission::getType, Arrays.asList(UserPermissionTypeEnum.PARAM, UserPermissionTypeEnum.CUSTOMIZED_PARAM))
                .list()
                .forEach(item -> {
                    boolean isParam = UserPermissionTypeEnum.PARAM.equals(item.getType());
                    switch (item.getModifyType()) {
                        case ADD:
                            if (isParam) {
                                paramIds.add(item.getTypeDesc());
                            } else {
                                cusParamIds.add(item.getTypeDesc());
                            }
                            break;
                        case REMOVE:
                            if (isParam) {
                                paramIds.remove(item.getTypeDesc());
                            } else {
                                cusParamIds.remove(item.getTypeDesc());
                            }
                            break;
                        default:
                    }
                });
        log.info("查询用户申请的参数 耗时 {} ms",timeInterval.intervalMs());
        timeInterval.restart();

        List<UserCacheParam> normalParamList = new ArrayList<>();
        /* 正常参数 */
        if (CollectionUtil.isNotEmpty(paramIds)) {
            Map<Long, BParam> idBParamMap = this.customRedisService.getIdBParamMap();
            log.info("参数缓存获取 耗时 {} ms",timeInterval.intervalMs());
            timeInterval.restart();
            paramIds.forEach(paramId -> {
                BParam param = idBParamMap.get(paramId);
                if(ObjectUtil.isNotNull(param) && ObjectUtil.isNotNull( param.getPkgId())){
                    normalParamList.add(UserCacheParam.newCacheParam(param));
                }else{
//                    log.error("出现错误参数，请留意检查！！！【{}】",paramId);
                }
            });
            log.info("正常参数添加转换 耗时 {} ms",timeInterval.intervalMs());
            timeInterval.restart();
        }
        UserCacheInfo userCacheInfo = new UserCacheInfo();
       if(CollectionUtil.isNotEmpty(normalParamList)){
            Set<Long> packageIdSet = normalParamList.stream().map(item->item.getPkgId()).collect(Collectors.toSet());
            Map<Long,List<UserCachePackage>> cachePackageMap = packageService.lambdaQuery().in(BPackage::getId,packageIdSet).list().stream().map(item->UserCachePackage.newCachePackage(item))
                    .collect(Collectors.groupingBy(UserCachePackage::getSatelliteId));
            Map<Long,List<UserCacheParam>> cacheParamMap =  normalParamList.stream().collect(Collectors.groupingBy(UserCacheParam::getPkgId));
            cachePackageMap.forEach((satId,pkgList)->{
               Collections.sort(pkgList, Comparator.comparing(UserCachePackage::getPkgCode));
               UserCacheSatellite cacheSatellite = new UserCacheSatellite(satId);
               cacheSatellite.setCachePackageList(pkgList);
               pkgList.forEach((pkgInfo)->{
                   List<UserCacheParam> cacheParamList =  cacheParamMap.get(pkgInfo.getId());
                   Collections.sort(cacheParamList, Comparator.comparing(UserCacheParam::getParaCode));
                   pkgInfo.setCacheParamList(cacheParamList);
               });
               userCacheInfo.getCacheSatelliteMap().put(satId,cacheSatellite);
           });
           log.info("正常包参映射 耗时 {} ms",timeInterval.intervalMs());
           timeInterval.restart();
       }
        List<UserCacheParam> customizedParamList = new ArrayList<>();
        /* 自定义参数 */
        customizedParamService.lambdaQuery().eq(BCustomizedParam::getUserId, userId).or(CollectionUtil.isNotEmpty(cusParamIds), item -> item.in(BCustomizedParam::getId, cusParamIds)).list().forEach(item -> {
            customizedParamList.add(UserCacheParam.newCacheParam(BParam.convertBCustomizedParam(item)));
        });
        log.info("自定义参数 耗时 {} ms",timeInterval.intervalMs());
        timeInterval.restart();
        if(CollectionUtil.isNotEmpty(customizedParamList)){
            Set<Long> packageIdSet = customizedParamList.stream().map(item->item.getPkgId()).collect(Collectors.toSet());
            Map<Long,List<UserCachePackage>> cachePackageMap = customizedPackageService.lambdaQuery().in(BCustomizedPackage::getId,packageIdSet).list().stream()
                    .map(item->UserCachePackage.newCachePackage(BPackage.convertBCustomizedPackage(item)))
                    .collect(Collectors.groupingBy(UserCachePackage::getSatelliteId));
            Map<Long,List<UserCacheParam>> cacheParamMap =  customizedParamList.stream().collect(Collectors.groupingBy(UserCacheParam::getPkgId));
            cachePackageMap.forEach((satId,pkgList)->{
                Collections.sort(pkgList, Comparator.comparing(UserCachePackage::getPkgCode));
                UserCacheSatellite cacheSatellite = userCacheInfo.getCacheSatelliteMap().getOrDefault(satId,new UserCacheSatellite(satId));
                cacheSatellite.getCachePackageList().addAll(pkgList);
                pkgList.forEach((pkgInfo)->{
                    List<UserCacheParam> cacheParamList =  cacheParamMap.get(pkgInfo.getId());
                    Collections.sort(cacheParamList, Comparator.comparing(UserCacheParam::getParaCode));
                    pkgInfo.getCacheParamList().addAll(cacheParamList);
                });
                userCacheInfo.getCacheSatelliteMap().put(satId,cacheSatellite);
            });
        }
        log.info("自定义包参映射 耗时 {} ms",timeInterval.intervalMs());
        timeInterval.restart();
        return userCacheInfo;
    }

    @Override
    public Set<Long> getUserIdByResource(String resourceCode) {
        List<SMenuResource> resourceList = menuResourceService.lambdaQuery().eq(SMenuResource::getCode, resourceCode).list();
        if (CollectionUtil.isNotEmpty(resourceList)) {
            Long resourceId = resourceList.get(0).getId();
            Set<Long> userIdSet = new HashSet<>();
            List<Long> roleIdList = roleResourceService.lambdaQuery().eq(RRoleResource::getResourceId, resourceId).list().stream().map(item -> item.getRoleId()).collect(Collectors.toList());
            if (CollectionUtil.isNotEmpty(resourceList)) {
                userIdSet.addAll(userRoleService.lambdaQuery().in(RUserRole::getRoleId, roleIdList).list().stream().map(item -> item.getUserId()).collect(Collectors.toSet()));
            }
            userPermissionService.lambdaQuery()
                    .eq(RUserPermission::getTypeDesc, resourceId)
                    .eq(RUserPermission::getType, UserPermissionTypeEnum.PARAM)
                    .list()
                    .forEach(item -> {
                        switch (item.getModifyType()) {
                            case ADD:
                                userIdSet.add(item.getSatelliteId());
                                break;
                            case REMOVE:
                                userIdSet.remove(item.getSatelliteId());
                                break;
                            default:
                        }
                    });
            return userIdSet;
        }
        return new HashSet<>();
    }

    @Override
    public List<SUser> getUserByRoleName(String roleName, Long satelliteId) {
        return userMapper.getUserByRoleName(roleName, satelliteId);
    }

    @Override
    public List<SUser> getUserIdsByCode(List<String> codeList, Long satelliteId) {
        List<Long> menuIdList = menuResourceService.getResourceId(codeList);
        if (ObjectUtil.isEmpty(menuIdList)) {
            return null;
        }
        Set<Long> userIds = userMapper.getUserIdsByMenuId(menuIdList, satelliteId);
        userPermissionService.getUserPermissionByMenuId(menuIdList, satelliteId).forEach(item -> {
            if (item.getModifyType().equals(UserPermissionModifyTypeEnum.ADD)) {
                userIds.add(item.getUserId());
            } else {
                userIds.remove(item.getUserId());
            }
        });
        if (CollectionUtil.isNotEmpty(userIds)) {
            return lambdaQuery().select(SUser::getId, SUser::getNickname, SUser::getPosition, SUser::getAvatar, SUser::getMobile).in(SUser::getId, userIds).orderByDesc(SUser::getId).list();
        }
        return null;
    }

    @Override
    public List<SUser> getUserByRoleId(Long roleId) {
        return userMapper.getUserByRoleId(roleId);
    }

    @Override
    public SUser getUser(Long id) {
        if (ObjectUtil.isEmpty(id)) {
            return null;
        }
        SUser ety = satMap.get(id);
        if (ObjectUtil.isEmpty(ety)) {
            ety = getById(id);
            ety.setPassword(null);
            ety.setUsername(null);
            satMap.put(id, ety);
            return ety;
        }
        return ety;
    }

}
