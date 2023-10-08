package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.dto.role.QueryRoleDTO;
import com.ht.cloud.model.dto.role.RoleAssignDTO;
import com.ht.cloud.model.dto.role.RoleDTO;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.vo.SelectVO;
import com.ht.cloud.model.vo.VxeTableVO;
import com.ht.cloud.service.*;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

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

    @Autowired
    private IRUserRoleService userRoleService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IRRoleService roleService;

    @Autowired
    private ISUserService userService;

    @Autowired
    private UserController userController;

    /**
     * 获取角色列表
     */
    @PostMapping(value = "/getRoleListByPage")
    @SaCheckPermission("roleManagement:display")
    public CommonResponse<Page<SRoleTemplate>> getUserListByPage(@RequestBody QueryRoleDTO query) {
        return CommonResponse.success(roleTemplateService.listPage(query));
    }

    /**
     * 角色卫星列表
     *
     * @return
     */
    @PostMapping(value = "/roleSatelliteList")
    @SaCheckPermission("roleManagement:display")
    public CommonResponse<?> roleSatelliteList() {
        List<RRole> allRoleList = rRoleService.getRoleList();
        Set<Long> satIds = allRoleList.stream().map(item->item.getSatelliteId()).collect(Collectors.toSet());
        Map<Long, String> satMap = satelliteService.lambdaQuery().in(BSatellite::getId,satIds).list().stream().collect(Collectors.toMap(BSatellite::getId, BSatellite::getCnName));
        Map<Long, List<RRole>> roleGroupMap = allRoleList.stream().collect(Collectors.groupingBy(RRole::getTemplateId));
        Map<Long, String> roleMap = allRoleList.stream().collect(Collectors.toMap(RRole::getTemplateId, RRole::getRoleName, (v1, v2) -> v1));
        List<SelectVO> retList = new ArrayList<>();
        roleMap.keySet().stream().sorted().forEach(roleId->{
            SelectVO mainVo = new SelectVO(roleMap.get(roleId),roleId.toString());
            roleGroupMap.get(roleId).stream().sorted(Comparator.comparing(RRole::getSatelliteId)).forEach(roleDtl->{
                mainVo.getChildren().add(new SelectVO(satMap.get(roleDtl.getSatelliteId()),roleDtl.getId().toString()));
            });
            retList.add(mainVo);
        });
        return CommonResponse.success(retList);
    }

    /**
     * 添加或者修改角色
     *
     * @return
     */
    @RequestMapping(value = "/saveOrUpdate", method = {RequestMethod.POST})
    @SaCheckPermission("roleManagement:display")
    public CommonResponse<Object> saveOrUpdate(@Valid @RequestBody RoleDTO reqRole) {
        SRoleTemplate updateRole = new SRoleTemplate();
        BeanUtil.copyProperties(reqRole, updateRole);
        roleTemplateService.saveOrUpdate(updateRole);
        return CommonResponse.success(updateRole.getId());
    }

    /**
     * 删除角色
     *
     * @return
     */
    @RequestMapping(value = "/remove", method = {RequestMethod.POST})
    @SaCheckPermission("roleManagement:display")
    public CommonResponse<Object> remove(@RequestParam(name = "roleId", required = true) Long roleId) {
        SRoleTemplate roleTemplate = roleTemplateService.getById(roleId);
        if (ObjectUtil.isEmpty(roleTemplate)) {
            return CommonResponse.error("角色不存在");
        }
        Set<Long> userIdSet = roleService.getUserIdByTemplateId(roleId);
        roleTemplateService.lambdaUpdate().eq(SRoleTemplate::getId, roleTemplate.getId()).remove();
        Set<Long> roleIdSet = roleService.lambdaQuery().eq(RRole::getTemplateId, roleTemplate.getId()).list().stream().map(item -> item.getId()).collect(Collectors.toSet());
        if (CollectionUtil.isNotEmpty(roleIdSet)) {
            roleParamService.lambdaUpdate().in(RRoleParam::getRoleId, roleIdSet).remove();
            roleResourceService.lambdaUpdate().in(RRoleResource::getRoleId, roleIdSet).remove();
            userRoleService.lambdaUpdate().in(RUserRole::getRoleId, roleIdSet).remove();
            roleService.lambdaUpdate().eq(RRole::getTemplateId, roleTemplate.getId()).remove();
        }
        if (CollectionUtil.isNotEmpty(userIdSet)) {
            userIdSet.forEach(userId -> {
                CachedThreadPoolSingleton.getInstance().execute(() -> {
                    userController.refreshPermission(userId);
                });
            });
        }
        return CommonResponse.success();
    }


    /**
     * 角色参数分配
     *
     * @return
     */
    @PostMapping(value = "/assignParams")
    @Transactional
    @SaCheckPermission("roleManagement:display")
    public CommonResponse<?> assignParams(@Valid @RequestBody RoleAssignDTO assignDTO) {
        if (ObjectUtil.isEmpty(roleTemplateService.getById(assignDTO.getRoleId()))) {
            return CommonResponse.error("角色ID错误");
        }
        List<RRole> dbRoles = rRoleService.lambdaQuery().eq(RRole::getTemplateId, assignDTO.getRoleId()).list();
        Map<Long, Long> dbSatMap = dbRoles.stream().collect(Collectors.toMap(RRole::getSatelliteId, RRole::getId));
        if (CollectionUtil.isNotEmpty(assignDTO.getAddList())) {
            List<RRole> addRoles = new ArrayList<>();

            Map<Long, Long> addSatMap = new HashMap<>();
            Map<Long, Long> paramSatIdMap = new HashMap<>();
            Map<Long, Boolean> paramTypeMap = new HashMap<>();

            assignDTO.getAddList().stream()
                    .filter(item -> SystemGlobalConstant.SELECT_ID_START.equals(item.substring(0, 1))).forEach(item -> {
                        String[] idInfo = item.split("_");
                        Long paramId = Long.parseLong(idInfo[2]), satId = Long.parseLong(idInfo[1]);
                        addSatMap.put(satId, 1L);
                        paramSatIdMap.put(paramId, satId);
                        paramTypeMap.put(paramId, Boolean.parseBoolean(idInfo[3]));
                    });
            addSatMap.forEach((satId, info) -> {
                if (!dbSatMap.containsKey(satId)) {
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
                RRoleParam addEty = new RRoleParam(dbSatMap.get(satId), satId, recId);
                addEty.setCustomized(paramTypeMap.get(recId));
                addEtyList.add(addEty);
            });
            roleParamService.saveBatch(addEtyList);
        }

        if (CollectionUtil.isNotEmpty(assignDTO.getRemoveList())) {
            Map<Long, Set<Long>> removeSatParamMap = new HashMap<>();
            assignDTO.getRemoveList().stream()
                    .filter(item -> SystemGlobalConstant.SELECT_ID_START.equals(item.substring(0, 1))).forEach(item -> {
                        String[] idInfo = item.split("_");
                        Long satId = Long.parseLong(idInfo[1]);
                        Set<Long> removeSatSet = removeSatParamMap.get(satId);
                        if (CollectionUtil.isEmpty(removeSatSet)) {
                            removeSatSet = new HashSet<>();
                            removeSatParamMap.put(satId, removeSatSet);
                        }
                        removeSatSet.add(Long.parseLong(idInfo[2]));
                    });
            if (CollectionUtil.isNotEmpty(removeSatParamMap)) {
                removeSatParamMap.forEach((satId, recIds) -> {
                    roleParamService.lambdaUpdate().eq(RRoleParam::getRoleId, dbSatMap.get(satId))
                            .in(RRoleParam::getParamId, recIds).remove();
                });
            }
        }
        if (CollectionUtil.isNotEmpty(assignDTO.getSatList())) {
            List<RRole> dbRoleList = rRoleService.lambdaQuery().eq(RRole::getTemplateId, assignDTO.getRoleId()).list();
            if (CollectionUtil.isNotEmpty(dbRoleList)) {
                List<Long> removeRoleIds = new ArrayList<>();
                dbRoleList.forEach(roleInfo -> {
                    //过来的ID，不在数据库里面，默认直接删除
                    if (!assignDTO.getSatList().contains(roleInfo.getSatelliteId())) {
                        removeRoleIds.add(roleInfo.getId());
                    }
                });
                if (CollectionUtil.isNotEmpty(removeRoleIds)) {
                    rRoleService.lambdaUpdate().in(RRole::getId, removeRoleIds).remove();
                    roleParamService.lambdaUpdate().in(RRoleParam::getRoleId, removeRoleIds).isNotNull(RRoleParam::getParamId).remove();
                    roleResourceService.lambdaUpdate().in(RRoleResource::getRoleId, removeRoleIds).remove();
                }
            }
            roleParamService.deleteRoleSatParam(assignDTO.getRoleId());
            List<RRoleParam> addEtyList = new ArrayList<>();
            assignDTO.getSatList().forEach(satId -> {
                Long rRoleId = dbSatMap.get(satId);
                if (ObjectUtil.isEmpty(rRoleId)) {
                    RRole addRole = new RRole(assignDTO.getRoleId(), satId);
                    rRoleService.save(addRole);
                    rRoleId = addRole.getId();
                }
                addEtyList.add(new RRoleParam(rRoleId, satId));
            });
            roleParamService.saveBatch(addEtyList);
        }
        userController.refreshPermissionByRole(assignDTO.getRoleId());
        return CommonResponse.success();
    }


    /**
     * 角色资源分配
     *
     * @param assignDTO
     * @return
     */
    @PostMapping(value = "/assignResource")
    @SaCheckPermission("roleManagement:display")
    public CommonResponse<?> assignResource(@Valid @RequestBody RoleAssignDTO assignDTO) {
        if (ObjectUtil.isEmpty(roleTemplateService.getById(assignDTO.getRoleId()))) {
            return CommonResponse.error("角色ID错误");
        }
        List<RRole> dbRoles = rRoleService.lambdaQuery().eq(RRole::getTemplateId, assignDTO.getRoleId()).list();
        Map<Long, Long> dbSatMap = dbRoles.stream().collect(Collectors.toMap(RRole::getSatelliteId, RRole::getId));
        if (CollectionUtil.isNotEmpty(assignDTO.getAddList())) {
            List<RRoleResource> addRoleResList = new ArrayList<>();
            assignDTO.getAddList().stream()
                    .filter(item -> SystemGlobalConstant.SELECT_ID_START.equals(item.substring(0, 1))).forEach(item -> {
                        String[] idInfo = item.split("_");
                        addRoleResList.add(new RRoleResource(dbSatMap.get(Long.parseLong(idInfo[1])), Long.parseLong(idInfo[2])));
                    });
            roleResourceService.saveBatch(addRoleResList);
        }

        if (CollectionUtil.isNotEmpty(assignDTO.getRemoveList())) {
            Map<Long, Set<Long>> removeSatRecMap = new HashMap<>();
            assignDTO.getRemoveList().stream()
                    .filter(item -> SystemGlobalConstant.SELECT_ID_START.equals(item.substring(0, 1))).forEach(item -> {
                        String[] idInfo = item.split("_");
                        Long satId = Long.parseLong(idInfo[1]);
                        Set<Long> removeSatSet = removeSatRecMap.get(satId);
                        if (CollectionUtil.isEmpty(removeSatSet)) {
                            removeSatSet = new HashSet<>();
                            removeSatRecMap.put(satId, removeSatSet);
                        }
                        removeSatSet.add(Long.parseLong(idInfo[2]));
                    });
            if (CollectionUtil.isNotEmpty(removeSatRecMap)) {
                removeSatRecMap.forEach((satId, recIds) -> {
                    roleResourceService.lambdaUpdate().eq(RRoleResource::getRoleId, dbSatMap.get(satId))
                            .in(RRoleResource::getResourceId, recIds).remove();
                });
            }
        }
        userController.refreshPermissionByRole(assignDTO.getRoleId());
        return CommonResponse.success();
    }


    /**
     * 获取用户角色分配信息
     *
     * @param userId
     * @return
     */
    @GetMapping(value = "/getRoleAssignInfo")
    @SaCheckPermission("roleManagement:display")
    public CommonResponse<?> getRoleAssignInfo(Long userId) {
        Map<String, Object> retMap = new HashMap<>();
        boolean isAddUser = true;
        if (ObjectUtil.isNotEmpty(userId) && ObjectUtil.isNotEmpty(userService.getById(userId))) {
            isAddUser = false;
        }
        Map<Long, String> satMap = satelliteService.list().stream().collect(Collectors.toMap(BSatellite::getId, BSatellite::getCnName));
        List<RRole> allRoleList = rRoleService.getRoleList();
        Map<Long, List<RRole>> roleGroupMap = allRoleList.stream().collect(Collectors.groupingBy(RRole::getTemplateId));
        Map<Long, String> roleMap = allRoleList.stream().collect(Collectors.toMap(RRole::getTemplateId, RRole::getRoleName, (v1, v2) -> v1));
        List<Long> headerIdList = roleGroupMap.keySet().stream().collect(Collectors.toList());
        headerIdList.sort(Comparator.comparing(a -> a));
        List<VxeTableVO> allSelect = new ArrayList<>();
        headerIdList.forEach(roleId -> {
            VxeTableVO mainSeVo = new VxeTableVO(roleMap.get(roleId), roleId.toString());
            allSelect.add(mainSeVo);
            roleGroupMap.get(roleId).stream().sorted(Comparator.comparing(RRole::getSatelliteId)).forEach(item -> {
                String perKey = String.format(SystemGlobalConstant.SELECT_RESOURCE_ID_FMT, item.getSatelliteId(), item.getId());
                VxeTableVO sub = new VxeTableVO(perKey, mainSeVo.getId(), satMap.get(item.getSatelliteId()));
                allSelect.add(sub);
            });
        });
        retMap.put("allRoles", allSelect);
        retMap.put("assignRoles", new ArrayList<>());
        if (!isAddUser) {
            List<RRole> assignRoleList = roleService.getRoleAssignInfo(userId);
            if (CollectionUtil.isNotEmpty(assignRoleList)) {
                retMap.put("assignRoles", assignRoleList.stream().map(item -> String.format(SystemGlobalConstant.SELECT_RESOURCE_ID_FMT, item.getSatelliteId(), item.getId())).collect(Collectors.toList()));
            }
        }
        return CommonResponse.success(retMap);
    }

    @GetMapping(value = "/getAllRole")
    @SaCheckPermission("roleManagement:display")
    public CommonResponse<?> getAllRole(@RequestParam Long satelliteId) {
        Map<Long, String> retMap =  rRoleService.getRoleList(satelliteId).stream().collect(Collectors.toMap(RRole::getId,RRole::getRoleName));
        return CommonResponse.success(retMap);
    }

}