package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.response.Response;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISMenuService;
import com.ht.cloud.service.ISPermissionService;
import com.ht.cloud.utils.ResponseUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/menu")
public class MenuController {
    @Autowired
    private ISMenuService menuService;

    @Autowired
    private ISPermissionService permissionService;

    @Autowired
    private IBParamService paramService;

    @Autowired
    IRedisService redisService;

    /**
     * 根据角色permissions生成菜单树
     */
    @ResponseBody
    @RequestMapping("/getMenuTreeByPermissions")
    public Object getMenuTreeByPermissions(HttpServletRequest request) {
        /* 获取已登录用户信息 */
        HttpSession session = request.getSession();
        SUser user = (SUser) session.getAttribute(RedisGlobalConstant.HASH_SMC_USER_USERINFO_ID);
        //SUser user = new SUser();
        /* 获取用户拥有权限的菜单 */
        Set<Long> menuIdSet = user.getMenuIdSet();
        List<SMenu> menuList = menuService.lambdaQuery()
                .in(SMenu::getId, menuIdSet)
                .eq(SMenu::getStatus, true)
                .orderByAsc(SMenu::getParentId, SMenu::getSort)
                .list();

        /* 根据用户拥有权限的菜单生成菜单树 */
        List<SMenu> menuTree = getMenuTreeDesc(menuList);

        /* 获取用户拥有权限的参数 */
        Set<Long> paramIdSet = user.getParamIdSet();
        if (CollectionUtil.isNotEmpty(paramIdSet)) {
            List<BParam> paramList = paramService.lambdaQuery().in(BParam::getId, paramIdSet).list();
            // 参数根据satelliteId分包,并按照卫星ID排序
            Map<Long, List<BParam>> satIdParamMap = new LinkedHashMap<>();
            paramList.stream().collect(Collectors.groupingBy(BParam::getSatelliteId))
                    .entrySet().stream().sorted(Map.Entry.comparingByKey())
                    .forEachOrdered(e -> satIdParamMap.put(e.getKey(), e.getValue()));
            // 遥测参数分包
            Map<Long, Map<String, List<BParam>>> satIdPkgParamsMap = new LinkedHashMap<>();
            satIdParamMap.forEach((satId, params) -> {
                Map<String, List<BParam>> pkgCodeParamMap = new LinkedHashMap<>();
                params.stream().collect(Collectors.groupingBy(item -> item.getParaCode().replaceAll("[0-9]+", "")))
                        .entrySet().stream()
                        .sorted(Map.Entry.comparingByKey())
                        .forEachOrdered(e -> pkgCodeParamMap.put(e.getKey(), e.getValue()));
                satIdPkgParamsMap.put(satId, pkgCodeParamMap);
            });

            /* 根据用户权限参数树生成菜单树 */
            final int[] parentIndex = {1};
            satIdPkgParamsMap.forEach((satId, pkgCodeParamsMap) -> {
                long parentId = IdUtil.getSnowflake(1, 1).nextId();
                List<SMenu> childrenMenus = new ArrayList();
                final int[] childIndex = {1};
                pkgCodeParamsMap.forEach((pkgCode, params) -> {
                    SMenu child = new SMenu();
                    child.setId(IdUtil.getSnowflake(1, 1).nextId());
                    child.setParentId(parentId);
                    // BPackage bPackage = DataCacheUtil.satIdPkgCodeBPackageMap.get(satId).get(pkgCode);
                    BPackage bPackage = (BPackage) redisService.get(RedisGlobalConstant.HASH_SMC_TELEMETRY_BPACKAGE_SATELLITEID_PKGFLAG_BPKG);
                    child.setName(pkgCode + bPackage.getPkgDesc());
                    child.setUrl("/telemetryDisplay/" + satId + "/" + pkgCode);
                    child.setSort(childIndex[0]);
                    child.setStatus(true);
                    childIndex[0]++;
                    childrenMenus.add(child);
                });

                SMenu menu = new SMenu();
                menu.setId(parentId);
                menu.setParentId(SystemGlobalConstant.TOP_MENU_ID);//顶层菜单ID
                BSatellite satellite = (BSatellite) redisService.get(RedisGlobalConstant.HASH_SMC_INFORMATION_BSATELLITE_ID);
                menu.setName(satellite.getEnName() + "实时分包遥测");
                menu.setUrl("/");
                menu.setSort(parentIndex[0]);
                menu.setStatus(true);
                menu.setChildren(childrenMenus);
                parentIndex[0]++;
                menuTree.add(menu);
            });
        }

        List<SMenu> sortedMenuTree = this.sortMenuTree(menuTree);
        return ResponseUtil.successResponse(sortedMenuTree);
    }

    /**
     * 获取菜单权限树
     */
    @ResponseBody
    @RequestMapping("/getMenuTree")
    public Object getMenuTree() {
        /* 先获取菜单树 */
        List<SMenu> menuTreeAsc = this.getMenuTreeAsc(SystemGlobalConstant.TOP_MENU_ID);
        return ResponseUtil.successResponse(menuTreeAsc);
    }

    /**
     * 获取菜单权限树
     */
    @ResponseBody
    @RequestMapping("/getMenuIdPermissionsMap")
    public Object getMenuIdPermissionsMap() {
        List<SPermission> permissionList = permissionService.lambdaQuery().list();
        Map<Long, List<SPermission>> menuIdPermissionMap = permissionList.stream().collect(Collectors.groupingBy(SPermission::getMenuId));
        return ResponseUtil.successResponse(menuIdPermissionMap);
    }

    /**
     * 通过Url获取整个菜单树
     */
    @ResponseBody
    @RequestMapping("/getMenuListByUrl")
    public Object getMenuListByUrl(String url) {
        List<SMenu> sortedMenuList = new ArrayList<>();
        List<SMenu> menuList = menuService.lambdaQuery().eq(SMenu::getUrl, url).list();
        SMenu rootMenu = this.getMenuTreeDesc(menuList).get(0);
        sortedMenuList.add(rootMenu);

        List<SMenu> tempMenu;
        while ((tempMenu = rootMenu.getChildren()) != null) {
            sortedMenuList.add(tempMenu.get(0));
            rootMenu = rootMenu.getChildren().get(0);
        }

        return ResponseUtil.successResponse(sortedMenuList);
    }

    /**
     * 从父Menu Id倒推子Menu，从而形成菜单树
     */
    private List<SMenu> getMenuTreeAsc(Long parentMenuId) {
        List<SMenu> childrenMenus = menuService.lambdaQuery()
                .eq(SMenu::getParentId, parentMenuId)
                .eq(SMenu::getStatus, true)
                .orderByAsc(SMenu::getParentId, SMenu::getSort).list();
        childrenMenus.forEach(item -> {
            Long id = item.getId();
            item.setChildren(this.getMenuTreeAsc(id));
        });
        return childrenMenus;
    }

    /**
     * 从子Menu倒推父Menu，从而形成菜单树
     */
    private List<SMenu> getMenuTreeDesc(List<SMenu> menuList) {
        List<SMenu> parentMenuList = new ArrayList<>();
        Map<Long, List<SMenu>> parentIdMenusMap = menuList.stream().collect(Collectors.groupingBy(SMenu::getParentId));
        parentIdMenusMap.forEach((parentMenuId, childrenMenu) -> {
            if (parentMenuId != SystemGlobalConstant.TOP_MENU_ID) {
                SMenu parentMenu = menuService.lambdaQuery().eq(SMenu::getId, parentMenuId).eq(SMenu::getStatus, true).one();
                parentMenu.setChildren(childrenMenu);
                parentMenuList.add(parentMenu);
            } else {
                parentMenuList.addAll(childrenMenu);
            }
        });
        if (CollectionUtil.isEmpty(parentMenuList)) {
            return new ArrayList<>();
        }
        if (parentIdMenusMap.size() == 1 && parentIdMenusMap.get(SystemGlobalConstant.TOP_MENU_ID) != null) {
            return parentMenuList;
        }
        return getMenuTreeDesc(parentMenuList);
    }

    /**
     * 根据Url找到菜单
     */
    @ResponseBody
    @RequestMapping("/getMenuByUrl")
    public Response getMenuByUrl(String url) {
        SMenu menu = menuService.lambdaQuery().eq(SMenu::getUrl, url).one();
        return ResponseUtil.successResponse(menu);
    }

    /**
     * 生成MenuTree后菜单会不按sort排序，通过此方法时菜单树按照sort排序
     */
    private List<SMenu> sortMenuTree(List<SMenu> menuTrees) {
        if (CollectionUtil.isEmpty(menuTrees)) {
            return null;
        }
        Collections.sort(menuTrees, Comparator.comparing(SMenu::getSort, Comparator.nullsLast(Integer::compareTo)));
        for (SMenu menuTree : menuTrees) {
            this.sortMenuTree(menuTree.getChildren());
        }
        return menuTrees;
    }
}
