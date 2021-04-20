package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import javax.websocket.Session;
import com.ht.cloud.entity.*;
import com.ht.cloud.response.Response;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;
import javax.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("user")
@RefreshScope
public class UserController {

    @Autowired
    ISUserService userService;

    @Autowired
    ISRoleService roleService;

    @Autowired
    ISPermissionService permissionService;

    @Autowired
    IRUserRoleService userRoleService;

    @Autowired
    IRRolePermissionService rolePermissionService;

    @Autowired
    IRRoleParamService roleParamService;
    @Autowired
    IRUserParamService userParamService;

    /**
     * 登录
     */
    @RequestMapping("/login")
    public Object login(Session session, @RequestBody SUser user) {
        //用户登录并且将登录用户的信息存入session
        //校验用户信息
        String userCode = user.getUserCode();
        String password = user.getPassword();
        if (StrUtil.isBlank(userCode)) {
            return ResponseUtil.errorResponse("用户名不能为空");
        }
        if (StrUtil.isBlank(password)) {
            return ResponseUtil.errorResponse("密码不能为空");
        }
        SUser user1 = userService.getUserInfo(userCode, password);
        if (user1 != null) {
            //登录成功,将用户信息存入session
           UserContext.putCurrebtUser(user);
            return ResponseUtil.successResponse("登录成功");
        }else {
            return ResponseUtil.errorResponse("用户名密码错误");
        }
    }

    /**
     * 查询当前登录用户的信息
     */
    @ResponseBody
    @RequestMapping("/getInfo")
    public Object getInfo(HttpServletRequest request) {
        //从session中获取当前用户
       SUser user = UserContext.getCurreentUser();
        /* 获取用户role set */
        List<RUserRole> userRoleList = userRoleService.lambdaQuery().select(RUserRole::getRoleId).eq(RUserRole::getUserId, user.getId()).list();
        Set<Long> roleIdSet = userRoleList.stream().map(RUserRole::getRoleId).collect(Collectors.toSet());
        if (CollectionUtil.isEmpty(roleIdSet)) {
            return ResponseUtil.errorResponse("20011", "用户没有对应角色");
        }
        List<SRole> roleList = roleService.lambdaQuery().in(SRole::getId, roleIdSet).list();
        user.setRoleList(roleList);

        /* 获取用户拥有的permissionId */
        List<RRolePermission> rolePermissionList = rolePermissionService.lambdaQuery()
                .in(RRolePermission::getRoleId, roleIdSet).eq(RRolePermission::getStatus, true).list();

        /* 获取 permissionCodeSet->格式为 menu_id:permission_code */
        Set<Long> permissionIdSet = rolePermissionList.stream().map(RRolePermission::getPermissionId).collect(Collectors.toSet());
        List<SPermission> permissionList = permissionService.lambdaQuery().in(SPermission::getId, permissionIdSet).list();
        Set<String> permissionCodeSet = permissionList.stream().map(e -> e.getMenuId() + ":" + e.getPermissionCode()).collect(Collectors.toSet());
        user.setPermissionCodeSet(permissionCodeSet);

        /* 获取 menuIdSet */
        permissionList = permissionService.lambdaQuery()
                .in(SPermission::getId, permissionIdSet)
                .eq(SPermission::getRequiredPermission, true).list();
        Set<Long> menuIdSet = permissionList.stream().map(SPermission::getMenuId).collect(Collectors.toSet());
        user.setMenuIdSet(menuIdSet);

        /* 获取用户拥有的参数权限 */
        List<RRoleParam> roleParamList = roleParamService.lambdaQuery().in(RRoleParam::getRoleId, roleIdSet).list();
        Set<Long> paramIds = roleParamList.stream().map(RRoleParam::getParamId).collect(Collectors.toSet());
        user.setParamIdSet(paramIds);

        /* 将包含权限信息的user对象放入session */
        UserContext.putCurrebtUser(user);
        return ResponseUtil.successResponse(user);
    }


    /**
     * ZENMS
     * 获取所有用户的信息(id、账号、昵称、手机号、头像、状态、角色)
     */
    @ResponseBody
    @RequestMapping(value = "/getAllUserInfos", method = {RequestMethod.GET, RequestMethod.POST})
    public Object getAllUserInfos() {
        List<SUser> userList = userService.lambdaQuery()
                .select(SUser::getId, SUser::getUserCode, SUser::getNickname, SUser::getMobile, SUser::getAvatar, SUser::getStatus)
                .orderByAsc(SUser::getId).list();
        userList.forEach(user -> {
            List<RUserRole> userRoleList = userRoleService.lambdaQuery().eq(RUserRole::getUserId, user.getId()).list();
            Set<Long> roleSet = userRoleList.stream().map(RUserRole::getRoleId).collect(Collectors.toSet());
            List<SRole> roleList = new ArrayList<>();
            List<Long> roleIdList = new ArrayList<>();
            if (roleSet.size() != 0) {
                roleList = roleService.lambdaQuery().in(SRole::getId, roleSet).list();
                roleIdList = roleList.stream().map(SRole::getId).collect(Collectors.toList());
            }
            user.setRoleList(roleList);
            user.setRoleIdList(roleIdList);
        });
        return ResponseUtil.successResponse(userList);
    }

    /**
     * 创建或更新用户
     */
    @ResponseBody
    @RequestMapping(value = "/createOrUpdateUser", method = {RequestMethod.POST})
    public Object createOrUpdateUser(@RequestBody SUser user) {
        /* 将传入的“”转换为null，防止数据更新时被更新 */
        String userCode = user.getUserCode();
        if (StrUtil.isBlank(userCode)) {
            user.setUserCode(null);
        }
        String nickname = user.getNickname();
        if (StrUtil.isBlank(nickname)) {
            user.setNickname(null);
        }
        String password = user.getPassword();
        if (StrUtil.isBlank(password)) {
            user.setPassword(null);
        }
        String mobile = user.getMobile();
        if (StrUtil.isBlank(mobile)) {
            user.setMobile(null);
        }
        String avatar = user.getAvatar();
        if (StrUtil.isBlank(avatar)) {
            user.setAvatar(null);
        }
        /* 判断用户的用户名是否已存在 */
        Long userId = user.getId();
        if (userId == null) {
            if (StrUtil.isBlank(user.getUserCode())) {
                return ResponseUtil.errorResponse("userCode不能为空!");
            }
            Integer count = userService.lambdaQuery().select(SUser::getId).eq(SUser::getUserCode, userCode).count();
            if (count != 0) {
                return ResponseUtil.errorResponse("用户名已存在");
            }
        }
        /* 判断用户是否传入密码 若传入则先对密码进行加密*/
        if (StrUtil.isNotBlank(password)) {
            BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
            String encode = encoder.encode(password);
        }
        /* 根据传入的数据创建或更新user */
        userService.saveOrUpdate(user);
        /* 若无需为用户赋予角色到这部就结束了 */
        List<Long> roleIdList = user.getRoleIdList();
        if (roleIdList == null || roleIdList.size() == 0) {
            return ResponseUtil.successResponse();
        }
        /* 删除用户的所有角色 */
        Long id = user.getId();
        userRoleService.lambdaUpdate().eq(RUserRole::getUserId, id).remove();
        /* 为用户赋予新角色 */
        List<RUserRole> userRoleList = new ArrayList<>();
        roleIdList.forEach(roleId -> {
            RUserRole userRole = new RUserRole();
            userRole.setUserId(id);
            userRole.setRoleId(roleId);
            userRoleList.add(userRole);
        });
        userRoleService.saveBatch(userRoleList);
        return ResponseUtil.successResponse();
    }


    /**
     * 删除用户
     */
    @ResponseBody
    @RequestMapping("/removeUser")
    public Object removeUser(@RequestParam("id") Long id) {
        if (id == null) {
            return ResponseUtil.errorResponse("传入的用户id不能为空");
        }
        /* 删除用户角色 */
        boolean roleRemoveStatus = userRoleService.lambdaUpdate().eq(RUserRole::getUserId, id).remove();
        /* 删除用户 */
        boolean userRemoveStatus = userService.removeById(id);
        if (!userRemoveStatus) {
            return ResponseUtil.errorResponse("用户删除失败");
        }
        return ResponseUtil.successResponse();
    }

    /**
     * 重设密码
     */
    @RequestMapping("/resetPassword")
    public Response resetPassword(@RequestParam("oldPassword") String oldPassword,
                                  @RequestParam("newPassword") String newPassword,
                                  @RequestParam("id") Long id) {
        // 先匹配旧密码是否正确
        // 不正确则返回信息,正确则加密新密码入库
        SUser user = userService.getById(id);
        if (MD5Utils.toMD5(oldPassword) == user.getPassword()) {
            userService.resetPassword(id, newPassword);
            return ResponseUtil.successResponse("修改成功");
        } else {
            return ResponseUtil.errorResponse("旧密码输入错误");
        }
    }

    /**
     * 查询用户-角色列表
     */
    @ResponseBody
    @RequestMapping(value = "/queryRoleByUserId", method = {RequestMethod.GET})
    public Object queryRoleByUserId(@RequestParam("userId") Long userId) {
        List<RUserRole> userRoleList = userRoleService.lambdaQuery().eq(RUserRole::getUserId, userId).orderByAsc(RUserRole::getRoleId).list();
        RUserRole userRole = userRoleService.getById(userId);
        return ResponseUtil.successResponse(userRoleList);
    }



    ///**
    // * s
    // * 退出登录
    // */
    //  @ResponseBody
    //  @RequestMapping("/logout")
    //  public Object logout() {
    //      try {
    //          SecurityUtils.logout();
    //      } catch (Exception e) {
    //      }
    //      return ResponseUtil.successResponse();
    //

}
