package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.dto.menu.DeleteMenuDTO;
import com.ht.cloud.model.dto.menu.MenuCatalogueDTO;
import com.ht.cloud.model.dto.menu.MenuDTO;
import com.ht.cloud.model.dto.menu.MenuResourceDTO;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.UserPermissionModifyTypeEnum;
import com.ht.cloud.model.enums.UserPermissionTypeEnum;
import com.ht.cloud.model.vo.SelectVO;
import com.ht.cloud.model.vo.VxeTableVO;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.MenuUtil;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/menu")
public class MenuController {

    @Autowired
    private ISMenuService menuService;

    @Autowired
    private ISMenuResourceService menuResourceService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private ISUserService userService;

    @Autowired
    private IRUserPermissionService userPermissionService;

    @Autowired
    private IRRoleResourceService roleResourceService;

    @Autowired
    private IRRoleParamService roleParamService;

    /**
     * 获取用户角色分配信息
     *
     * @param userId
     * @return
     */

    @PostMapping(value = "/getResourceAssignInfo")
    @SaCheckPermission(value = {"roleManagement:display", "satelliteManagement:display"}, mode = SaMode.OR)
    public CommonResponse<?> getResourceAssignInfo(@RequestParam(name = "userId", required = false) Long userId,
                                                   @RequestParam(name = "roleIds", required = false) List<Long> roleIds,
                                                   @RequestParam(name = "satelliteIds", required = false) List<Long> satelliteIds) {
        Map<String, Object> retMap = new HashMap<>();
        boolean queryUser = false, queryRole = false;
        Set<String> userRoleRecSet = new HashSet<>();
        Set<String> userSatSet = new HashSet<>();
        Map<String, Integer> userCheckRecMap = new HashMap<>();
        Set<BSatellite> satList = new HashSet<>();

        if (ObjectUtil.isNotEmpty(userId) && ObjectUtil.isNotEmpty(userService.getById(userId))) {
            queryUser = true;
            //用户拥有的资源权限
            userRoleRecSet = menuResourceService.getAssignInfoByUserId(userId);
            //用户拥有的卫星权限
            userSatSet = roleParamService.getAssignInfoByUserId(userId, true, null);
            //用户自定义资源
            putUserResourceInfo(userCheckRecMap, userRoleRecSet, userId, UserPermissionTypeEnum.RESOURCE);
            //用户自定义卫星
            putUserResourceInfo(userCheckRecMap, userSatSet, userId, UserPermissionTypeEnum.SATELLITE);
            List<Long> satIdList = userSatSet.stream().filter(item -> SystemGlobalConstant.SAT.equals(item.substring(0, 3))).map(item -> Long.valueOf(item.substring(3))).collect(Collectors.toList());
            if (CollectionUtil.isNotEmpty(satIdList)) {
                satList.addAll(satelliteService.lambdaQuery().in(BSatellite::getId, satIdList).list());
            }
        }
        if (CollectionUtil.isNotEmpty(roleIds)) {
            queryRole = true;
        }
        if (CollectionUtil.isNotEmpty(satelliteIds)) {
            satList.clear();
            satList.addAll(satelliteService.lambdaQuery().in(BSatellite::getId, satelliteIds).list());
        }
        satList.stream().sorted(Comparator.comparing(BSatellite::getId));

        List<VxeTableVO> mainSelectVo = new ArrayList<>();
        getMenuList(true).getInfo().forEach(mainMenu -> {
            VxeTableVO mainVo = new VxeTableVO(mainMenu.getName(), mainMenu.getId().toString());
            mainSelectVo.add(mainVo);
            putSelectInfo(userCheckRecMap, satList, mainVo, mainMenu, mainSelectVo);
        });
        retMap.put("allResource", mainSelectVo);
        if (queryRole) {
            userRoleRecSet.addAll(menuResourceService.getAssignResourceByRole(roleIds, satelliteIds));
        }
        retMap.put("assignResource", new ArrayList<>(userRoleRecSet));
        return CommonResponse.success(retMap);
    }

    public void putUserResourceInfo(Map<String, Integer> userCheckRecMap, Set<String> srcSet, Long userId, UserPermissionTypeEnum type) {
        List<RUserPermission> userPerList = userPermissionService.getAssignInfoByUserId(userId, type, null);
        //拿自定义的角色参数
        userPerList.stream().collect(Collectors.groupingBy(RUserPermission::getModifyType))
                .forEach((modifyType, perList) -> {
                    perList.forEach(perInfo -> {
                        putUserResourceId(userCheckRecMap, srcSet, perInfo, type);
                    });
                });
    }

    private void putUserResourceId(Map<String, Integer> userCheckRecMap, Set<String> srcSet, RUserPermission perInfo, UserPermissionTypeEnum type) {
        String key = null;
        if (!type.equals(UserPermissionTypeEnum.SATELLITE)) {
            key = String.format(SystemGlobalConstant.SELECT_RESOURCE_ID_FMT, perInfo.getSatelliteId(), perInfo.getTypeDesc());
        } else {
            key = SystemGlobalConstant.SAT.concat(perInfo.getSatelliteId().toString());
        }
        if (UserPermissionModifyTypeEnum.ADD.equals(perInfo.getModifyType())) {
            srcSet.add(key);
        } else {
            srcSet.remove(key);
        }
        userCheckRecMap.put(key, perInfo.getModifyType().getType());
    }

    public void putSelectInfo(Map<String, Integer> userCheckRecMap, Set<BSatellite> satList, VxeTableVO vo, SMenu menu, List<VxeTableVO> retList) {
        menu.getChildren().forEach(subMenu -> {
            VxeTableVO subVo = new VxeTableVO(subMenu.getId().toString(), vo.getId(), subMenu.getName());
            if (subMenu.getType() == 3) {
                subVo.setRequired(subMenu.getRequire());
            }
            retList.add(subVo);
            if (menu.getType() == 2) {
                satList.forEach(satInfo -> {
                    String paramKey = String.format(SystemGlobalConstant.SELECT_RESOURCE_ID_FMT, satInfo.getId(), subVo.getId());
                    Integer status = 0;
                    if (userCheckRecMap.containsKey(paramKey)) {
                        status = userCheckRecMap.get(paramKey);
                    }
                    retList.add(new VxeTableVO(paramKey, subVo.getId(), satInfo.getCnName(), status));
                });
            }
            putSelectInfo(userCheckRecMap, satList, subVo, subMenu, retList);
        });
    }


    /**
     * 添加或修改目录
     *
     * @param menu
     * @return
     */
    @PostMapping("/saveOrUpdateCatalogue")
    @SaCheckPermission(value = "menuManagement:display")
    public CommonResponse<List<SMenu>> saveCatalogue(@Valid @RequestBody MenuCatalogueDTO menu) {
        SMenu addMenu = new SMenu();
        BeanUtil.copyProperties(menu, addMenu);
        addMenu.setParentId(ObjectUtil.isEmpty(menu.getParentId()) ? SystemGlobalConstant.TOP_MENU_ID : menu.getParentId());
        menuService.saveOrUpdate(addMenu);
        return CommonResponse.success();
    }


    /**
     * 添加或修改菜单
     *
     * @return
     */
    @PostMapping("/saveOrUpdateMenu")
    @SaCheckPermission(value = "menuManagement:display")
    public CommonResponse<List<SMenu>> saveOrUpdateMenu(@Valid @RequestBody MenuDTO menu) {
        SMenu addMenu = new SMenu();
        BeanUtil.copyProperties(menu, addMenu);
        boolean isAdd = ObjectUtil.isEmpty(menu.getId());
        addMenu.setParentId(ObjectUtil.isEmpty(menu.getParentId()) ? SystemGlobalConstant.TOP_MENU_ID : menu.getParentId());
        menuService.saveOrUpdate(addMenu);
        if (isAdd) {
            SMenuResource addRes = SMenuResource.builder().menuId(addMenu.getId()).code("display").name("页面访问").sort(-1).build();
            addRes.setResourceCode(String.format("%s:%s", addMenu.getUrl().substring(1), addRes.getCode()));
            menuResourceService.save(addRes);
        }
        return CommonResponse.success();
    }


    /**
     * 添加或修改资源
     *
     * @param menu
     * @return
     */
    @PostMapping("/saveOrUpdateResource")
    @SaCheckPermission(value = "menuManagement:display")
    public CommonResponse<List<SMenu>> saveOrUpdateResource(@Valid @RequestBody MenuResourceDTO menu) {
        SMenu dbMenu = menuService.getById(menu.getMenuId());
        if (ObjectUtil.isNull(dbMenu)) {
            return CommonResponse.error("菜单不存在");
        }
        SMenuResource resource = new SMenuResource();
        BeanUtil.copyProperties(menu, resource);
        resource.setResourceCode(String.format("%s:%s", dbMenu.getUrl().substring(1), resource.getCode()));
        menuResourceService.saveOrUpdate(resource);
        return CommonResponse.success();
    }

    /**
     * 菜单移除
     *
     * @param menu
     * @return
     */
    @PostMapping("/removeMenu")
    @SaCheckPermission(value = "menuManagement:display")
    public CommonResponse<?> removeMenu(@Valid @RequestBody DeleteMenuDTO menu) {
        if (menu.getType() == 3) {
            menuResourceService.lambdaUpdate().eq(SMenuResource::getId, menu.getId()).remove();
            roleResourceService.lambdaUpdate().eq(RRoleResource::getResourceId, menu.getId()).remove();
            userPermissionService.lambdaUpdate().eq(RUserPermission::getType, 1).eq(RUserPermission::getTypeDesc, menu.getId()).remove();
        } else {
            foreachRemoveMenu(Arrays.asList(menu.getId()));
            menuService.lambdaUpdate().eq(SMenu::getId, menu.getId()).remove();
        }
        return CommonResponse.success();
    }

    private void foreachRemoveMenu(List<Long> menuIds) {
        List<SMenu> queryMenus = menuService.lambdaQuery().in(SMenu::getParentId, menuIds).list();
        if (CollectionUtil.isNotEmpty(queryMenus)) {
            List<Long> queryIds = queryMenus.stream().map(item -> item.getId()).collect(Collectors.toList());
            menuService.lambdaUpdate().in(SMenu::getId, queryIds).remove();
            removeMenuResource(menuIds);
            foreachRemoveMenu(menuIds);
        } else if (CollectionUtil.isNotEmpty(menuIds)) {
            removeMenuResource(menuIds);
        }
    }

    private void removeMenuResource(List<Long> menuIds) {
        List<Long> menuResourceIdList = menuResourceService.lambdaQuery().in(SMenuResource::getMenuId, menuIds).list()
                .stream().map(item -> item.getId()).collect(Collectors.toList());
        if (CollectionUtil.isNotEmpty(menuResourceIdList)) {
            //移除菜单资源,及关联关系
            menuResourceService.lambdaUpdate().in(SMenuResource::getMenuId, menuIds).remove();
            roleResourceService.lambdaUpdate().in(RRoleResource::getResourceId, menuResourceIdList).remove();
            userPermissionService.lambdaUpdate().eq(RUserPermission::getType, 1)
                    .in(RUserPermission::getTypeDesc, menuResourceIdList).remove();

        }
    }


    /**
     * 获取目录列表
     *
     * @return
     */
    @GetMapping("/getCatalogueList")
    @SaCheckPermission(value = "menuManagement:display")
    public CommonResponse<List<SelectVO>> getCatalogueList() {
        return CommonResponse.success(menuService.getCatalogueList());
    }


    @GetMapping("/getMenuList")
    @SaCheckPermission(value = "menuManagement:display")
    public CommonResponse<List<SMenu>> getMenuList(Boolean status) {
        List<SMenu> menuList = menuService.lambdaQuery().eq(ObjectUtil.isNotEmpty(status), SMenu::getStatus, status).list();
        List<SMenuResource> menuResourceList = menuResourceService.list();
        Map<Long, List<SMenu>> menuGroupMap = menuList.stream().filter(item -> !MenuUtil.isRootParent(item.getParentId())).collect(Collectors.groupingBy(SMenu::getParentId));
        Map<Long, List<SMenuResource>> menuResourceGroupMap = menuResourceList.stream().collect(Collectors.groupingBy(SMenuResource::getMenuId));
        List<SMenu> retList = menuList.stream().filter(item -> MenuUtil.isRootParent(item.getParentId())).collect(Collectors.toList());
        retList.sort(Comparator.comparing(item -> item.getSort()));
        retList.forEach(mainItem -> {
            //URL为空，类型为目录,否则为菜单
            mainItem.setType(StrUtil.isEmptyIfStr(mainItem.getUrl()) ? 1 : 2);
            putMenuList(menuGroupMap, menuResourceGroupMap, mainItem, true);
        });
        return CommonResponse.success(retList);
    }

    @GetMapping("/getSelectMenuList")
    @SaCheckPermission(value = "menuManagement:display")
    public CommonResponse<List<SMenu>> getSelectMenuList() {
        List<SMenu> menuList = menuService.lambdaQuery().list();
        Map<Long, List<SMenu>> menuGroupMap = menuList.stream().filter(item -> !MenuUtil.isRootParent(item.getParentId())).collect(Collectors.groupingBy(SMenu::getParentId));
        List<SMenu> retList = menuList.stream().filter(item -> MenuUtil.isRootParent(item.getParentId())).collect(Collectors.toList());
        retList.sort(Comparator.comparing(item -> item.getSort()));
        retList.forEach(mainItem -> {
            //URL为空，类型为目录,否则为菜单
            mainItem.setType(StrUtil.isEmptyIfStr(mainItem.getUrl()) ? 1 : 2);
            putMenuList(menuGroupMap, null, mainItem, false);
        });
        return CommonResponse.success(retList);
    }


    private void putMenuList(Map<Long, List<SMenu>> menuGroupMap, Map<Long, List<SMenuResource>> menuResourceGroupMap, SMenu menu, boolean isMenu) {
        List<SMenu> checkList = menuGroupMap.get(menu.getId());
        if (CollectionUtil.isNotEmpty(checkList)) {
            menu.setChildren(checkList);
            checkList.sort(Comparator.comparing(item -> item.getSort()));
            checkList.stream().forEach(subMenu -> {
                subMenu.setParentIds(new ArrayList<>(menu.getParentIds()));
                subMenu.getParentIds().add(menu.getId());
                subMenu.setType(StrUtil.isEmptyIfStr(subMenu.getUrl()) ? 1 : 2);
                putMenuList(menuGroupMap, menuResourceGroupMap, subMenu, isMenu);
            });
        }
        putResourceList(menuResourceGroupMap, menu);
    }

    private void putResourceList(Map<Long, List<SMenuResource>> menuResourceGroupMap, SMenu subMenu) {
        if (CollectionUtil.isNotEmpty(menuResourceGroupMap)) {
            List<SMenuResource> menuResourceList = menuResourceGroupMap.get(subMenu.getId());
            if (CollectionUtil.isNotEmpty(menuResourceList)) {
                menuResourceList.forEach(menuResource -> {
                    SMenu recMen = new SMenu(menuResource.getId(), menuResource.getMenuId(), menuResource.getName(), menuResource.getInterfaceUrl(), menuResource.getCode(), menuResource.getSort());
                    recMen.setParentIds(new ArrayList<>(subMenu.getParentIds()));
                    recMen.getParentIds().add(subMenu.getId());
                    recMen.setRequire(menuResource.isRequire());
                    subMenu.getChildren().add(recMen);
                });
                subMenu.getChildren().sort(Comparator.comparing(item -> item.getSort()));
            }
        }
    }

}