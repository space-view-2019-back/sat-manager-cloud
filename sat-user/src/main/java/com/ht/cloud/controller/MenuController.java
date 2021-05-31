package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.utils.JacksonUtil;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.stream.Collectors;

@RestController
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
    @Autowired
    ISUserService userService;
    @Autowired
    IRRoleParamService roleParamService;
    @Autowired
    private IBPackageService packageService;
    @Autowired
    private IBSatelliteService satelliteService;

    Map<Long, Map<String, BPackage>> satIdPkgCodeBPackageMap = new HashMap<>();
    public static Map<Long, BSatellite> satelliteIdBSatelliteMap;

    /**
     * 根据角色permissions生成菜单树
     *
     * @param request 请求
     * @return
     */
    @RequestMapping("/getMenuTreeByPermissions")
    public CommonResponse<List<SMenu>> getMenuTreeByPermissions(HttpServletRequest request) {
        /* 获取已登录用户信息 */
        Long userId = AuthUtil.getUserInfo(request).getId();
        SUser user = userService.lambdaQuery().eq(SUser::getId, userId).one();
        //从Redis中取出用户所拥有的菜单权限
        List<SMenu> menuList = menuService.getMenuByUserId(userId);
        /* 根据用户拥有权限的菜单生成菜单树 */
        List<SMenu> menuTree = getMenuTreeDesc(menuList);
        /* 获取用户拥有权限的参数 */
        List<Long> roleParams = roleParamService.queryUserParam(userId);
        //初始化satIdPkgCodeBPackageMap
        initSatIdPkgCodeBPackageMap();
        initSatelliteIdBSatelliteMap();
        Set<Long> paramIdSet = new HashSet(roleParams);
//        Set<Long> paramIdSet = user.getParamIdSet();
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
                    BPackage bPackage = satIdPkgCodeBPackageMap.get(satId).get(pkgCode);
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
                BSatellite satellites =satelliteIdBSatelliteMap.get(satId);
                menu.setName(satellites.getCnName() + "实时分包遥测");
                menu.setName("苏丹一号实时分包遥测");
                menu.setUrl("/");
                menu.setSort(parentIndex[0]);
                menu.setStatus(true);
                menu.setChildren(childrenMenus);
                parentIndex[0]++;
                menuTree.add(menu);
            });
        }
        List<SMenu> sortedMenuTree = this.sortMenuTree(menuTree);
        return CommonResponse.success(sortedMenuTree);
    }

    /**
     * 获取菜单权限树
     *
     * @return
     */
    @RequestMapping("/getMenuTree")
    public CommonResponse<List<SMenu>> getMenuTree() {
        /* 先获取菜单树 */
        List<SMenu> menuTreeAsc = this.getMenuTreeAsc(SystemGlobalConstant.TOP_MENU_ID);
        return CommonResponse.success(menuTreeAsc);
    }

    /**
     * 获取菜单权限树
     *
     * @return
     */
    @RequestMapping("/getMenuIdPermissionsMap")
    public CommonResponse<Map<Long, List<SPermission>>> getMenuIdPermissionsMap() {
        List<SPermission> permissionList = permissionService.lambdaQuery().list();
        Map<Long, List<SPermission>> menuIdPermissionMap = permissionList.stream().collect(Collectors.groupingBy(SPermission::getMenuId));
        return CommonResponse.success(menuIdPermissionMap);
    }

    /**
     * 通过Url获取整个菜单树
     *
     * @param url url
     * @return
     */
    @RequestMapping("/getMenuListByUrl")
    public CommonResponse<List<SMenu>> getMenuListByUrl(String url) {
        List<SMenu> sortedMenuList = new ArrayList<>();
        List<SMenu> menuList = menuService.lambdaQuery().eq(SMenu::getUrl, url).list();
        SMenu rootMenu = this.getMenuTreeDesc(menuList).get(0);
        sortedMenuList.add(rootMenu);

        List<SMenu> tempMenu;
        while ((tempMenu = rootMenu.getChildren()) != null) {
            sortedMenuList.add(tempMenu.get(0));
            rootMenu = rootMenu.getChildren().get(0);
        }
        return CommonResponse.success(sortedMenuList);
    }

    /**
     * 根据Url找到菜单
     *
     * @param url url
     * @return
     */
    @RequestMapping("/getMenuByUrl")
    public CommonResponse<SMenu> getMenuByUrl(String url) {
        SMenu menu = menuService.lambdaQuery().eq(SMenu::getUrl, url).one();
        return CommonResponse.success(menu);
    }

    /**
     * 从父Menu Id倒推子Menu，从而形成菜单树
     *
     * @param parentMenuId
     * @return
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
     *
     * @param menuList
     * @return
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
     * 生成MenuTree后菜单会不按sort排序，通过此方法时菜单树按照sort排序
     *
     * @param menuTrees 未排序的菜单树
     * @return menuTrees  排好序的菜单树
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

    /**
     * 初始化satIdPkgCodeBPackageMap
     */
    private void initSatIdPkgCodeBPackageMap() {
        /* b_package表缓存，key-satId value-pkgCodeBPackageMap */
        List<BPackage> packageList = packageService.list();
        // 根据satId分组
        Map<Long, List<BPackage>> satIdBPkgsMap = packageList.stream().collect(Collectors.groupingBy(BPackage::getSatelliteId));
        // 根据pkgCode分组
        Map<String, BPackage> pkgCodeBPkgMap = new HashMap<>();
        satIdBPkgsMap.forEach((satId, bPackages) -> {
            bPackages.forEach(bPkg -> {
                pkgCodeBPkgMap.put(bPkg.getPkgCode(), bPkg);
            });
            satIdPkgCodeBPackageMap.put(satId, pkgCodeBPkgMap);
        });
    }

    /**
     * 初始化satelliteMap
     */
    private void initSatelliteIdBSatelliteMap() {
        satelliteIdBSatelliteMap = new HashMap<>();
        List<BSatellite> satelliteByCondition = satelliteService.list();
        for (BSatellite bSatellite : satelliteByCondition) {
            satelliteIdBSatelliteMap.put(bSatellite.getId(), bSatellite);
        }
    }

    //缓存用户所拥有的菜单信息到Redis
    @RequestMapping("cacheUserMenu")
    public CommonResponse<Object> cacheUserMenu() {
        //获取所有userId
        Long userId = null;
        List<SUser> allUser = userService.list();
        for (SUser user : allUser) {
            userId = user.getId();
            Object menus = redisService.hGet(RedisGlobalConstant.HASH_SMC_USER_MENU, userId.toString());
            if (ObjectUtils.isNotEmpty(menus)){
                System.out.println("true");
                return CommonResponse.success(menus);
            }
        }
        return null;
    }
}
