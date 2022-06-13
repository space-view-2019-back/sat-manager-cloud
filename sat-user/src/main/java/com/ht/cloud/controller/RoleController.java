package com.ht.cloud.controller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import javax.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.dto.role.QueryRoleDTO;
import com.ht.cloud.dto.role.RoleAssignDTO;
import com.ht.cloud.dto.role.RoleDTO;
import com.ht.cloud.entity.RRole;
import com.ht.cloud.entity.RRoleParam;
import com.ht.cloud.entity.RRoleResource;
import com.ht.cloud.entity.SRoleTemplate;
import com.ht.cloud.service.IRRoleParamService;
import com.ht.cloud.service.IRRoleResourceService;
import com.ht.cloud.service.IRRoleService;
import com.ht.cloud.service.ISRoleTemplateService;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;

@RestController
@RequestMapping("/role")
public class RoleController {
    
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
    public CommonResponse<Object> saveOrUpdate(@Valid @RequestBody RoleDTO reqRole) {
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
    public CommonResponse<?> assignParams(@Valid @RequestBody RoleAssignDTO assignDTO) {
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
    public CommonResponse<?> assignResource(@Valid @RequestBody RoleAssignDTO assignDTO) {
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
    
}
