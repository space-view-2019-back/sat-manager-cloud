package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.crypto.digest.BCrypt;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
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
    public Object login(SUser user) {
        return userService.login(user);
    }

    /**
     * 创建新用户
     *
     * @param user
     * @return
     */
    @RequestMapping(value = "/register", method = RequestMethod.POST)
    public CommonResponse<SUser> register(SUser user) {
        user = userService.register(user);
        if (user == null) {
            return CommonResponse.error("用户创建失败，已存在用户名相同的用户！");
        }
        return CommonResponse.success(user);
    }

    /**
     * 查询当前登录用户的信息
     */
    @RequestMapping("/getInfo")
    public CommonResponse<Object> getInfo() {
        //从session中获取当前用户
        SUser user = UserContext.getCurreentUser();
        /* 获取用户role set */
        List<RUserRole> userRoleList = userRoleService.lambdaQuery().select(RUserRole::getRoleId).eq(RUserRole::getUserId, user.getId()).list();
        Set<Long> roleIdSet = userRoleList.stream().map(RUserRole::getRoleId).collect(Collectors.toSet());
        if (CollectionUtil.isEmpty(roleIdSet)) {
            return CommonResponse.error("用户没有对应角色");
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
        return CommonResponse.success(user);
    }


    /**
     * 获取所有用户的信息(id、账号、昵称、手机号、头像、状态、角色)
     */
    @RequestMapping(value = "/getAllUserInfos", method = {RequestMethod.GET, RequestMethod.POST})
    public CommonResponse<List<SUser>> getAllUserInfos() {
        List<SUser> userList = userService.lambdaQuery()
                .select(SUser::getId, SUser::getUsername, SUser::getNickname, SUser::getMobile, SUser::getAvatar, SUser::getStatus)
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
        return CommonResponse.success(userList);
    }

    /**
     * 创建或更新用户
     */
    @RequestMapping(value = "/createOrUpdateUser", method = {RequestMethod.POST})
    public CommonResponse<Object> createOrUpdateUser(@RequestBody SUser user) {
        /* 将传入的“”转换为null，防止数据更新时被更新 */
        String userCode = user.getUsername();
        if (StrUtil.isBlank(userCode)) {
            user.setUsername(null);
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
            if (StrUtil.isBlank(user.getUsername())) {
                return CommonResponse.validateError("userCode不能为空!");
            }
            Integer count = userService.lambdaQuery().select(SUser::getId).eq(SUser::getUsername, userCode).count();
            if (count != 0) {
                return CommonResponse.error("用户名已存在");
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
            return CommonResponse.success();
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
        // 推送至日志MQ
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.PARAM_CHECK_ERROR, "参数判读异常", null);
        ServiceUtil.serviceUtil.rocketMQTemplate.syncSendOrderly(RocketMQGlobalConstant.TOPIC_INSTRUCTION_PREJUDGE_DATA_MSG,"用户"+user.getUsername()+"更新了信息",user.getId().toString());
        return CommonResponse.success();
    }


    /**
     * 删除用户
     */
    @RequestMapping("/removeUser")
    public CommonResponse<Object> removeUser(@RequestParam("id") Long id) {
        if (id == null) {
            return CommonResponse.validateError("传入的用户id不能为空");
        }
        /* 删除用户角色 */
        boolean roleRemoveStatus = userRoleService.lambdaUpdate().eq(RUserRole::getUserId, id).remove();
        /* 删除用户 */
        boolean userRemoveStatus = userService.removeById(id);
        if (!userRemoveStatus) {
            return CommonResponse.error("用户删除失败");
        }

        return CommonResponse.success();
    }

    /**
     * 重设密码
     */
    @RequestMapping("/resetPassword")
    public CommonResponse resetPassword(@RequestParam("oldPassword") String oldPassword,
                                        @RequestParam("newPassword") String newPassword,
                                        @RequestParam("id") Long id) {
        // 先匹配旧密码是否正确
        // 不正确则返回信息,正确则加密新密码入库
        SUser user = userService.lambdaQuery().eq(SUser::getId, id).one();
        boolean c = BCrypt.checkpw(oldPassword, user.getPassword());
        if (c) {
            user.setPassword(BCrypt.hashpw(newPassword));
            userService.saveOrUpdate(user);
        } else {
            return CommonResponse.error("旧密码输入错误");
        }
        return null;
    }

    /**
     * 查询用户-角色列表
     */
    @RequestMapping(value = "/queryRoleByUserId", method = {RequestMethod.GET})
    public CommonResponse<List<RUserRole>> queryRoleByUserId(@RequestParam("userId") Long userId) {
        List<RUserRole> userRoleList = userRoleService.lambdaQuery().eq(RUserRole::getUserId, userId).orderByAsc(RUserRole::getRoleId).list();
        return CommonResponse.success(userRoleList);
    }

    /**
     * 退出登录
     */
    @ResponseBody
    @RequestMapping("/logout")
    public CommonResponse<Object> logout() {
        return CommonResponse.success();
    }

    /**
     * 获取所有用户的信息（包含角色、权限、密码） 不允许外界访问！！！
     */
    @RequestMapping(value = "/loadByUsername")
    public SUser loadByUsername(String username) {
        List<SUser> userList = userService.lambdaQuery()
                .eq(SUser::getUsername, username)
                .orderByAsc(SUser::getId).list();
        if (CollectionUtil.isEmpty(userList)) {
            return null;
        }
        SUser user = userList.get(0);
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
        return user;
    }

    @RequestMapping(value = "queryAllUser")
    public CommonResponse<List<SUser>> queryAllUser() {
        List<SUser> users = userService.lambdaQuery().list();
        return CommonResponse.success(users);
    }
}
