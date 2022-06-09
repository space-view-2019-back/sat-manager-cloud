package com.ht.cloud.controller;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.RRolePermissionBO;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.dto.UserRoleDTO;
import com.ht.cloud.dto.role.QueryRoleDTO;
import com.ht.cloud.dto.role.RoleAssignDTO;
import com.ht.cloud.dto.role.RoleDTO;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.RRole;
import com.ht.cloud.entity.RRoleParam;
import com.ht.cloud.entity.RRolePermission;
import com.ht.cloud.entity.RRoleResource;
import com.ht.cloud.entity.RUserRole;
import com.ht.cloud.entity.SPermission;
import com.ht.cloud.entity.SRole;
import com.ht.cloud.entity.SRoleTemplate;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.UserStatusEnum;
//import com.ht.cloud.lifecycle.RunAtStart;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IRRoleParamService;
import com.ht.cloud.service.IRRolePermissionService;
import com.ht.cloud.service.IRRoleResourceService;
import com.ht.cloud.service.IRRoleService;
import com.ht.cloud.service.IRUserRoleService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISRoleService;
import com.ht.cloud.service.ISRoleTemplateService;
import com.ht.cloud.service.ISUserService;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.vo.SelectVo;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/role")
public class RoleController {
    
    @Autowired
    private ISRoleService roleService;
    @Autowired
    private IRUserRoleService userRoleService;
    @Autowired
    private ISUserService userService;
    @Autowired
    private IRRolePermissionService rolePermissionService;
    @Autowired
    private IBParamService paramService;
    @Autowired
    private IRedisService redisService;
    
    @Autowired
    private IBSatelliteService satelliteService;
    
    @Autowired
    private IRRoleService rRoleService;
    
    @Autowired
    private ISRoleTemplateService roleTemplateService;
    
    @Autowired
    private IRRoleResourceService roleResourceService;
    
    @Autowired
    private IRRoleParamService roleParamService;
    
    /**
     * 获取角色列表
     */
    @PostMapping(value = "/getRoleListByPage")
    public CommonResponse<Page<SRoleTemplate>> getUserListByPage(@RequestBody QueryRoleDTO query) {
        return CommonResponse.success(roleTemplateService.listPage(query));
    }
    
    /**
     * 添加或者修改角色
     * @param role
     * @return
     */
    @RequestMapping(value = "/saveOrUpdate", method = {RequestMethod.POST})
    public CommonResponse<Object> saveOrUpdate(@RequestBody RoleDTO reqRole) {
        SRoleTemplate updateRole = new SRoleTemplate();
        BeanUtil.copyProperties(reqRole,updateRole);
        roleTemplateService.saveOrUpdate(updateRole);
        return CommonResponse.success();
    }
    
    
    /**
     * 角色参数分配
     * @param userId
     * @return
     */
    @PostMapping(value = "/assignParams")
    public CommonResponse<?> assignParams(@RequestBody RoleAssignDTO assignDTO) {
        if(ObjectUtil.isEmpty(roleTemplateService.getById(assignDTO.getRoleId()))) {
            return CommonResponse.error("角色ID错误");
        }
        List<RRole> dbRoles  = rRoleService.lambdaQuery().eq(RRole::getTemplateId, assignDTO.getRoleId()).list();
        Map<Long,Long> dbSatMap  = dbRoles.stream().collect(Collectors.toMap(RRole::getSatelliteId,RRole::getId));
        if (CollectionUtil.isNotEmpty(assignDTO.getAddList())) {
            List<RRole> addRoles = new ArrayList<>();
            
            Map<Long,Long> addSatMap = new HashMap<>();
            Map<Long,Long> paramSatIdMap = new HashMap<>();
            
            assignDTO.getAddList().stream()
                .filter(item -> SystemGlobalConstant.SELECT_ID_START.equals(item.substring(0, 1))).forEach(item -> {
                    String[] idInfo = item.split("_");
                    addSatMap.put(Long.parseLong(idInfo[1]), 1L);
                    paramSatIdMap.put(Long.parseLong(idInfo[2]), Long.parseLong(idInfo[1]));

                });
            addSatMap.forEach((satId, info) -> {
                if (dbSatMap.containsKey(satId)) {
                    addRoles.add(new RRole(assignDTO.getRoleId(), satId));
                }
            });
            if (CollectionUtil.isNotEmpty(addRoles)) {
                rRoleService.saveBatch(addRoles);
                addRoles.forEach(role -> {
                    dbSatMap.put(role.getSatelliteId(), role.getId());
                });
            }
            List<RRoleParam> addEtyList = new ArrayList<>();
            paramSatIdMap.forEach((recId, satId) -> {
                addEtyList.add(new RRoleParam(dbSatMap.get(satId),satId, recId));
            });
            roleParamService.saveBatch(addEtyList);
        }
        
        if (CollectionUtil.isNotEmpty(assignDTO.getRemoveList())) {
            Map<Long,Set<Long>> removeSatParamMap = new HashMap<>(); 
            assignDTO.getRemoveList().stream()
                .filter(item -> SystemGlobalConstant.SELECT_ID_START.equals(item.substring(0, 1))).forEach(item -> {
                    String[] idInfo = item.split("_");
                    Long satId = Long.parseLong(idInfo[1]);
                    Set<Long> removeSatSet =  removeSatParamMap.get(satId);
                    if(CollectionUtil.isEmpty(removeSatSet)) {
                        removeSatSet = new HashSet<>();
                        removeSatParamMap.put(satId, removeSatSet);
                    }
                    removeSatSet.add(Long.parseLong(idInfo[2]));
                });
            if (CollectionUtil.isNotEmpty(removeSatParamMap)) {
                removeSatParamMap.forEach((satId,recIds)->{
                    roleParamService.lambdaUpdate().eq(RRoleParam::getRoleId, dbSatMap.get(satId))
                    .eq(RRoleParam::getParamId, recIds).remove();
                });
            }
        }
        if (CollectionUtil.isNotEmpty(assignDTO.getSatList())) {
            roleParamService.deleteRoleParam(assignDTO.getRoleId());
            List<RRoleParam> addEtyList = new ArrayList<>();
            assignDTO.getSatList().forEach(satId->{
                addEtyList.add(new RRoleParam(dbSatMap.get(satId),satId));
            });
            roleParamService.saveBatch(addEtyList);
        }
        return CommonResponse.success();
    }
    
    
    /**
     * 角色资源分配
     * @param userId
     * @return
     */
    @PostMapping(value = "/assignResource")
    public CommonResponse<?> assignResource(@RequestBody RoleAssignDTO assignDTO) {
        if(ObjectUtil.isEmpty(roleTemplateService.getById(assignDTO.getRoleId()))) {
            return CommonResponse.error("角色ID错误");
        }
        List<RRole> dbRoles  = rRoleService.lambdaQuery().eq(RRole::getTemplateId, assignDTO.getRoleId()).list();
        Map<Long,Long> dbSatMap  = dbRoles.stream().collect(Collectors.toMap(RRole::getSatelliteId,RRole::getId));
        if (CollectionUtil.isNotEmpty(assignDTO.getAddList())) {
            List<RRole> addRoles = new ArrayList<>();
             
            Map<Long,Long> addSatMap = new HashMap<>();
            Map<Long,Long> recSatIdMap = new HashMap<>();
            
            assignDTO.getAddList().stream()
                .filter(item -> SystemGlobalConstant.SELECT_ID_START.equals(item.substring(0, 1))).forEach(item -> {
                    String[] idInfo = item.split("_");
                    addSatMap.put(Long.parseLong(idInfo[1]), 1L);
                    recSatIdMap.put(Long.parseLong(idInfo[2]), Long.parseLong(idInfo[1]));

                });
            addSatMap.forEach((satId, info) -> {
                if (dbSatMap.containsKey(satId)) {
                    addRoles.add(new RRole(assignDTO.getRoleId(), satId));
                }
            });
            if (CollectionUtil.isNotEmpty(addRoles)) {
                rRoleService.saveBatch(addRoles);
                addRoles.forEach(role -> {
                    dbSatMap.put(role.getSatelliteId(), role.getId());
                });
            }
            List<RRoleResource> addRoleResList = new ArrayList<>();
            recSatIdMap.forEach((recId, satId) -> {
                addRoleResList.add(new RRoleResource(dbSatMap.get(satId), recId));
            });
            roleResourceService.saveBatch(addRoleResList);
        }
        
        if (CollectionUtil.isNotEmpty(assignDTO.getRemoveList())) {
            Map<Long,Set<Long>> removeSatRecMap = new HashMap<>(); 
            assignDTO.getRemoveList().stream()
                .filter(item -> SystemGlobalConstant.SELECT_ID_START.equals(item.substring(0, 1))).forEach(item -> {
                    String[] idInfo = item.split("_");
                    Long satId = Long.parseLong(idInfo[1]);
                    Set<Long> removeSatSet =  removeSatRecMap.get(satId);
                    if(CollectionUtil.isEmpty(removeSatSet)) {
                        removeSatSet = new HashSet<>();
                        removeSatRecMap.put(satId, removeSatSet);
                    }
                    removeSatSet.add(Long.parseLong(idInfo[2]));
                });
            if (CollectionUtil.isNotEmpty(removeSatRecMap)) {
                removeSatRecMap.forEach((satId,recIds)->{
                    roleResourceService.lambdaUpdate().eq(RRoleResource::getRoleId, dbSatMap.get(satId))
                    .eq(RRoleResource::getResourceId, recIds).remove();
                });
            }
        }
        return CommonResponse.success();
    }
    
    
    /**
     * 
     *
     * @return
     */
    @RequestMapping(value = "/addRole", method = {RequestMethod.POST})
    public CommonResponse<Object> addRole() {
        return CommonResponse.success();
    }

    /**
     * 删除角色(角色本身及角色拥有的菜单权限)
     *
     * @param roleId
     * @return
     */
    @RequestMapping(value = "/removeRole", method = {RequestMethod.POST})
    public CommonResponse<Object> removeRole(Long roleId) {
        if (roleId == null) {
            return CommonResponse.validateError("传入的角色id不能为空!");
        }
        SRole role = roleService.getById(roleId);
        if (role == null) {
            return CommonResponse.validateError("传入id对应角色不存在!");
        }
        /* 删除角色所有的权限 */
        rolePermissionService.lambdaUpdate().eq(RRolePermission::getRoleId, roleId).remove();
        /* 删除r_user_role表中用户角色关系 */
        userRoleService.lambdaUpdate().eq(RUserRole::getRoleId, roleId).remove();
        /* 删除角色 */
        roleService.removeById(roleId);
        return CommonResponse.success();
    }


    /**
     * 通过角色名称获取用户列表
     *
     * @param roleName 角色名称
     */
    @RequestMapping(value = "/getByRoleName", method = {RequestMethod.POST})
    public CommonResponse<List<SUser>> getByRoleName(@RequestParam("roleName") String roleName) {
        if (StrUtil.isBlank(roleName)) {
            return CommonResponse.validateError("roleName不能为空！");
        }
        SRole role = roleService.lambdaQuery().eq(SRole::getRoleName, roleName).one();
        Long roleId = role.getId();
        List<SUser> users = new ArrayList<>();
        List<RUserRole> userRoleList = userRoleService.lambdaQuery().eq(RUserRole::getRoleId, roleId).list();
        if (CollectionUtil.isEmpty(userRoleList)) {
            return CommonResponse.success(users);
        }
        Set<Long> userIdSet = userRoleList.stream().map(RUserRole::getUserId).collect(Collectors.toSet());
        List<SUser> userList = userService.lambdaQuery().in(SUser::getId, userIdSet).list();
        return CommonResponse.success(userList);
    }
    
    /**
     * 获取用户角色分配信息
     * @param userId
     * @return
     */
    @GetMapping(value = "/getRoleAssignInfo")
    public CommonResponse<?> getRoleAssignInfo(Long userId) {
        Map<String,Object> retMap = new HashMap<>();
        boolean isAddUser = true;
        if(ObjectUtil.isNotEmpty(userId) && ObjectUtil.isNotEmpty(userService.getById(userId)) ) {
            isAddUser = false;
        }
        Map<Long,String> satMap =   satelliteService.list().stream().collect(Collectors.toMap(BSatellite::getId, BSatellite::getCnName));
        List<RRole> allRoleList =  rRoleService.getRoleList();
        Map<Long,List<RRole>> roleGroupMap =  allRoleList.stream().collect(Collectors.groupingBy(RRole::getTemplateId));
        Map<Long,String>  roleMap  = allRoleList.stream().collect(Collectors.toMap(RRole::getTemplateId, RRole::getRoleName,(v1,v2)->v1));
        List<Long> headerIdList = roleGroupMap.keySet().stream().collect(Collectors.toList());
        headerIdList.sort(Comparator.comparing(a -> a));
        List<SelectVo> allSelect = new ArrayList<>();
        headerIdList.forEach(roleId->{
            SelectVo mainSeVo = new SelectVo(roleMap.get(roleId),roleId.toString());
            roleGroupMap.get(roleId).forEach(item->{
                mainSeVo.getChildren().add(new SelectVo(satMap.get(item.getSatelliteId()),"ROLE"+item.getId()));
            });
            allSelect.add(mainSeVo);
        });
        retMap.put("allRoles", allSelect);
        retMap.put("assignRoles", new ArrayList<>());
        if(!isAddUser) {
           List<RUserRole> assignRoleList =  userRoleService.lambdaQuery().eq(RUserRole::getUserId, userId).eq(RUserRole::getStatus, UserStatusEnum.ENABLED).list();
           if(CollectionUtil.isNotEmpty(assignRoleList)) {
               retMap.put("assignRoles", assignRoleList.stream().map(item->item.getRoleId()).collect(Collectors.toList()));
           }
        }
        return CommonResponse.success(retMap);
    }
    
    /**
     * 为角色分配信息
     * @param userId
     * @return
     */
    @PostMapping(value = "/assignRoles")
    public CommonResponse<?> getRoleAssignInfo(@RequestBody UserRoleDTO userRole) {
        if(ObjectUtil.isEmpty(userService.getById(userRole.getUserId())) ) {
            return CommonResponse.error("用户不存在");
        }
        List<RRole> allRoleList =  rRoleService.getRoleList();
        Map<Long,RRole>  roleMap  = allRoleList.stream().collect(Collectors.toMap(RRole::getId,e->e));
        List<RUserRole> userRoleList = new ArrayList<>();
        List<Long>  reqUserRoleList =  userRole.getRoleList().stream().filter(idInfo-> idInfo.indexOf("ROLE")  != -1).map(item->Long.valueOf(item.substring(4))).collect(Collectors.toList());
        for(Long checkRoleId: reqUserRoleList){
            if(ObjectUtil.isEmpty(roleMap.get(checkRoleId))) {
                return CommonResponse.error("角色ID用户不存在"+checkRoleId);
            }
            userRoleList.add( RUserRole.builder()
                .userId(userRole.getUserId())
                .status(UserStatusEnum.ENABLED)
                .roleId(checkRoleId).build()
            ); 
        }
        userRoleService.lambdaUpdate().eq(RUserRole::getUserId, userRole.getUserId()).remove();
        userRoleService.saveBatch(userRoleList);
        //#########这里后面要清理缓存，暂时不写
        return CommonResponse.success();
    }


    /**
     * 查询角色权限
     *
     * @return
     */
    @RequestMapping("queryRolePermission")
    public CommonResponse<Map<String, List<RRolePermissionBO>>> queryRolePermission() {
        List<RRolePermissionBO> list = rolePermissionService.queryRolePermisison();
        Map<String, List<RRolePermissionBO>> map = list.stream().collect(Collectors.groupingBy(RRolePermissionBO::getRoleName));
        return CommonResponse.success(map);
    }
    
}
