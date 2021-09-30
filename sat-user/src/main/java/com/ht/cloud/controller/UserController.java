package com.ht.cloud.controller;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletRequest;

import org.apache.commons.beanutils.ConvertUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alibaba.druid.util.StringUtils;
import com.alibaba.fastjson.JSONArray;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.bo.UserLogInfoBO;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BConstellation;
import com.ht.cloud.entity.BInstruction;
import com.ht.cloud.entity.BPackage;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.RRolePermission;
import com.ht.cloud.entity.RUserApplication;
import com.ht.cloud.entity.RUserParamPermission;
import com.ht.cloud.entity.RUserRole;
import com.ht.cloud.entity.RUserSatellite;
import com.ht.cloud.entity.RUserSequence;
import com.ht.cloud.entity.RUserSequenceInstruction;
import com.ht.cloud.entity.RUserSubscribe;
import com.ht.cloud.entity.SMenu;
import com.ht.cloud.entity.SPermission;
import com.ht.cloud.entity.SRole;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.ErrorResponseEnum;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.lifecycle.RunAtStart;
import com.ht.cloud.service.IBConstellationService;
import com.ht.cloud.service.IBInstructionService;
import com.ht.cloud.service.IBPackageService;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.IRRolePermissionService;
import com.ht.cloud.service.IRUserApplicationService;
import com.ht.cloud.service.IRUserParamPermissionService;
import com.ht.cloud.service.IRUserRoleService;
import com.ht.cloud.service.IRUserSatelliteService;
import com.ht.cloud.service.IRUserSequenceInstructionService;
import com.ht.cloud.service.IRUserSequenceService;
import com.ht.cloud.service.IRUserSubscribeService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISMenuService;
import com.ht.cloud.service.ISPermissionService;
import com.ht.cloud.service.ISRoleService;
import com.ht.cloud.service.ISServiceLogService;
import com.ht.cloud.service.ISUserService;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StrUtil;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ZipUtil;
import cn.hutool.crypto.digest.BCrypt;
import lombok.extern.slf4j.Slf4j;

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
    IBParamService paramService;

    @Autowired
    ISServiceLogService logService;

    @Autowired
    IRUserSequenceService userSequenceService;

    @Autowired
    IBInstructionService instructionService;

    @Autowired
    IRUserSequenceInstructionService userSequenceInstructionService;

    @Autowired
    ISMenuService menuService;

    @Autowired
    IBConstellationService constellationService;

    @Autowired
    IBSatelliteService satelliteService;

    @Autowired
    IRUserParamPermissionService userParamPermissionService;

    @Autowired
    IBPackageService packageService;

    @Autowired
    RunAtStart start;

    @Autowired
    IRUserApplicationService userApplicationService;

    @Autowired
    IRUserSatelliteService userSatelliteService;

    @Autowired
    IDEnumerateService enumerateService;

    @Autowired
    IRUserSubscribeService subscribeService;

    /**
     * 登录
     */
    @RequestMapping("/login")
    public Object login(SUser user) {
        List<SUser> userList = userService.lambdaQuery()
                .eq(SUser::getUsername, user.getUsername())
                .eq(SUser::getStatus, 1).list();
        if (CollectionUtil.isEmpty(userList)) {
            return CommonResponse.error("用户不存在或已被禁用！");
        }
        user.setId(userList.get(0).getId());
        return userService.login(user);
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
//        start.cacheUser();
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
        /* 获取当前用户 */
        Long userId = AuthUtil.getUserInfo(request).getId();
        SUser user = userService.getById(userId);
        user.setPassword(null);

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
        permissionList = permissionService.lambdaQuery().in(SPermission::getId, permissionIdSet).eq(SPermission::getRequiredPermission, true).list();
        Set<Long> menuIdSet = permissionList.stream().map(SPermission::getMenuId).collect(Collectors.toSet());
        user.setMenuIdSet(menuIdSet);

//        /*获取用户最后一次登录时间*/
//        List<SServiceLog> logs = logService.lambdaQuery()
//                .eq(SServiceLog::getType, ServiceLogTypeEnum.USER_LOGIN.getType())
//                .eq(SServiceLog::getTypeInfo, userId)
//                .last("limit 1 offset 0").list();
//        if (CollectionUtil.isNotEmpty(logs)) {
//            user.setLoginTime(logs.get(0).getInsertTime());
//        }

        /* 将包含权限信息的user对象放入session */
        return CommonResponse.success(user);
    }


    /**
     * 获取所有用户的信息(id、账号、昵称、手机号、头像、状态、角色)
     */
    @RequestMapping(value = "/getAllUserInfos")
    public CommonResponse<List<SUser>> getAllUserInfos() {
        /* 获取所有的用户列表 */
        List<SUser> userList = userService.lambdaQuery()
                .select(SUser::getId, SUser::getUsername, SUser::getNickname, SUser::getMobile, SUser::getAvatar, SUser::getStatus)
                .orderByAsc(SUser::getId).list();

        Map<Long, List<RUserRole>> userIdRUserRoleListMap = userRoleService.list()
                .stream().collect(Collectors.groupingBy(RUserRole::getUserId));

        userList.forEach(user -> {
            Long userId = user.getId();
            List<RUserRole> userRoles = userIdRUserRoleListMap.get(userId);
            List<SRole> roleList = new ArrayList<>();
            List<Long> roleIdList = new ArrayList<>();
            if (CollectionUtil.isNotEmpty(userRoles)) {
                Set<Long> roleIdSet = userRoles.stream().map(RUserRole::getRoleId).collect(Collectors.toSet());
                roleList = roleService.lambdaQuery().in(SRole::getId, roleIdSet).list();
                roleIdList = new ArrayList<>(roleIdSet);
            }
            user.setRoleList(roleList);
            user.setRoleIdList(roleIdList);
            user.setPassword(null);
        });
        return CommonResponse.success(userList);
    }

    /**
     * 创建或更新用户
     */
    @RequestMapping(value = "/createOrUpdateUser", method = {RequestMethod.POST})
    public CommonResponse<Object> createOrUpdateUser(@RequestParam("user") String userJson, HttpServletRequest request) {
        SUser user = JacksonUtil.parseObject(userJson, SUser.class);
        /* 判断是否为新建用户 */
        Long userId = user.getId();
        if (userId == null) { // 新建用户
            String password = user.getPassword();
            if (StrUtil.isEmpty(password)) {
                return CommonResponse.error("用户密码为空！");
            }
            user.setPassword(new BCryptPasswordEncoder().encode(password));
            user.setCreateTime(LocalDateTime.now());
            user.setStatus(1);
            this.userService.save(user);
        } else { // 修改用户
            String password = user.getPassword();
            if (StrUtil.isNotEmpty(password)) {
                user.setPassword(new BCryptPasswordEncoder().encode(password));
            }
            this.userService.updateById(user);
        }

        /* 删除用户的所有角色 */
        Long id = user.getId();
        userRoleService.lambdaUpdate().eq(RUserRole::getUserId, id).remove();
        /* 为用户赋予新角色 */
        List<RUserRole> userRoleList = new ArrayList<>();
        user.getRoleIdList().forEach(roleId -> {
            RUserRole userRole = new RUserRole();
            userRole.setUserId(id);
            userRole.setRoleId(roleId);
            userRoleList.add(userRole);
        });
        userRoleService.saveBatch(userRoleList);

        final Long finalUserId = user.getId();
        Map<Long, Long> paramIdSatIdMap = paramService.list().stream().collect(Collectors.toMap(BParam::getId, BParam::getSatelliteId));
        /* 删除用户的参数权限 */
        userParamPermissionService.lambdaUpdate().eq(RUserParamPermission::getUserId, finalUserId).remove();
        /* 为用户赋予新的参数权限 */
        List<RUserParamPermission> userParamPermissions = new ArrayList<>();
        user.getParamIdList().forEach(paramId -> {
            RUserParamPermission paramPermission = new RUserParamPermission();
            paramPermission.setParamId(paramId);
            paramPermission.setUserId(finalUserId);
            paramPermission.setSatelliteId(paramIdSatIdMap.get(paramId));
            userParamPermissions.add(paramPermission);
        });
        userParamPermissionService.saveBatch(userParamPermissions);

        /* 刷新用户菜单缓存 */
//        start.cacheUserMenu();

        /* 推送至日志MQ */
        Long operUserId = AuthUtil.getUserInfo(request).getId();// 获取此时操作的用户ID
        UserLogInfoBO logInfo = new UserLogInfoBO(id, user.getNickname(), LocalDateTime.now(), "信息创建成功");
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USER_MANAGE, logInfo, finalUserId, null, operUserId);
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.CONSUMER_SERVICE_LOG_MSG_GROUP, log);
        return CommonResponse.success();
    }

    /**
     * 删除用户
     */
    @RequestMapping("/removeUser")
    public CommonResponse<Object> removeUser(@RequestParam("userId") Long userId, HttpServletRequest request) {
        SUser user = userService.lambdaQuery().eq(SUser::getId, userId).one();
        /* 删除用户角色 */
        userRoleService.lambdaUpdate().eq(RUserRole::getUserId, userId).remove();
        /* 删除用户 */
        userService.lambdaUpdate().eq(SUser::getId, userId).remove();
        //获取此时操作的用户ID
        Long operUserId = AuthUtil.getUserInfo(request).getId();
        UserLogInfoBO logInfo = new UserLogInfoBO(userId, user.getNickname(), LocalDateTime.now(), "删除成功");
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USER_MANAGE, logInfo, userId, null, operUserId);
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.CONSUMER_SERVICE_LOG_MSG_GROUP, log);
        redisService.del(String.valueOf(userId));
        return CommonResponse.success();
    }

    /**
     * 重设密码
     *
     * @param oldPassword 旧密码
     * @param newPassword 新密码
     * @return
     */
    @RequestMapping("/resetPassword")
    public CommonResponse resetPassword(String oldPassword, String newPassword, HttpServletRequest request) {
        // 先匹配旧密码是否正确
        // 不正确则返回信息,正确则加密新密码入库
        Long userId = AuthUtil.getUserInfo(request).getId();
        SUser user = userService.lambdaQuery().eq(SUser::getId, userId).one();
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
        UserLogInfoBO logInfo = new UserLogInfoBO(user.getId(), "退出登录");
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USER_LOGOUT, logInfo, user.getId(), null, user.getId());
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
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
        List<SMenu> menuList = menuService.getMenuByUserId(userId);
        /* 白名单用户直接放行 */
        String menuWhiteListJson = this.enumerateService.getValue("menuWhiteList");
        List<String> menuWhiteList = JacksonUtil.parseObject(menuWhiteListJson, ArrayList.class);
        if (menuWhiteList.contains(url)) {
            return CommonResponse.success(menuList);
        }

        /* 获取用户的菜单 */
        long count = menuList.stream().filter(e -> e.getUrl().equals(url)).count();
        if (count == 0) {
            return CommonResponse.error(ErrorResponseEnum.FORBIDDEN);
        }
        return CommonResponse.success();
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
     * @param id 用户id
     */
    @RequestMapping("/toggleUserStatus")
    public CommonResponse<?> toggleUserStatus(Long id, HttpServletRequest request) {
        if (id == null) {
            return CommonResponse.error("传入用户id为空！");
        }
        SUser user = userService.getById(id);
        int newStatus = new Integer(1).equals(user.getStatus()) ? 0 : 1;
        userService.lambdaUpdate().eq(SUser::getId, id).set(SUser::getStatus, newStatus).update();
        Long operUserId = AuthUtil.getUserInfo(request).getId();
        UserLogInfoBO logInfo = new UserLogInfoBO(id, user.getNickname(), LocalDateTime.now(), "启用/禁用用户");
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USER_MANAGE, logInfo, user.getId(), null, operUserId);
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.CONSUMER_SERVICE_LOG_MSG_GROUP, log);
        return CommonResponse.success();
    }

//    /**
//     * 获取用户登录信息
//     *
//     * @param id 用户id
//     */
//    @RequestMapping("/queryLoginRecord")
//    public CommonResponse<List<SServiceLog>> queryLoginRecord(Long id) {
//        List<SServiceLog> logList = logService.lambdaQuery().eq(SServiceLog::getTypeInfo, id).orderByAsc(SServiceLog::getInsertTime).list();
//        return CommonResponse.success(logList);
//    }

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
    public CommonResponse addQuickSequence(String insList, Long satelliteId, String name, String description, HttpServletRequest request) {
        Long userId = AuthUtil.getUserInfo(request).getId();
        RUserSequence sequence = new RUserSequence();
        sequence.setUserId(userId);
        sequence.setSatelliteId(satelliteId);
        sequence.setLabel(name);
        sequence.setDescription(description);
        userSequenceService.saveOrUpdate(sequence);

        /*新增指令-快速列表中间表*/
        //将接收到的数据转成list
        List<RUserSequenceInstruction> list = JSONArray.parseArray(insList, RUserSequenceInstruction.class);
        for (RUserSequenceInstruction userSequenceInstruction : list) {
            userSequenceInstruction.setSequenceId(sequence.getId());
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
        List<RUserSequenceInstruction> userSequenceInstructions = new ArrayList<>();
        for (RUserSequence userSequence : sequenceList) {
            userSequenceInstructions = userSequenceInstructionService.lambdaQuery().eq(RUserSequenceInstruction::getSequenceId, userSequence.getId()).list();
            for (RUserSequenceInstruction userSequenceInstruction : userSequenceInstructions) {
                BInstruction instruction = instructionService.lambdaQuery().eq(BInstruction::getId, userSequenceInstruction.getInstructionId()).one();
                userSequenceInstruction.setInstruction(instruction);
            }
            userSequence.setUserSequenceInstructions(userSequenceInstructions);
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

    /**
     * 查询用户拥有权限的的星座卫星信息
     */
    @RequestMapping(value = "/queryAuthedSatelliteGroup")
    public CommonResponse<Map<String, List<BSatellite>>> queryAuthedSatelliteGroup(HttpServletRequest request) {
        /* 获取用户id */
        Long userId = AuthUtil.getUserInfo(request).getId();

        /* 获取用户拥有的卫星id权限 */
        Set<Long> satelliteIds = this.userParamPermissionService.lambdaQuery()
                .select(RUserParamPermission::getSatelliteId).eq(RUserParamPermission::getUserId, userId)
                .groupBy(RUserParamPermission::getSatelliteId).list().stream()
                .map(RUserParamPermission::getSatelliteId).collect(Collectors.toSet());
        if (CollectionUtil.isEmpty(satelliteIds)) {
            return CommonResponse.error("用户不存在已授权卫星！");
        }

        /* 获取一个 key-星座id，value-星座名称的Map */
        Map<Long, String> constellationIdConstellationNameMap = constellationService.list().stream()
                .collect(Collectors.toMap(BConstellation::getId, BConstellation::getConstellationName));

        /* 获取用户拥有权限的卫星 */
        List<BSatellite> satellites = this.satelliteService.lambdaQuery()
                .in(BSatellite::getId, satelliteIds)
                .orderByAsc(BSatellite::getConstellationId, BSatellite::getId)
                .list();

        satellites.forEach(satellite -> {
            satellite.setConstellation(constellationIdConstellationNameMap.get(satellite.getConstellationId()));
        });

        /* key-星座名称 value-星座下的BSatellite对象List 的Map */
        Map<String, List<BSatellite>> constellationSatellitesMap = satellites.stream()
                .collect(Collectors.groupingBy(BSatellite::getConstellation));

        return CommonResponse.success(constellationSatellitesMap);
    }

    /**
     * 获取用户拥有权限的遥测包信息和参数信息
     *
     * @param satelliteId 卫星id
     * @return key-卫星id value-key为包名称，value-为包中包含的所有遥测参数 的Map
     */
    @PostMapping(value = "/queryAuthedParamGroup")
    public CommonResponse<?> queryAuthedParamGroup(HttpServletRequest request, Long satelliteId) {
        /* 获取用户拥有的参数权限 */
        Long userId = AuthUtil.getUserInfo(request).getId();
        Set<Long> authedParamIds = this.userParamPermissionService.lambdaQuery()
                .eq(RUserParamPermission::getUserId, userId)
                .eq(satelliteId != null, RUserParamPermission::getSatelliteId, satelliteId)
                .list().stream().map(RUserParamPermission::getParamId).collect(Collectors.toSet());

        if (CollectionUtil.isEmpty(authedParamIds)) {
            return CommonResponse.error("用户不存在已授权参数！");
        }

        /* 根据卫星ID对param进行分组 */
        List<BParam> authedParams = this.paramService.lambdaQuery()
                .select(BParam::getId, BParam::getMaxValue, BParam::getMinValue, BParam::getParaCode, BParam::getParaName, BParam::getSatelliteId)
                .in(BParam::getId, authedParamIds).eq(satelliteId != null, BParam::getSatelliteId, satelliteId)
                .orderByAsc(BParam::getParaCode).list();
        /*获取用户已经订阅的参数*/
        Set<Long> userSubscribes = subscribeService.lambdaQuery().eq(RUserSubscribe::getUserId, userId).list().stream().map(RUserSubscribe::getParamId).collect(Collectors.toSet());
        for (BParam authedParam : authedParams) {
            Long id = authedParam.getId();
            if (userSubscribes.contains(id)) {
                authedParam.setIsSubscribed(true);
            } else {
                authedParam.setIsSubscribed(false);
            }
        }
        Comparator<BParam> bySub = Comparator.comparing(BParam::getIsSubscribed, Comparator.reverseOrder());
        Comparator<BParam> byCode = Comparator.comparing(BParam::getParaCode);
        Collections.sort(authedParams, bySub.thenComparing(byCode));
        Map<Long, List<BParam>> satelliteIdBParamsMap = authedParams.stream().collect(Collectors.groupingBy(BParam::getSatelliteId));
        Map<Long, List<BPackage>> satIdBPkgsMap = this.packageService.list().stream().collect(Collectors.groupingBy(BPackage::getSatelliteId));

        /* 生成 key-卫星id value-key为包名称，value-为包中包含的所有遥测参数 的Map */
        Map<Long, Map<String, List<BParam>>> result = new HashMap<>();
        satelliteIdBParamsMap.forEach((satId, bParams) -> {
            List<BPackage> packages = satIdBPkgsMap.get(satId);
            Map<String, BPackage> pkgCodeBPkgMap = packages.stream().collect(Collectors.toMap(BPackage::getPkgCode, e -> e));

            Map<String, List<BParam>> pkgNameBParamsMap = bParams.stream().collect(Collectors.groupingBy(e -> {
                String pkgCode = e.getParaCode().substring(0, 2);
                BPackage bPackage = pkgCodeBPkgMap.get(pkgCode);
                if (bPackage == null) {
                    e.setPackageName(pkgCode + "_未知包");
                    return pkgCode + "_未知包";
                }
                e.setPackageName(pkgCode + bPackage.getPkgDesc());
                return pkgCode + bPackage.getPkgDesc();
            }));

            /* Map根据遥测包名排序 */
            Map<String, List<BParam>> sortedPkgNameBParamsMap = new LinkedHashMap<>();
            pkgNameBParamsMap.entrySet().stream().sorted(
                    Map.Entry.comparingByKey())
                    .forEachOrdered(e -> sortedPkgNameBParamsMap.put(e.getKey(), e.getValue()));

            result.put(satId, sortedPkgNameBParamsMap);
        });

        return CommonResponse.success(ZipUtil.gzip(JacksonUtil.toJsonString(result), StandardCharsets.UTF_8.displayName()));
    }

    /**
     * 查询用户拥有权限的参数id
     */
    @PostMapping(value = "/queryAuthedParamIdByUserId")
    public CommonResponse<?> queryAuthedParamIdByUserId(Long userId) {
        Set<Long> userParamIds = userParamPermissionService.lambdaQuery().eq(RUserParamPermission::getUserId, userId).list()
                .stream().map(RUserParamPermission::getParamId).collect(Collectors.toSet());
        return CommonResponse.success(userParamIds);
    }

    /**
     * 根据角色名称查询角色用户
     *
     * @param roleName 角色名称
     */
    @PostMapping(value = "/getUsersByRoleName")
    public CommonResponse<?> getUsersByRoleName(String roleName) {
        /* 根据角色名称查询角色 */
        List<SRole> roles = roleService.lambdaQuery().eq(SRole::getRoleName, roleName).list();
        if (CollectionUtil.isEmpty(roles)) {
            return CommonResponse.error("不存在名为" + roleName + "的角色！");
        }
        /* 根据角色查询角色用户 */
        SRole role = roles.get(0);
        Set<Long> roleUserIds = userRoleService.lambdaQuery().eq(RUserRole::getRoleId, role.getId()).list()
                .stream().map(RUserRole::getUserId).collect(Collectors.toSet());
        /* 查询角色用户 */
        List<SUser> users = userService.lambdaQuery().in(SUser::getId, roleUserIds).list();
        return CommonResponse.success(users);
    }

    /**
     * 权限申请,支持批量新增
     */
    @RequestMapping("/userapplication")
    public CommonResponse userapplication(String applicationStr, HttpServletRequest request) {
        Long userId = AuthUtil.getUserInfo(request).getId();
        List<RUserApplication> applications = JacksonUtil.jsonToList(applicationStr, RUserApplication.class);
        for (RUserApplication application : applications) {
            RUserApplication userApplication = new RUserApplication();
            userApplication.setUserId(userId);
            userApplication.setSatelliteId(application.getSatelliteId());
            userApplication.setRoleIds(application.getRoleIds());
            userApplication.setPermissionIds(application.getPermissionIds());
            userApplication.setApplicationDesc(application.getApplicationDesc());
            userApplication.setStatus(1);
            userApplicationService.saveOrUpdate(userApplication);
        }

        return CommonResponse.success("提交成功,等待管理员审核");
    }

    //管理员审批用户申请
    @RequestMapping("/reviewApplication")
    public CommonResponse reviewApplication(String ids, HttpServletRequest request, String desc, Integer status) {
        String[] applicationIds = ids.split(",");
        Long[] applicationIdConvert = (Long[]) ConvertUtils.convert(applicationIds, Long.class);
        List<Long> applicationIdList = Arrays.asList(applicationIdConvert);
        List<RUserApplication> applications = userApplicationService.lambdaQuery().in(RUserApplication::getId, applicationIdList).list();
        applications.forEach(application -> {
            application.setExamineTime(LocalDateTime.now());
            application.setExamineDesc(desc);
            application.setStatus(status);
            application.setExamineUserId(AuthUtil.getUserInfo(request).getId());
            //管理员通过,保存用户数据
            if (2 == status) {
                //保存用户申请数据
                List<RUserSatellite> userSatellites = userSatelliteService.lambdaQuery().eq(RUserSatellite::getUserId, application.getUserId()).eq(RUserSatellite::getSatelliteId, application.getSatelliteId()).list();
                if (0 == userSatellites.size()) {
                    RUserSatellite userSatellite = new RUserSatellite();
                    userSatellite.setUserId(application.getUserId());
                    userSatellite.setSatelliteId(application.getSatelliteId());
                    userSatellite.setIsSatelliteInfoReminder(true);
                    userSatellite.setIsParamErrorAlarm(true);
                    userSatelliteService.save(userSatellite);
                }
                //保存用户-角色列表
                String[] roleIdStr = application.getRoleIds().split(",");
                String[] permissionIdStr = application.getPermissionIds().split(",");
                Long[] convert = (Long[]) ConvertUtils.convert(roleIdStr, Long.class);
                Long[] convert1 = (Long[]) ConvertUtils.convert(permissionIdStr, Long.class);
                List<Long> roleIds = Arrays.asList(convert);
                List<Long> permissionIds = Arrays.asList(convert1);
                roleIds.forEach(roleId -> {
                    List<RUserRole> userRoleList = userRoleService.lambdaQuery().eq(RUserRole::getUserId, application.getUserId()).eq(RUserRole::getRoleId, roleId).eq(RUserRole::getSatelliteId, application.getSatelliteId()).list();
                    if (0 == userRoleList.size()) {
                        RUserRole userRole = new RUserRole();
                        userRole.setRoleId(roleId);
                        userRole.setUserId(application.getUserId());
                        userRole.setSatelliteId(application.getSatelliteId());
                        userRoleService.save(userRole);
                    }
                    //保存角色-权限列表
                    permissionIds.forEach(permissionId -> {
                        List<RRolePermission> rolePermissionList = rolePermissionService.lambdaQuery().eq(RRolePermission::getRoleId, roleId).eq(RRolePermission::getPermissionId, permissionId).list();
                        if (0 == rolePermissionList.size()) {
                            RRolePermission rolePermission = new RRolePermission();
                            rolePermission.setRoleId(roleId);
                            rolePermission.setPermissionId(permissionId);
                            rolePermission.setStatus(true);
                            rolePermissionService.save(rolePermission);
                        }
                    });
                });
            }
        });
        userApplicationService.lambdaUpdate().in(RUserApplication::getId, applicationIdList).remove();
        userApplicationService.saveBatch(applications);
        return CommonResponse.success("success");
    }

    /**
     * 显示未审批的申请列表
     */
    @RequestMapping("/unReviewApplications")
    public CommonResponse<List<RUserApplication>> unReviewApplications() {
        List<RUserApplication> applications = userApplicationService.lambdaQuery().isNull(RUserApplication::getExamineTime).orderByDesc(RUserApplication::getInsertTime).list();
        return CommonResponse.success(applications);
    }
    
    /**
     * 排布任务提醒
     */
    @RequestMapping("/taskRemind")
    public CommonResponse<Object> taskRemind(@RequestParam Long satId,@RequestParam String satName) {
        SRole role = roleService.lambdaQuery().eq(SRole::getRoleName, "运管人员").one();
        if(null == role) {
          return  CommonResponse.error("未找到运管人员角色");
        }
        List<SUser> userList = userService.getUser(role.getId());
        if(CollectionUtil.isEmpty(userList)) {
            return  CommonResponse.error("未配置运管人员");
        }
        DingTalkMessage msg = new DingTalkMessage(satId, satName, "已无圈次任务，请注意添加",
            DingTalkLogEnum.TASK_REMIND.getValue());
        List<String> mList = new ArrayList<>();
        for (SUser sUser : userList) {
            if(!StringUtils.isEmpty(sUser.getMobile()) ) {
                mList.add(sUser.getMobile());
            }
        }
        if(CollectionUtil.isNotEmpty(mList)) {
            msg.setMobileList(mList);
        }
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(msg.getSatelliteId())), msg);
        return CommonResponse.success();
    }
}
