package com.ht.cloud.controller;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import javax.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.dto.menu.DeleteMenuDTO;
import com.ht.cloud.dto.menu.MenuCatalogueDTO;
import com.ht.cloud.dto.menu.MenuDTO;
import com.ht.cloud.dto.menu.MenuResourceDTO;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.RRoleResource;
import com.ht.cloud.entity.RUserPermission;
import com.ht.cloud.entity.SMenu;
import com.ht.cloud.entity.SMenuResource;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IRRoleResourceService;
import com.ht.cloud.service.IRUserPermissionService;
import com.ht.cloud.service.ISMenuResourceService;
import com.ht.cloud.service.ISMenuService;
import com.ht.cloud.service.ISUserService;
import com.ht.cloud.vo.SelectVo;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;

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
    
    
    /**
     * 获取用户角色分配信息
     * @param userId
     * @return
     */
    @GetMapping(value = "/getAssignInfo")
    public CommonResponse<?> getAssignInfo(@RequestParam(name ="userId",required = false) Long userId,
                        @RequestParam(name ="roleIds",required = false) List<Long> roleIds) {
        Map<String,Object> retMap = new HashMap<>();
        boolean queryUser = false,queryRole=false;
        
        Set<String> userRoleRecSet = new HashSet<>();
        Set<String> userAddRecSet = new HashSet<>();
        Set<String> userRemoveRecSet = new HashSet<>();
        if(ObjectUtil.isNotEmpty(userId) && ObjectUtil.isNotEmpty(userService.getById(userId)) ) {
            queryUser = true;
            userRoleRecSet = menuResourceService.getAssignInfoByUserId(userId);
            List<RUserPermission> userPerList = userPermissionService.getAssignInfoByUserId(userId,2,null);
            //拿自定义的角色参数
            userPerList.stream().collect(Collectors.groupingBy(RUserPermission::getModifyType))
            .forEach((modifyType,perList)->{
                if(modifyType == 1) {
                    perList.forEach(perInfo->{
                        userAddRecSet.add(String.format(SystemGlobalConstant.SELECT_ID_FMT,perInfo.getSatelliteId(),perInfo.getTypeDesc()));
                    });
                }if(modifyType == 2) {
                    perList.forEach(perInfo->{
                        userRemoveRecSet.add(String.format(SystemGlobalConstant.SELECT_ID_FMT,perInfo.getSatelliteId(),perInfo.getTypeDesc()));
                    });
                }
            });
        }
        
        if(CollectionUtil.isNotEmpty(roleIds)) {
            queryRole = true;
        } 
        
        List<BSatellite> satList = satelliteService.lambdaQuery().eq(BSatellite::getStatus, true).list();
        List<SelectVo>  mainSelectVo = new ArrayList<>();
        
        getMenuList(true).getInfo().forEach(mainMenu->{
            SelectVo mainVo = new SelectVo(mainMenu.getName(), mainMenu.getId().toString());
            mainMenu.getChildren().forEach(subMenu->{
                putSelectInfo(userAddRecSet,userRemoveRecSet,satList, mainVo, mainMenu);
            });
        });
        
        retMap.put("allResource", mainSelectVo);
        retMap.put("assignResource", new ArrayList<>());
        if(queryRole) {
            retMap.put("assignResource", menuResourceService.getAssignResourceByRole(roleIds));
        }
        if(queryUser) {
            userRoleRecSet.removeAll(userRemoveRecSet);
            userRoleRecSet.addAll(userAddRecSet);
            retMap.put("assignResource", new ArrayList<>(userRoleRecSet));
        }
        return CommonResponse.success(retMap);
    }
    
    
    private void putSelectInfo(Set<String> userAddRecSet,Set<String> userRemoveRecSet,List<BSatellite> satList ,SelectVo vo ,SMenu menu) {
        menu.getChildren().forEach(subMenu->{
            SelectVo subVo = new SelectVo(subMenu.getName(), subMenu.getId().toString());  
            vo.getChildren().add(subVo);
            if(menu.getType() == 3) {
                satList.forEach(satInfo->{
                    String paramKey =String.format(SystemGlobalConstant.SELECT_ID_FMT,satInfo.getId(),subVo.getValue());
                    Integer status = 0;
                    if(userAddRecSet.contains(paramKey)) {
                        status = 1;
                    }else if(userRemoveRecSet.contains(paramKey)) {
                        status = 2;
                    }
                    subVo.getChildren().add(new SelectVo(satInfo.getCnName(),paramKey,status));
                });
            }
            putSelectInfo(userAddRecSet,userRemoveRecSet,satList,subVo, subMenu);
        });
    }
    
    
    
    /**
     * 添加或修改目录
     * @param menu
     * @return
     */
    @PostMapping("/saveOrUpdateCatalogue")
    public CommonResponse<List<SMenu>> saveCatalogue(@Valid @RequestBody MenuCatalogueDTO menu) {
        SMenu addMenu = new SMenu();
        BeanUtil.copyProperties(menu, addMenu);
        menuService.saveOrUpdate(addMenu);
        return CommonResponse.success();
    }
    
    
    /**
     * 添加或修改菜单
     * @param menu
     * @return
     */
    @PostMapping("/saveOrUpdateMenu")
    public CommonResponse<List<SMenu>> saveCatalogue(@Valid @RequestBody MenuDTO menu) {
        SMenu addMenu = new SMenu();
        BeanUtil.copyProperties(menu, addMenu);
        menuService.saveOrUpdate(addMenu);
        return CommonResponse.success();
    }
    
    
    /**
     * 添加或修改资源
     * @param menu
     * @return
     */
    @PostMapping("/saveOrUpdateResource")
    public CommonResponse<List<SMenu>> saveCatalogue(@Valid @RequestBody MenuResourceDTO menu) {
        SMenuResource addMenu = new SMenuResource();
        BeanUtil.copyProperties(menu, addMenu);
        menuResourceService.saveOrUpdate(addMenu);
        return CommonResponse.success();
    }
    
    /**
     * 菜单移除
     * @param menu
     * @return
     */
    @PostMapping("/removeMenu")
    public CommonResponse<?> removeMenu(@Valid @RequestBody DeleteMenuDTO menu) {
        if(menu.getType() == 3) {
            menuResourceService.lambdaUpdate().eq(SMenuResource::getId, menu.getId()).remove();
            roleResourceService.lambdaUpdate().eq(RRoleResource::getResourceId, menu.getId()).remove();
        }else {
            foreachRemoveMenu(Arrays.asList(menu.getId()));
            menuService.lambdaUpdate().eq(SMenu::getId, menu.getId()).remove();
        }
        return CommonResponse.success();
    }
    
    private void foreachRemoveMenu(List<Long> menuIds) {
        List<SMenu> queryMenus = menuService.lambdaQuery().in(SMenu::getParentId, menuIds).list();
        if(CollectionUtil.isNotEmpty(queryMenus)) {
            List<Long>  queryIds =  queryMenus.stream().map(item->item.getId()).collect(Collectors.toList());
            menuService.lambdaUpdate().in(SMenu::getId, queryIds).remove();
            foreachRemoveMenu(menuIds);
        }else if(CollectionUtil.isNotEmpty(menuIds)){
            //没有菜单，移除菜单资源
            menuResourceService.lambdaUpdate().in(SMenuResource::getMenuId, menuIds).remove();
        }
    }
    
    
    /**
     * 获取目录列表
     * @param menu
     * @return
     */
    @GetMapping("/getCatalogueList")
    public CommonResponse<List<SelectVo>> getCatalogueList() {
        return CommonResponse.success(menuService.getCatalogueList());
    }
    
    
    @GetMapping("/getMenuList")
    public CommonResponse<List<SMenu>> getMenuList(Boolean status) {
        List<SMenu> menuList = menuService.lambdaQuery().eq(ObjectUtil.isNotEmpty(status), SMenu::getStatus, status).list();
        List<SMenuResource> menuResourceList = menuResourceService.list();
        Map<Long, List<SMenu>>  menuGroupMap =  menuList.stream().filter(item->ObjectUtil.isNotEmpty(item.getParentId())).collect(Collectors.groupingBy(SMenu::getParentId));
        Map<Long, List<SMenuResource>>  menuResourceGroupMap =  menuResourceList.stream().collect(Collectors.groupingBy(SMenuResource::getMenuId));
        menuList.forEach(mainItem->{
            //URL为空，类型为目录,否则为菜单
            mainItem.setType(StrUtil.isEmptyIfStr(mainItem.getUrl()) ?1:2);
            putMenuList(menuGroupMap,menuResourceGroupMap, mainItem,true);
        
        });
        List<SMenu> retList = menuList.stream().filter(item->ObjectUtil.isEmpty(item.getParentId())).collect(Collectors.toList());
        return CommonResponse.success(retList);
    }
    
    @GetMapping("/getSelectMenuList")
    public CommonResponse<List<SMenu>> getSelectMenuList() {
        List<SMenu> menuList = menuService.lambdaQuery().list();
        Map<Long, List<SMenu>>  menuGroupMap =  menuList.stream().filter(item->ObjectUtil.isNotEmpty(item.getParentId())).collect(Collectors.groupingBy(SMenu::getParentId));
        menuList.forEach(mainItem->{
            //URL为空，类型为目录,否则为菜单
            mainItem.setType(StrUtil.isEmptyIfStr(mainItem.getUrl()) ?1:2);
            putMenuList(menuGroupMap,null, mainItem,false);
        
        });
        List<SMenu> retList = menuList.stream().filter(item->ObjectUtil.isEmpty(item.getParentId())).collect(Collectors.toList());
        return CommonResponse.success(retList);
    }
    
    
    private void putMenuList(Map<Long, List<SMenu>> menuGroupMap,Map<Long, List<SMenuResource>>  menuResourceGroupMap,SMenu menu,boolean isMenu) {
        List<SMenu> checkList =  menuGroupMap.get(menu.getId());
        if(CollectionUtil.isNotEmpty(checkList)) {
            menu.setChildren(checkList);
            checkList.stream().forEach(subMenu->{
                //递归嵌套
                if(isMenu) {
                    List<SMenuResource> menuResourceList =    menuResourceGroupMap.get(subMenu.getId());
                    if(CollectionUtil.isNotEmpty(menuResourceList)) {
                        menuResourceList.forEach(menuResource->{
                            subMenu.getChildren().add(new SMenu(menuResource.getId(),menuResource.getMenuId(),menuResource.getName(),menuResource.getInterfaceUrl(),menuResource.getCode(),menuResource.getSort()));
                        });
                    } 
                }
                putMenuList(menuGroupMap,menuResourceGroupMap, subMenu,isMenu);
            });
        }
    }
    
}
