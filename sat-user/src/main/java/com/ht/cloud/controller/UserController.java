package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.ErrorResponseEnum;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("user")
@RefreshScope
public class UserController {
    @Autowired
    IRedisService redisService;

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

    @Autowired
    IBParamService paramService;
    @Autowired
    ISServiceLogService logService;
    @Autowired
    IRUserSequenceService userSequenceService;
    @Autowired
    IBInstructionService instructionService;
    @Autowired
    IRUserSequenceInstructionService userSequenceInstructionService;

    /**
     * 登录
     */
    @RequestMapping("/login")
    public Object login(SUser user) {
        SUser user1 = userService.lambdaQuery().eq(SUser::getUsername, user.getUsername()).one();
        return userService.login(user, user1);
    }

    /**
     * 创建新用户
     *
     * @param user 用户信息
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
     *
     * @param request 请求
     * @return 用户信息
     */
    @RequestMapping("/getInfo")
    public CommonResponse<Object> getInfo(HttpServletRequest request) {
        //从session中获取当前用户
        Long userId = AuthUtil.getUserInfo(request).getId();
        SUser user = userService.lambdaQuery().eq(SUser::getId, userId).one();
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

        /*获取用户最后一次登录时间*/
        List<SServiceLog> logs = logService.lambdaQuery()
                .eq(SServiceLog::getType, 705)
                .eq(SServiceLog::getTypeInfo, userId)
                .last("limit 1 offset 0").list();
        for (SServiceLog sServiceLog : logs) {
            user.setLoginTime(sServiceLog.getInsertTime());
        }
        /* 将包含权限信息的user对象放入session */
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
    public CommonResponse<Object> createOrUpdateUser(@RequestBody SUser user, HttpServletRequest request) {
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
        //获取此时操作的用户ID
        Long operUserId = AuthUtil.getUserInfo(request).getId();
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USER_MANAGE, JacksonUtil.toJsonString("用户 " + user.getUsername() + "信息创建成功"), userId, null, operUserId);
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.CONSUMER_SERVICE_LOG_MSG_GROUP, log);
        return CommonResponse.success();
    }

    /**
     * 删除用户
     */
    @RequestMapping("/removeUser")
    public CommonResponse<Object> removeUser(@RequestParam("id") Long userId, HttpServletRequest request) {
        SUser user = userService.lambdaQuery().eq(SUser::getId, userId).one();
        /* 删除用户角色 */
        userRoleService.lambdaUpdate().eq(RUserRole::getUserId, userId).remove();
        /* 删除用户 */
        userService.lambdaUpdate().eq(SUser::getId, userId).remove();
        //获取此时操作的用户ID
        Long operUserId = AuthUtil.getUserInfo(request).getId();
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USER_MANAGE, JacksonUtil.toJsonString("用户 " + user.getUsername() + "信息创建成功"), userId, null, operUserId);
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.CONSUMER_SERVICE_LOG_MSG_GROUP, log);
        return CommonResponse.success();
    }

    /**
     * 重设密码
     *
     * @param oldPassword 旧密码
     * @param newPassword 新密码
     * @param id          用户id
     * @return
     */
    @RequestMapping("/resetPassword")
    public CommonResponse resetPassword(@RequestParam("oldPassword") String oldPassword,
                                        @RequestParam("newPassword") String newPassword,
                                        @RequestParam("id") Long id) {
        // 先匹配旧密码是否正确
        // 不正确则返回信息,正确则加密新密码入库
        SUser user = userService.lambdaQuery().eq(SUser::getId, id).one();
        boolean ifRight = BCrypt.checkpw(oldPassword, user.getPassword());
        if (ifRight) {
            user.setPassword(BCrypt.hashpw(newPassword));
            userService.saveOrUpdate(user);
        } else {
            return CommonResponse.error("旧密码输入错误");
        }
        return null;
    }

    /**
     * 退出登录
     */
    @RequestMapping("/logout")
    public CommonResponse logout(SUser user) {
        // 推送至日志MQ
        String data = new SimpleDateFormat("yyyy" + "年" + "MM" + "月" + "dd" + "日" + "hh" + "点" + "mm" + "分" + "ss" + "秒").format(new Date());
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USER_LOGOUT, JacksonUtil.toJsonString("用户: " + user.getUsername() + " 在" + data + "退出登录"), user.getId(), null);
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.CONSUMER_SERVICE_LOG_MSG_GROUP, log);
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

    /**
     * 查询所有用户
     *
     * @return
     */
    @RequestMapping(value = "/queryAllUser")
    public CommonResponse<List<SUser>> queryAllUser() {
        List<SUser> users = userService.lambdaQuery().list();
        return CommonResponse.success(users);
    }

    /**
     * 是否放行
     *
     * @param request 请求
     * @param url     url
     * @return 返回信息
     */
    @RequestMapping("/isPass")
    public CommonResponse<Object> isPass(HttpServletRequest request, String url) {
        Long userId = AuthUtil.getUserInfo(request).getId();
        Object menuListJson = redisService.hGet(RedisGlobalConstant.HASH_SMC_USER_MENU, userId.toString());
        List<SMenu> menuList = JacksonUtil.parseObject(menuListJson.toString(), new TypeReference<List<SMenu>>() {
        });
        long count = menuList.stream().filter(e -> e.getUrl().equals(url)).count();
        if (url.contains("/telemetryDisplay")) { // 由参数权限动态生成的菜单不在s_menu表中 直接放行
            return CommonResponse.success(menuList);
        }
        if (count == 0) {
            return CommonResponse.error(ErrorResponseEnum.FORBIDDEN);
        }
        return CommonResponse.success();
    }

    /**
     * 获取符合条件的用户拥有权限的参数
     *
     * @param condition 查询条件
     * @param request   请求
     * @return 符合条件的参数集合
     */
    @RequestMapping("/getRoleParamsByCondition")
    public CommonResponse getRoleParamsByCondition(@RequestParam("condition") String condition, HttpServletRequest request) {
        // 获取当前登录用户的参数权限
        Long userId = AuthUtil.getUserInfo(request).getId();
        SUser user = userService.lambdaQuery().eq(SUser::getId, userId).one();
        Set<Long> userParamIdSet = user.getParamIdSet();
        // 获取符合条件的数据
        BParam bParam = JacksonUtil.parseObject(condition, BParam.class);
        String paraCode = bParam.getParaCode();
        String paraName = bParam.getParaName();
        Long satelliteId = bParam.getSatelliteId();

        List<BParam> conditionParams = paramService.lambdaQuery()
                .likeRight(StrUtil.isNotBlank(paraCode), BParam::getParaCode, paraCode)
                .likeRight(StrUtil.isNotBlank(paraName), BParam::getParaName, paraName)
                .eq(satelliteId != null, BParam::getSatelliteId, satelliteId)
                .orderByAsc(BParam::getParaCode)
                .list();

        // 取交集
        conditionParams.removeIf(e -> !userParamIdSet.contains(e.getId()));
        return CommonResponse.success(conditionParams);
    }

    /**
     * 显示所有用户分页(仅管理员可用)
     *
     * @param page 分页参数
     * @return 分页list
     */
    @RequestMapping("/allUsers")
    public CommonResponse<List<SUser>> allUsers(String page) {
        Page<SServiceLog> pageInfo = JacksonUtil.parseObject(page, Page.class);
        List<SUser> allUser = userService.queryAllUser(pageInfo);
        return CommonResponse.success(allUser);
    }

    /**
     * 启用或禁用用户
     *
     * @param id     用户id
     * @param status 状态
     * @return 返回信息
     */
    @RequestMapping("/toogleUserStatus")
    public CommonResponse toogleUserStatus(Long id, Integer status) {
        SUser user = userService.lambdaQuery().eq(SUser::getId, id).one();
        user.setStatus(status);
        userService.lambdaUpdate().update(user);
        return CommonResponse.success("");
    }

    /**
     * 获取用户登录信息
     *
     * @param id 用户id
     * @return
     */
    @RequestMapping("/queryLoginRecord")
    public CommonResponse<List<SServiceLog>> queryLoginRecord(Long id) {
        List<SServiceLog> logList = logService.lambdaQuery().eq(SServiceLog::getTypeInfo, id).orderByAsc(SServiceLog::getInsertTime).list();
        return CommonResponse.success(logList);
    }

    /**
     * 用户自定义快速序列
     *
     * @param insList     指令id列表
     * @param satelliteId 卫星ID
     * @param name        自定义队列名称
     * @param description 自定义队列描述
     * @param request     请求
     * @return 成功信息
     */
    @RequestMapping(value = "/addQuickSequence")
    public CommonResponse addQuickSequence(String[] insList, Long satelliteId, String name, String description, HttpServletRequest request, Integer sort,Integer type) {
        Long userId = AuthUtil.getUserInfo(request).getId();
        RUserSequence sequence = new RUserSequence();
        List<Object> list = new ArrayList<>();
        if (insList.length > 0) {
            for (Object o : insList) {
                list.add(o);
            }
        }
        sequence.setUserId(userId);
        sequence.setSatelliteId(satelliteId);
        sequence.setLabel(name);
        sequence.setDescription(description);
        sequence.setSort(sort);
        userSequenceService.saveOrUpdate(sequence);
        /*新增指令-快速列表中间表*/

        for (int i = 0; i < insList.length; i++) {
            RUserSequenceInstruction userSequenceInstruction = new RUserSequenceInstruction();
            userSequenceInstruction.setInstructionId(Long.parseLong(insList[i]));
            userSequenceInstruction.setSequenceId(sequence.getId());
            userSequenceInstruction.setInstructionSendType(type);
            userSequenceInstructionService.save(userSequenceInstruction);
        }
        return CommonResponse.success("添加成功");
    }

    /**
     * 查询快速列表
     *
     * @param satelliteId 卫星id
     * @param request
     * @return
     */
    @RequestMapping(value = "/querySequenceList")
    public CommonResponse<List<RUserSequence>> queryQuickSequence(Long satelliteId, HttpServletRequest request) {
        Long userId = AuthUtil.getUserInfo(request).getId();
        /*获取用户序列列表*/
        List<RUserSequence> sequenceList = userSequenceService.lambdaQuery().eq(RUserSequence::getUserId, userId)
                .eq(RUserSequence::getSatelliteId, satelliteId).orderByAsc(RUserSequence::getSort).list();
        //获取列表中包含的instruction
        for (RUserSequence userSequence : sequenceList) {
            List<BInstruction> instructions = new ArrayList<>();
            List<RUserSequenceInstruction> userInstructionSequences = userSequenceInstructionService.lambdaQuery().
                    eq(RUserSequenceInstruction::getSequenceId, userSequence.getId()).list();
            for (RUserSequenceInstruction userInstructionSequence : userInstructionSequences) {
                List<BInstruction> instruction = instructionService.lambdaQuery().
                        eq(BInstruction::getId, userInstructionSequence.getInstructionId()).list();
                if (CollectionUtil.isNotEmpty(instruction)) {
                    instructions.addAll(instruction);
                }
            }
            userSequence.setInstructionList(instructions);
        }
        return CommonResponse.success(sequenceList);
    }

    /**
     * 查询用户-角色列表
     *
     * @param userId 用户id
     * @return
     */
    @RequestMapping(value = "/queryRoleByUserId", method = {RequestMethod.GET})
    public CommonResponse<List<RUserRole>> queryRoleByUserId(@RequestParam("userId") Long userId) {
        List<RUserRole> userRoleList = userRoleService.lambdaQuery().eq(RUserRole::getUserId, userId).orderByAsc(RUserRole::getRoleId).list();
        for (RUserRole userRole : userRoleList) {
            List<Long> roleIds = new ArrayList<>();
            roleIds.add(userRole.getRoleId());
            List<SRole> roles = roleService.lambdaQuery().in(SRole::getId, roleIds).list();
            userRole.setRoleList(roles);
        }
        return CommonResponse.success(userRoleList);
    }

    /**
     * 移除指令快速序列
     *
     * @param id
     * @return
     */
    @RequestMapping(value = "/removeSequenceList")
    public CommonResponse removeSequenceList(Long id) {
        userSequenceService.lambdaUpdate().eq(RUserSequence::getId, id).remove();
        return CommonResponse.success();
    }
}
