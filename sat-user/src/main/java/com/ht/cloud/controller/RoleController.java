package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.RRolePermissionBO;
import com.ht.cloud.entity.*;
import com.ht.cloud.lifeCycle.RunAtStart;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/role")
public class RoleController {
    @Autowired
    ISRoleService roleService;
    @Autowired
    IRUserRoleService userRoleService;
    @Autowired
    ISUserService userService;
    @Autowired
    IRRolePermissionService rolePermissionService;
    @Autowired
    ISPermissionService permissionService;
    @Autowired
    IRRoleParamService roleParamService;
    @Autowired
    IBParamService paramService;
    @Autowired
    IRedisService redisService;
    @Autowired
    RunAtStart start;

    /**
     * 添加新角色
     *
     * @return
     */
    @RequestMapping(value = "/addRole", method = {RequestMethod.POST})
    public CommonResponse<Object> addRole() {
        return CommonResponse.success();
    }


    /**
     * 获取所有角色的信息（角色用户、角色菜单、角色权限）
     *
     * @return 所有角色list
     */
    @RequestMapping(value = "/getAllRoleInfos", method = {RequestMethod.POST})
    public CommonResponse<List<SRole>> getAllRoleInfos() {
        /* 获取所有角色 */
        List<SRole> roleList = roleService.lambdaQuery().orderByAsc(SRole::getId).list();
        /* 获取每个角色对应的用户、菜单、权限 */
        roleList.forEach(role -> {
            Long roleId = role.getId();
            /* 获取每个角色对应的用户 */
            List<RUserRole> userRoleList = userRoleService.lambdaQuery().eq(RUserRole::getRoleId, roleId).list();
            Set<Long> userIdSet = userRoleList.stream().map(RUserRole::getUserId).collect(Collectors.toSet());
            if (userIdSet.size() != 0) {
                List<SUser> userList = userService.lambdaQuery().select(SUser::getId, SUser::getNickname).in(SUser::getId, userIdSet).eq(SUser::getStatus, true).list();
                role.setUserList(userList);
            } else {
                role.setUserList(new ArrayList<>());
            }
            /* 获取每个角色对应的菜单权限 */
            List<RRolePermission> rolePermissionList = rolePermissionService.lambdaQuery()
                    .eq(RRolePermission::getRoleId, roleId)
                    .eq(RRolePermission::getStatus, true).list();
            Set<Long> permissionIdSet = rolePermissionList.stream().map(RRolePermission::getPermissionId).collect(Collectors.toSet());
            if (CollectionUtil.isNotEmpty(permissionIdSet)) {
                List<SPermission> permissionList = permissionService.lambdaQuery().in(SPermission::getId, permissionIdSet).list();
                role.setPermissionList(permissionList);
            }
            /* 获取角色对应的参数权限 */
            List<RRoleParam> roleParamList = roleParamService.lambdaQuery().eq(RRoleParam::getRoleId, roleId).list();
            List<Long> paramIdList = roleParamList.stream().map(RRoleParam::getParamId).collect(Collectors.toList());
            if (CollectionUtil.isNotEmpty(paramIdList)) {
                List<BParam> paramList = paramService.lambdaQuery().in(BParam::getId, paramIdList).list();
                role.setParamList(paramList);
            } else {
                role.setParamList(new ArrayList<>());
            }
        });
        return CommonResponse.success(roleList);
    }

    /**
     * 更新角色信息
     *
     * @param roleJson      角色信息
     * @param permissionIds 权限信息
     * @param paramIds      参数id
     * @return
     */
    @RequestMapping(value = "/saveOrUpdate", method = {RequestMethod.POST})
    public CommonResponse<Object> saveOrUpdate(@RequestParam("roleInfo") String roleJson, Long[] permissionIds, String[] paramIds) {
        SRole role = JacksonUtil.parseObject(roleJson, SRole.class);
        roleService.saveOrUpdate(role);
        Long roleId = null;
        if (role != null) {
            roleId = role.getId();
        }
        /* 更新角色菜单权限 */
        if (roleId != null) {
            rolePermissionService.lambdaUpdate().eq(RRolePermission::getRoleId, roleId).remove();
            roleParamService.lambdaUpdate().eq(RRoleParam::getRoleId, roleId).remove();
        }
        if (permissionIds != null) {
            List<RRolePermission> rolePermissionList = new ArrayList<>();
            for (Long permissionId : permissionIds) {
                RRolePermission rolePermission = new RRolePermission();
                rolePermission.setPermissionId(permissionId);
                rolePermission.setRoleId(roleId);
                rolePermission.setStatus(true);
                rolePermissionList.add(rolePermission);
            }
            rolePermissionService.saveBatch(rolePermissionList);
            //刷新用户菜单缓存
            start.cacheUserMenu();
        }
        /* 更新角色参数权限 */
        if (paramIds != null) {
            List<RRoleParam> paramPermissionList = new ArrayList<>();
            for (String paramId : paramIds) {
                RRoleParam paramPermission = new RRoleParam();
                paramPermission.setParamId(Long.parseLong(paramId));
                paramPermission.setRoleId(roleId);
                paramPermissionList.add(paramPermission);
            }
            roleParamService.saveBatch(paramPermissionList);
        }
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
        /* 删除角色所有的参数权限 */
        roleParamService.lambdaUpdate().eq(RRoleParam::getRoleId, roleId).remove();
        /* 删除r_user_role表中用户角色关系 */
        userRoleService.lambdaUpdate().eq(RUserRole::getRoleId, roleId).remove();
        /* 删除角色 */
        roleService.removeById(roleId);
        return CommonResponse.success();
    }

    /**
     * 获取所有的角色
     *
     * @return
     */
    @RequestMapping(value = "/getAllRole", method = {RequestMethod.POST})
    public CommonResponse<List<SRole>> getAllRoles() {
        List<SRole> roleList = roleService.lambdaQuery().orderByAsc(SRole::getId).list();
        return CommonResponse.success(roleList);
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
     * 新增或修改角色权限
     *
     * @param rolePermission 角色权限参数
     * @return 返回信息
     */
    @RequestMapping(value = "/saveOrUpdateRolePermission", method = {RequestMethod.POST})
    public CommonResponse addPermission(@RequestBody RRolePermission rolePermission) {
        Long roleId = rolePermission.getRoleId();
        Long permissionId = rolePermission.getPermissionId();
        if (roleId == null || permissionId == null) {
            return CommonResponse.error("角色或权限不能为空");
        }
        //新增权限默认可用
        rolePermission.setStatus(true);
        /* 为角色添加权限 */
        rolePermissionService.saveOrUpdate(rolePermission);
        return CommonResponse.success();
    }

    /**
     * 查询角色权限
     *
     * @return
     */
    @RequestMapping("queryRolePermission")
    public CommonResponse< Map<String, List<RRolePermissionBO>>> queryRolePermission() {
        List<RRolePermissionBO> list = rolePermissionService.queryRolePermisison();
        Map<String, List<RRolePermissionBO>> map = list.stream().collect(Collectors.groupingBy(RRolePermissionBO::getRoleName));
        return CommonResponse.success(map);
    }

    /**
     * 删除角色权限
     *
     * @param id id
     * @return
     */
    @RequestMapping("/deleteRolePermission")
    public CommonResponse deleteRolePermission(Long id) {
        rolePermissionService.lambdaUpdate().eq(RRolePermission::getId, id).remove();
        return CommonResponse.success();
    }
}
