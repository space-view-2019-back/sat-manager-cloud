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
import com.ht.cloud.service.IRRoleParamService;
import com.ht.cloud.service.IRRoleResourceService;
import com.ht.cloud.service.IRUserPermissionService;
import com.ht.cloud.service.ISMenuResourceService;
import com.ht.cloud.service.ISMenuService;
import com.ht.cloud.service.ISUserService;
import com.ht.cloud.vo.SelectVo;
import com.ht.cloud.vo.VxeTableVO;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;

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
     * @param userId
     * @return
     */
    @PostMapping(value = "/getAssignInfo")
    public CommonResponse<?> getAssignInfo(@RequestParam(name ="userId",required = false) Long userId,
                        @RequestParam(name ="roleIds",required = false) List<Long> roleIds) {
        if(CollectionUtil.isEmpty(roleIds)
            && ObjectUtil.isEmpty(userId)) {
            return CommonResponse.error("缺失必传参数");
        }
        
        Map<String,Object> retMap = new HashMap<>();
        boolean queryUser = false,queryRole=false;
        
        Set<String> userRoleRecSet = new HashSet<>();
        Set<String> userSatSet = new HashSet<>();
        Map<Long,Integer> userCheckRecMap = new HashMap<>();
        List<BSatellite> satList = new ArrayList<>();
        
        if(ObjectUtil.isNotEmpty(userId) && ObjectUtil.isNotEmpty(userService.getById(userId)) ) {
            queryUser = true;
            //用户拥有的资源权限
            userRoleRecSet = menuResourceService.getAssignInfoByUserId(userId);
            //用户拥有的卫星权限
            userSatSet =roleParamService.getAssignInfoByUserId(userId, true, null);
            //用户自定义资源
            putUserResourceInfo(userCheckRecMap,userRoleRecSet, userId, 0);
            //用户自定义卫星
            putUserResourceInfo(userCheckRecMap,userSatSet, userId, 2);
            List<Long> satIdList = userSatSet.stream().map(item->Long.valueOf(item)).collect(Collectors.toList());
            satList.addAll(satelliteService.lambdaQuery().in(BSatellite::getId, satIdList).list());
        }
        
        if(CollectionUtil.isNotEmpty(roleIds)) {
            queryRole = true;
            satList.addAll(satelliteService.getAssignSatByRoleId(roleIds));
        }
        List<VxeTableVO>  mainSelectVo = new ArrayList<>();
        getMenuList(true).getInfo().forEach(mainMenu->{
            VxeTableVO mainVo = new VxeTableVO(mainMenu.getName(),mainMenu.getId().toString());
            mainSelectVo.add(mainVo);
            putSelectInfo(userCheckRecMap,satList, mainVo, mainMenu,mainSelectVo);
        });
        
        retMap.put("allResource", mainSelectVo);
        retMap.put("assignResource", new ArrayList<>());
        if(queryRole) {
            retMap.put("assignResource", menuResourceService.getAssignResourceByRole(roleIds));
        }
        if(queryUser) {
            retMap.put("assignResource", new ArrayList<>(userRoleRecSet));
        }
        return CommonResponse.success(retMap);
    }
    
    
    private void putUserResourceInfo(Map<Long,Integer> userCheckRecMap,Set<String> srcSet,Long userId,int type) {
        List<RUserPermission> userPerList = userPermissionService.getAssignInfoByUserId(userId,type,null);
        //拿自定义的角色参数
        userPerList.stream().collect(Collectors.groupingBy(RUserPermission::getModifyType))
        .forEach((modifyType,perList)->{
            if(modifyType == 1) {
                perList.forEach(perInfo->{
                    putUserResourceId(userCheckRecMap, srcSet, perInfo, type);
                });
            }else if(modifyType == 2) {
                perList.forEach(perInfo->{
                    putUserResourceId(userCheckRecMap, srcSet, perInfo, type);
                });
            }
        });
    }
    
    private void putUserResourceId(Map<Long,Integer> userCheckRecMap,Set<String> srcSet,RUserPermission perInfo,int type) {
        String key = null;
        if(type == 3) {
            key = String.format(SystemGlobalConstant.SELECT_ID_FMT,perInfo.getSatelliteId(),perInfo.getTypeDesc());
        }else {
            key = perInfo.getSatelliteId().toString();
        }
        if(perInfo.getModifyType() == 1) {
            srcSet.add(key);
        }else {
            srcSet.remove(key);
        }
        userCheckRecMap.put(perInfo.getId(), perInfo.getModifyType());
    }
    
    private void putSelectInfo(Map<Long,Integer> userCheckRecMap,List<BSatellite> satList ,VxeTableVO vo ,SMenu menu, List<VxeTableVO>  retList) {
        menu.getChildren().forEach(subMenu->{
            VxeTableVO subVo = new VxeTableVO(subMenu.getId().toString(),vo.getId(),subMenu.getName());  
            retList.add(subVo);
            if(menu.getType() == 2) {
                satList.forEach(satInfo->{
                    String paramKey =String.format(SystemGlobalConstant.SELECT_ID_FMT,satInfo.getId(),subVo.getId());
                    Integer status = 0;
                    retList.add(new VxeTableVO(paramKey,subVo.getId(),satInfo.getCnName(),status));
                });
            }
            putSelectInfo(userCheckRecMap,satList,subVo, subMenu,retList);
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
            userPermissionService.lambdaUpdate().eq(RUserPermission::getType,1).eq(RUserPermission::getTypeDesc, menu.getId()).remove();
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
            removeMenuResource(menuIds);
            foreachRemoveMenu(menuIds);
        }else if(CollectionUtil.isNotEmpty(menuIds)){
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
        List<SMenu> retList = menuList.stream().filter(item->ObjectUtil.isEmpty(item.getParentId())).collect(Collectors.toList());
        retList.forEach(mainItem->{
            //URL为空，类型为目录,否则为菜单
            mainItem.setType(StrUtil.isEmptyIfStr(mainItem.getUrl()) ?1:2);
            putMenuList(menuGroupMap,menuResourceGroupMap, mainItem,true);
        });
       return CommonResponse.success(retList);
    }
    
    @GetMapping("/getSelectMenuList")
    public CommonResponse<List<SMenu>> getSelectMenuList() {
        List<SMenu> menuList = menuService.lambdaQuery().list();
        Map<Long, List<SMenu>>  menuGroupMap =  menuList.stream().filter(item->ObjectUtil.isNotEmpty(item.getParentId())).collect(Collectors.groupingBy(SMenu::getParentId));
        List<SMenu> retList = menuList.stream().filter(item->ObjectUtil.isEmpty(item.getParentId())).collect(Collectors.toList());
        retList.forEach(mainItem->{
            //URL为空，类型为目录,否则为菜单
            mainItem.setType(StrUtil.isEmptyIfStr(mainItem.getUrl()) ?1:2);
            putMenuList(menuGroupMap,null, mainItem,false);
        });
        return CommonResponse.success(retList);
    }
    
    
    private void putMenuList(Map<Long, List<SMenu>> menuGroupMap,Map<Long, List<SMenuResource>>  menuResourceGroupMap,SMenu menu,boolean isMenu) {
        List<SMenu> checkList =  menuGroupMap.get(menu.getId());
        if(CollectionUtil.isNotEmpty(checkList)) {
            menu.setChildren(checkList);
            checkList.stream().forEach(subMenu->{
                subMenu.setParentIds(new ArrayList<>(menu.getParentIds()));
                subMenu.getParentIds().add(menu.getId());
                subMenu.setType(StrUtil.isEmptyIfStr(subMenu.getUrl()) ?1:2);
                //递归嵌套
                if(isMenu) {
                    List<SMenuResource> menuResourceList =    menuResourceGroupMap.get(subMenu.getId());
                    if(CollectionUtil.isNotEmpty(menuResourceList)) {
                        menuResourceList.forEach(menuResource->{
                            SMenu recMen =   new SMenu(menuResource.getId(),menuResource.getMenuId(),menuResource.getName(),menuResource.getInterfaceUrl(),menuResource.getCode(),menuResource.getSort());
                            recMen.setParentIds(new ArrayList<>(subMenu.getParentIds()));
                            recMen.getParentIds().add(subMenu.getId());
                            subMenu.getChildren().add(recMen);
                        });
                    } 
                }
                putMenuList(menuGroupMap,menuResourceGroupMap, subMenu,isMenu);
            });
        }
    }
    
}
