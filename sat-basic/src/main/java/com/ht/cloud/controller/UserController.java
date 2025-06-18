package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.crypto.digest.BCrypt;
import cn.hutool.http.HttpUtil;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.*;
import com.ht.cloud.model.bo.sys.LogoConfigDto;
import com.ht.cloud.model.bo.user.UserCacheInfo;
import com.ht.cloud.model.bo.user.UserCachePackage;
import com.ht.cloud.model.bo.user.UserCacheParam;
import com.ht.cloud.model.bo.user.UserCacheSatellite;
import com.ht.cloud.model.dto.user.*;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.*;
import com.ht.cloud.model.vo.DepartmentInfoVO;
import com.ht.cloud.model.vo.RouterVO;
import com.ht.cloud.model.vo.SelectVO;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.view.RedirectView;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@RestController
@RequestMapping("/user")
@RefreshScope
public class UserController {
    @Autowired
    private ISUserService userService;
    @Autowired
    private ISMenuService menuService;
    @Autowired
    private IDEnumerateService enumerateService;
    @Autowired
    private IRRoleService roleService;
    @Autowired
    private IRUserRoleService userRoleService;
    @Autowired
    private IRUserPermissionService userPermissionService;
    @Autowired
    private IRRoleParamService roleParamService;
    @Autowired
    private IRRoleResourceService roleResourceService;
    @Autowired
    private IBConstellationService constellationService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IRUserSubscribeService userSubscribeService;
    @Autowired
    private ISRoleTemplateService roleTemplateService;
    @Autowired
    private IRUserMessageService userMessageService;
    @Autowired
    private IRUserSubscribeMessageService userSubscribeMessageService;
    @Autowired
    private IRUserSubscribeGroupService userSubscribeGroupService;
    @Autowired
    private IRUserSatelliteService userSatelliteService;
    @Autowired
    private IRedisService redisService;
    @Autowired
    private RocketMQService rocketMQService;
    @Autowired
    private ISMenuResourceService menuResourceService;
    @Autowired
    private IBPermissionApplicationService permissionApplicationService;
    @Autowired
    private IRPermissionApplicationDetailService permissionApplicationDetailService;
    @Autowired
    private ISReleaseLogService releaseLogService;
    @Autowired
    private ISSmsCodeLogService smsCodeLogService;

    /**
     * 登录
     */
    @RequestMapping("/login")
    public CommonResponse<Map<String, String>> login(@RequestBody SUser user, HttpServletRequest request) {
        /* 入参校验 */
        String username = user.getUsername();
        String password = user.getPassword();
        if (ObjectUtil.isNull(username)) {
            return CommonResponse.error("账号不能为空！");
        }
        if (ObjectUtil.isNull(password)) {
            return CommonResponse.error("账户密码为空！");
        }
        /* 获取用户列表 */
        List<SUser> userList = this.userService
                .lambdaQuery()
                .eq(SUser::getUsername, username)
                .isNotNull(SUser::getPassword)
                .list();
        /* 判断用户是否存在与用户状态 */
        if (CollectionUtil.isEmpty(userList)) {
            return CommonResponse.error("账户不存在！");
        }
        user = userList.get(0);
        switch (user.getStatus()) {
            case ENABLED:
                // do nothing
                break;
            default:
                return CommonResponse.error("账户禁止登录！");
        }
        UserLoginLimit loginLimit = JacksonUtil.parseObject(enumerateService.getValue("LOGIN_LIMIT_CFG"), UserLoginLimit.class);
        String userLock = String.format(RedisGlobalConstant.STRING_SMC_USER_MOBILE_LOCK, user.getUsername());
        Object lockObject = redisService.get(userLock);
        UserLoginLimit curLoginLimit = new UserLoginLimit(0, loginLimit.getWaitMinute());
        if (ObjectUtil.isNotNull(lockObject)) {
            curLoginLimit = JacksonUtil.parseObject(lockObject.toString(), UserLoginLimit.class);
        }
        LocalDateTime now = LocalDateTime.now();
        if (ObjectUtil.isNotNull(curLoginLimit.getWaitTime())
                && now.isBefore(curLoginLimit.getWaitTime())) {
            return CommonResponse.error(String.format("手机号被锁定，请于【%s】之后登录，当前时间 %s", LocalDateTimeUtil.formatNormal(curLoginLimit.getWaitTime())
                    , LocalDateTimeUtil.formatNormal(now)));
        }
        /* 校验用户密码 */
        boolean isValid = BCrypt.checkpw(password, user.getPassword());
        if (!isValid) {
            curLoginLimit.setErrorSize(curLoginLimit.getErrorSize() + 1);
            if (curLoginLimit.getErrorSize() >= loginLimit.getErrorSize()) {
                curLoginLimit.setWaitTime(now.plusMinutes(loginLimit.getWaitMinute()));
            }
            redisService.set(userLock, JacksonUtil.toJsonString(curLoginLimit), 60L * curLoginLimit.getWaitMinute());
            return CommonResponse.error("用户密码错误!");
        } else {
            // 成功，清除校验
            redisService.del(userLock);
        }
        /* 记录用户登录日志 */
        Long userId = user.getId();
        UserLogInfoBO logInfo = new UserLogInfoBO(userId, "登录系统--" + ServletUtil.getClientIP(request, (String) null));
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USER_LOGIN, logInfo, userId, null, userId);
        rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        /* 清空session用户密码 */
        user.setPassword("");
        /* 用户登录 */
        StpUtil.login(userId);
        /* 更新session */
        SaSession session = StpUtil.getSessionByLoginId(userId, true);
        session.set("userInfo", user);
        /* 获取用户权限 */
        this.refreshPermission(userId);
        /* 更新登录时间 */
        userService.lambdaUpdate().eq(SUser::getId, userId).set(SUser::getLastLoginTime, LocalDateTime.now()).update();
        /* 获取当前登录用户Token，并返还给前端 */
        Map<String, String> tokenMap = new HashMap<>();
        tokenMap.put("token", StpUtil.getTokenInfo().getTokenValue());
//        asyncPushReleaseLog(userId);
        return CommonResponse.success(tokenMap);
    }


    /**
     * 登录
     */
    @RequestMapping("/loginByMobile")
    public CommonResponse<Map<String, String>> loginByMobile(@RequestBody UserLoginBO userLogin, HttpServletRequest request) {
        String mobile = userLogin.getMobile();
        if (!RegexUtil.isMobile(mobile)) {
            return CommonResponse.error("手机号码格式错误");
        }
        String checkCode = String.format(RedisGlobalConstant.STRING_SMC_USER_MOBILE_LOGIN, mobile);
        Object cacheCode = redisService.get(checkCode);
        if (ObjectUtil.isNull(cacheCode)) {
            return CommonResponse.error("验证码已失效，请重新发送");
        }

        UserLoginLimit loginLimit = JacksonUtil.parseObject(enumerateService.getValue("LOGIN_LIMIT_CFG"), UserLoginLimit.class);
        String userLock = String.format(RedisGlobalConstant.STRING_SMC_USER_MOBILE_LOCK, mobile);
        Object lockObject = redisService.get(userLock);
        UserLoginLimit curLoginLimit = new UserLoginLimit(0, loginLimit.getWaitMinute());
        if (ObjectUtil.isNotNull(lockObject)) {
            curLoginLimit = JacksonUtil.parseObject(lockObject.toString(), UserLoginLimit.class);
        }
        LocalDateTime now = LocalDateTime.now();
        if (ObjectUtil.isNotNull(curLoginLimit.getWaitTime())
                && now.isBefore(curLoginLimit.getWaitTime())) {
            return CommonResponse.error(String.format("手机号被锁定，请于【%s】之后登录，当前时间 %s", LocalDateTimeUtil.formatNormal(curLoginLimit.getWaitTime())
                    , LocalDateTimeUtil.formatNormal(now)));
        }

        /* 校验用户密码 */
        boolean isValid = userLogin.getSmsCode().equals(cacheCode.toString());
        if (!isValid) {
            curLoginLimit.setErrorSize(curLoginLimit.getErrorSize() + 1);
            if (curLoginLimit.getErrorSize() >= loginLimit.getErrorSize()) {
                curLoginLimit.setWaitTime(now.plusMinutes(loginLimit.getWaitMinute()));
            }
            redisService.set(userLock, JacksonUtil.toJsonString(curLoginLimit), 60L * curLoginLimit.getWaitMinute());
            return CommonResponse.error("验证码错误，请确认!");
        } else {
            // 成功，清除校验
            redisService.del(userLock);
            redisService.del(checkCode);
        }

        /* 再次获取用户，并校验 */
        SUser user = this.userService
                .lambdaQuery()
                .eq(SUser::getMobile, mobile)
                .isNull(SUser::getPassword)
                .last(SystemGlobalConstant.LAST_ONE)
                .one();
        /* 判断用户是否存在与用户状态 */
        String errorDesc = "该手机号不支持登录！";
        if (ObjectUtil.isEmpty(user)) {
            return CommonResponse.error(errorDesc);
        }
        switch (user.getStatus()) {
            case ENABLED:
                // do nothing
                break;
            default:
                return CommonResponse.error(errorDesc);
        }
        /* 记录用户登录日志 */
        Long userId = user.getId();
        UserLogInfoBO logInfo = new UserLogInfoBO(userId, "登录系统--" + ServletUtil.getClientIP(request, (String) null));
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USER_LOGIN, logInfo, userId, null, userId);
        rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        /* 清空session用户密码 */
        user.setPassword("");
        /* 用户登录 */
        StpUtil.login(userId);
        /* 获取用户权限 */
        this.refreshPermission(userId);
        /* 更新登录时间 */
        userService.lambdaUpdate().eq(SUser::getId, userId).set(SUser::getLastLoginTime, LocalDateTime.now()).update();
        /* 获取当前登录用户Token，并返还给前端 */
        Map<String, String> tokenMap = new HashMap<>();
        tokenMap.put("token", StpUtil.getTokenInfo().getTokenValue());
        asyncPushReleaseLog(userId);
        return CommonResponse.success(tokenMap);
    }

    /**
     * AIT 登录
     *
     * @return
     */
    @GetMapping("/loginByAit")
    public RedirectView loginByAit(@RequestParam(name = "aitToken") String aitToken) {
        String aitAccount = AitUtil.parseJWT(aitToken);
        if (StrUtil.isEmpty(aitAccount)) {
            RedirectView redirectView = new RedirectView(enumerateService.getValue("BACKEND_URL").replace("https:", StrUtil.EMPTY).replace("http:", StrUtil.EMPTY));
            return redirectView;
        }
        String qxAccount = "ait_" + aitAccount;
        /* 再次获取用户，并校验 */
        SUser user = this.userService
                .lambdaQuery()
                .eq(SUser::getUsername, qxAccount)
                .isNull(SUser::getPassword)
                .last(SystemGlobalConstant.LAST_ONE)
                .one();
        if (ObjectUtil.isNull(user)) {
            user = new SUser();
            user.setUsername(qxAccount);
            user.setNickname(aitAccount);
            user.setCreateTime(LocalDateTime.now());
            user.setStatus(UserStatusEnum.ENABLED);
            userService.save(user);
            userRoleService.userAddRole(user, "AIT查询");
        }
        /* 记录用户登录日志 */
        Long userId = user.getId();
        // 保持token一致
        String oldToken = StpUtil.getTokenValueByLoginId(userId);
        if (StrUtil.isEmpty(oldToken)) {
            /* 用户登录 */
            StpUtil.login(userId);
            /* 更新session */
            SaSession session = StpUtil.getSessionByLoginId(userId, true);
            session.set("userInfo", user);
            oldToken = StpUtil.getTokenInfo().getTokenValue();
        } else {
            /* 获取用户权限 */
            this.refreshPermission(userId);
        }
        /* 更新登录时间 */
        userService.lambdaUpdate().eq(SUser::getId, userId).set(SUser::getLastLoginTime, LocalDateTime.now()).update();
        RedirectView redirectView = new RedirectView(ServiceUtil.util.getAitRedirectUrl() + oldToken);
        return redirectView;
    }

    /**
     * 发送验证码
     */
    @PostMapping("/sendSmsCode")
    public CommonResponse<String> sendSmsCode(@RequestParam String mobile) {
        /* 入参校验 */
        if (StrUtil.isEmpty(mobile)) {
            return CommonResponse.error("手机号为空！");
        }
        if (!RegexUtil.isMobile(mobile)) {
            return CommonResponse.error("手机号码格式错误");
        }
        String checkCode = String.format(RedisGlobalConstant.STRING_SMC_USER_MOBILE_LOGIN, mobile);
        if (redisService.hasKey(checkCode)) {
            return CommonResponse.error("验证码已发送至手机，请留意查看！");
        }
        /* 获取用户列表 */
        SUser user = this.userService
                .lambdaQuery()
                .eq(SUser::getMobile, mobile)
                .isNull(SUser::getPassword)
                .last(SystemGlobalConstant.LAST_ONE)
                .one();
        /* 判断用户是否存在与用户状态 */
        String errorDesc = "该手机号不支持发送验证码！";
        if (ObjectUtil.isEmpty(user)) {
            return CommonResponse.error(errorDesc);
        }
        switch (user.getStatus()) {
            case ENABLED:
                // do nothing
                break;
            default:
                return CommonResponse.error(errorDesc);
        }
        // 发送验证码
        List<String> mobileList = new ArrayList<>();
        mobileList.add(mobile);
        String randomCode = String.valueOf((int) ((Math.random() * 9 + 1) * 100000));
        int exTime = 10;
        boolean isSuccess = SmsUtil.sendSms(1, exTime, mobileList, randomCode);
        if (isSuccess) {
            redisService.set(checkCode, randomCode, 60 * exTime);
            smsCodeLogService.saveLog(mobile, randomCode, 1, exTime);
            return CommonResponse.success("验证码已发送至手机，请留意查看！");
        }
        return CommonResponse.error("发送失败，请稍后尝试");
    }


    private void asyncPushReleaseLog(Long userId) {
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            RUserMessage userMessage = userMessageService.lambdaQuery().eq(RUserMessage::getLabel, "系统更新").orderByDesc(RUserMessage::getInsertTime).last("limit 1 offset 0").one();
            if (ObjectUtil.isNotEmpty(userMessage)) {
                RUserSubscribeMessage userSubscribeMessage = userSubscribeMessageService.lambdaQuery().eq(RUserSubscribeMessage::getUserId, userId).eq(RUserSubscribeMessage::getMessageId, userMessage.getId()).isNull(RUserSubscribeMessage::getReadTime).orderByDesc(RUserSubscribeMessage::getInsertTime).last("limit 1 offset 0").one();
                if (ObjectUtil.isNotEmpty(userSubscribeMessage)) {
                    SReleaseLog dbLog = releaseLogService.lambdaQuery().eq(SReleaseLog::getTitle, userMessage.getTitle()).eq(SReleaseLog::getUpdateTime, userMessage.getInsertTime()).orderByDesc(SReleaseLog::getUpdateTime).last("limit 1 offset 0").one();
                    SReleaseLog pushLog = new SReleaseLog();
                    pushLog.setAliasId(String.valueOf(userSubscribeMessage.getId()));
                    pushLog.setReleaseTime(dbLog.getReleaseTime());
                    pushLog.setContent(dbLog.getContent());
                    pushLog.setTitle(dbLog.getTitle());
                    Set<String> targetSet = Stream.of(userId).map(String::valueOf).collect(Collectors.toSet());
                    RUserMessage pushMsg = new RUserMessage();
                    pushMsg.setMsgType(MessageTypeEnum.SYS_VERSION);
                    pushMsg.setMessage(JacksonUtil.toJsonString(pushLog));
                    String pushInfo = JacksonUtil.toJsonString(pushMsg);
                    WebSocketMessage webSocketMessage = new WebSocketMessage(WebSocketPushEnum.RELEASE_LOG, targetSet, pushInfo);
                    ThreadUtil.safeSleep(3000);
                    rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, webSocketMessage);
                }
            }
        });
    }


    @PostMapping(value = "/asyncRefreshPermission")
    public CommonResponse<?> asyncRefreshPermission(Long userId) {
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            refreshPermission(userId);
        });
        return CommonResponse.success();
    }

    /**
     * 刷新用户权限
     */
    @PostMapping(value = "/refreshPermission")
    public CommonResponse<?> refreshPermission(Long userId) {
        SUser user = this.userService.getById(userId);
        if (ObjectUtil.isNull(user)) {
            throw new RuntimeException(String.format("刷新权限的用户[%s]不存在", userId));
        }
        user.setPassword("");
        TimeInterval timeInterval = DateUtil.timer();
        /* 获取用户角色 */
        Set<Long> roleIds = userService.getRoleIds(userId);
        user.setRoleIds(roleIds);
        log.info("获取用户角色 耗时 {} ms", timeInterval.intervalMs());
        timeInterval.restart();

        /* 获取用户拥有权限的卫星 */
        Set<Long> satelliteIds = userService.getSatelliteIds(userId, roleIds);
        user.setSatellites(StrUtil.join(",", satelliteIds));

        log.info("获取用户拥有权限的卫星 耗时 {} ms", timeInterval.intervalMs());
        timeInterval.restart();
        /* 获取用户参数权限 */
        UserCacheInfo cacheInfo = userService.getParamCacheInfo(userId, roleIds);
        cacheInfo.getCacheSatelliteMap().forEach((satId, satCache) -> {
            String redisKey = String.format(RedisGlobalConstant.HASH_SMC_USER_SATELLITE_CACHE, user.getId(), satId);
            redisService.set(redisKey, JacksonUtil.toJsonString(satCache));
        });

        log.info("获取用户参数权限 耗时 {} ms", timeInterval.intervalMs());
        timeInterval.restart();

        /* 获取用户资源 */
        List<SMenuResource> menuResources = userService.getMenuResources(userId);
        user.setMenuResources(menuResources);

        /*设置权限参数*/
        redisService.hSet(RedisGlobalConstant.HASH_SMC_BASIC_USER_RESOURCE_CODE, userId.toString(), menuResources.stream().map(SMenuResource::getResourceCode).collect(Collectors.toSet()).stream().collect(Collectors.toList()));


        log.info("获取用户资源 耗时 {} ms", timeInterval.intervalMs());
        timeInterval.restart();

        /* 获取用户菜单 */
        List<SMenu> menus = userService.getMenus(menuResources);

        log.info("获取用户菜单 耗时 {} ms", timeInterval.intervalMs());
        timeInterval.restart();

        /* 获取用户树 */
        // 获取所有的Menu
        Map<Long, SMenu> idMenuMap = menuService.lambdaQuery()
                .list()
                .stream()
                .collect(Collectors.toMap(SMenu::getId, e -> e));
        List<SMenu> displayMenus = menus.stream()
                .filter(e -> !e.getHidden())
                .collect(Collectors.toList());
        log.info("获取用户树 耗时 {} ms", timeInterval.intervalMs());
        timeInterval.restart();

        List<SMenu> menuTrees = userService.getMenuTrees(displayMenus, idMenuMap);
        user.setMenuTrees(menuTrees);

        log.info("menuTrees 耗时 {} ms", timeInterval.intervalMs());
        timeInterval.restart();

        /* 获取用户路由 */
        List<RouterVO> routers = userService.getRouters(menus, menuResources, idMenuMap);
        user.setRouters(routers);

        log.info("获取用户路由 耗时 {} ms", timeInterval.intervalMs());
        timeInterval.restart();

        /* 更新session */
        SaSession session = StpUtil.getSessionByLoginId(userId, true);
        session.set("userInfo", user);
        log.info("{} refreshPermission ==>> {} ", user.getUsername(), user.getSatellites());
        return CommonResponse.success();
    }


    @PostMapping(value = "/refreshPermissionByRole")
    public CommonResponse<?> refreshPermissionByRole(Long templateId) {
        roleService.getUserIdByTemplateId(templateId).forEach(userId -> {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                refreshPermission(userId);
            });
        });
        return CommonResponse.success();
    }


    @PostMapping(value = "/getUserIdByResource")
    public Set<Long> getUserIdByResource(String resourceCode) {
        return userService.getUserIdByResource(resourceCode);
    }


    /**
     * 注册用户
     */
    @SaCheckPermission(value = "关闭")
    @PostMapping(value = "/register")
    public CommonResponse<?> register(@Valid @RequestBody RegUserDTO dto) {
        List<SUser> userList = userService.lambdaQuery().eq(SUser::getUsername, dto.getUsername()).or(item -> item.eq(SUser::getMobile, dto.getMobile())).list();
        if (CollectionUtil.isNotEmpty(userList)) {
            return CommonResponse.error("用户" + dto.getUsername() + ",手机号：" + dto.getMobile() + "已存在");
        }
        SUser user = new SUser();
        BeanUtil.copyProperties(dto, user);
        user.setPassword(new BCryptPasswordEncoder().encode(user.getPassword()));
        user.setCreateTime(LocalDateTime.now());
        user.setStatus(UserStatusEnum.REVIEWING);
        userService.save(user);
        return CommonResponse.success();
    }


    @PostMapping(value = "/remove")
    @SaCheckPermission(value = "satelliteManagement:display")
    public CommonResponse<?> remove(@RequestParam("userId") Long userId) {
        SUser user = userService.getById(userId);
        if (ObjectUtil.isEmpty(user)) {
            return CommonResponse.error("userId错误");
        }
        StpUtil.logout(userId);
        userRoleService.lambdaUpdate().eq(RUserRole::getUserId, userId).remove();
        userPermissionService.lambdaUpdate().eq(RUserPermission::getUserId, userId).remove();
        userService.lambdaUpdate().eq(SUser::getId, userId).remove();
        userSubscribeMessageService.lambdaUpdate().eq(RUserSubscribeMessage::getUserId, userId).remove();
        userSubscribeGroupService.lambdaUpdate().eq(RUserSubscribeGroup::getUserId, userId).remove();
        userSatelliteService.lambdaUpdate().eq(RUserSatellite::getUserId, userId).remove();
        List<BPermissionApplication> permissionApplicationList = permissionApplicationService.lambdaQuery().select(BPermissionApplication::getId).eq(BPermissionApplication::getApplyUserId, userId).list();
        if (CollectionUtil.isNotEmpty(permissionApplicationList)) {
            List<Long> removePerIds = permissionApplicationList.stream().map(item -> item.getId()).collect(Collectors.toList());
            permissionApplicationService.lambdaUpdate().in(BPermissionApplication::getId, removePerIds).remove();
            permissionApplicationDetailService.lambdaUpdate().in(RPermissionApplicationDetail::getPermissionApplicationId, removePerIds).remove();
        }
        return CommonResponse.success();
    }

    /**
     * 用户登出
     */
    @PostMapping(value = "/logout")
    public CommonResponse<?> logout() {
        StpUtil.logout();
        return CommonResponse.success();
    }

    /**
     * 强制注销用户
     */
    @PostMapping(value = "/userLogout")
    public CommonResponse<?> userLogout(@RequestParam("userId") Long userId) {
        SUser user = userService.getById(userId);
        if (ObjectUtil.isEmpty(user)) {
            return CommonResponse.error("ID错误");
        }
        StpUtil.logout(userId);
        return CommonResponse.success();
    }

    /**
     * 获取当前登录用户的信息
     */
    @PostMapping(value = "/getUserInfo")
    public SUser getUserInfo(@RequestParam("token") String token) {
        Object loginId = StpUtil.getLoginIdByToken(token);
        return ExtendedStpUtil.getUserInfo(loginId);
    }

    /**
     * 获取当前登录用户的信息
     */
    @PostMapping(value = "/getUserDetail")
    public CommonResponse<SUser> getUserDetail(HttpServletRequest request) {
        String token = ExtendedStpUtil.getToken(request);
        return CommonResponse.success(getUserInfo(token));
    }

    @RequestMapping("/getPlatToken")
    public CommonResponse<Object> getPlatToken(HttpServletRequest request) {
        // DEnumerate reqEnumCfg = enumerateService.lambdaQuery().eq(DEnumerate::getLabel, "PLAT_TOKEN_REQ_URL").one();
        // if (ObjectUtil.isEmpty(reqEnumCfg)) {
        //     return CommonResponse.error("数据平台配置错误");
        // }
        // // 数据平台内置签名
        // String sign = "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9.eyJ1c2VyX25hbWUiOiJ0ZXN0Iiwic2NvcGUiOlsiYWxsIl0sImlkIjoxLCJleHAiOjE2NDY5NjY0NTksImF1dGhvcml0aWVzIjpbIjEiXSwianRpIjoiMzVkYThhMjYtMDE4OC00NzI1LThmMjctMWU0NWZkOGY0MzY2IiwiY2xpZW50X2lkIjoic2F0LW1hbmFnZXIifQ.X1wLwOCMIXNT3Fivi8oUWbQRF0IL3fsYH";
        // SUser user = this.getUserInfo(ExtendedStpUtil.getToken(request));
        // Map<String, Object> userInfo = new HashMap<>();
        // userInfo.put("username", user.getUsername());
        // userInfo.put("isAdmin", roleService.isAdmin(user.getId()));
        // userInfo.put("nickName", user.getUsername());
        //
        // Map<String, Object> paramMap = new HashMap<>();
        // paramMap.put("userInfo", JacksonUtil.toJsonString(userInfo));
        // paramMap.put("sign", sign);
        // paramMap.put("grant_type", "other_platfrom");
        // paramMap.put("client_id", "sat_manager");
        // paramMap.put("client_secret", "sat_secret");
        // try {
        //     String reqRet = HttpUtil.post(reqEnumCfg.getValue(), paramMap);
        //     JSONObject jsonObj = JSONObject.parseObject(reqRet);
        //     return CommonResponse.success(jsonObj.getJSONObject("info").getString("token"));
        // } catch (Exception e) {
        //     log.error(e.getMessage(), e);
        // }
        return CommonResponse.error("数据平台TOKEN获取失败，请稍后再试..");
    }

    /**
     * 查询当前登录用户的信息
     *
     * @param request 请求
     * @return 用户信息
     */
    @GetMapping("/getUserInfos")
    public CommonResponse<Object> getUserInfos(HttpServletRequest request) {
        /* 获取当前用户 */
        Long userId = this.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        SUser curUser = userService.lambdaQuery().select(SUser::getId, SUser::getNickname, SUser::getUsername).eq(SUser::getId, userId).one();
        Set<Long> userRoleParamSet = roleParamService.getAssignInfoByUserId(userId, true, null).stream().map(item -> Long.parseLong(item.substring(3))).collect(Collectors.toSet());
        userPermissionService.lambdaQuery().eq(RUserPermission::getUserId, userId).eq(RUserPermission::getType, UserPermissionTypeEnum.SATELLITE).list()
                .forEach(item -> {
                    if (UserPermissionModifyTypeEnum.ADD.equals(item.getModifyType())) {
                        userRoleParamSet.add(item.getSatelliteId());
                    } else {
                        userRoleParamSet.remove(item.getSatelliteId());
                    }
                });
        if (CollectionUtil.isNotEmpty(userRoleParamSet)) {
            curUser.setSatellites(String.join(",", userRoleParamSet.stream().map(item -> item.toString()).collect(Collectors.toList())));
        }
        return CommonResponse.success(curUser);
    }


    /**
     * 获取当前登录用户的菜单列表
     *
     * @param request
     * @return
     */
    @GetMapping("/getAuthMenuList")
    public CommonResponse<Object> getAuthMenuList(HttpServletRequest request) {
        /* 获取当前用户 */
        Long userId = this.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        SaSession session = StpUtil.getSessionByLoginId(userId, true);
        return CommonResponse.success(((SUser) session.get("userInfo")).getMenuTrees());
    }

    /**
     * 获取所有用户列表
     */
    @SaCheckPermission(value = {"satelliteManagement:display", "insManagement:display"})
    @PostMapping(value = "/getUserListByPage")
    public CommonResponse<Page<SUser>> getUserListByPage(@RequestBody QueryUserDTO query) {
        if (CollectionUtil.isEmpty(query.getRoleIds())) {
            query.setRoleIds(null);
        }
        Page<SUser> retPage = userService.listPage(query);
        List<SUser> userList = retPage.getRecords();
        if (CollectionUtil.isEmpty(userList)) {
            return CommonResponse.success(retPage);
        }
        List<Long> userIds = userList.stream().map(item -> item.getId()).collect(Collectors.toList());
        Map<Long, List<RUserPermission>> userPerMap = userPermissionService.getAssignInfoByUserId(userIds, UserPermissionTypeEnum.SATELLITE, null).stream().collect(Collectors.groupingBy(RUserPermission::getUserId));
        // 设置在线状态
        userList.forEach(user -> {
            try{
                if (ObjectUtil.isNotEmpty(user.getLastLoginTime())
                        && ObjectUtil.isNotEmpty(StpUtil.getSessionByLoginId(user.getId(), false))) {
                    user.setOnLine(true);
                }
            } catch (Exception e) {
            }

            List<RUserPermission> userPerList = userPerMap.get(user.getId());
            if (CollectionUtil.isNotEmpty(userPerList)) {
                Set<Long> satIds = new HashSet<>();
                if (StrUtil.isNotBlank(user.getSatellites())) {
                    satIds.addAll(Arrays.asList(user.getSatellites().split(",")).stream().map(item -> Long.valueOf(item)).collect(Collectors.toList()));
                }
                // 自定义添加卫星
                userPerList.stream().forEach(item -> {
                    if (UserPermissionModifyTypeEnum.ADD.equals(item.getModifyType())) {
                        satIds.add(item.getSatelliteId());
                    } else {
                        satIds.remove(item.getSatelliteId());
                    }
                });
                user.setSatellites(StrUtil.join(",", satIds));
            }
        });
        userList.sort(Comparator.comparing(SUser::isOnLine).reversed().thenComparing(SUser::getUsername));
        return CommonResponse.success(retPage);
    }

    /**
     * 通过手机号获取部门信息
     */
    @SaCheckPermission(value = "satelliteManagement:display")
    @GetMapping(value = "/getUserDepartmentInfo")
    public CommonResponse<DepartmentInfoVO> getUserDepartmentInfo(@RequestParam(name = "mobile") String mobile) {
        // 通过钉钉API用手机号获取到部门的信息
        return CommonResponse.success(DingDingUtil.dingUtil.getDingDingUserInfo(mobile));
    }

    /**
     * 获取用户来源列表
     */
    @SaCheckPermission(value = "satelliteManagement:display")
    @GetMapping(value = "/getUserSourceList")
    public CommonResponse<List<SelectVO>> getUserSourceList() {
        List<SelectVO> ret = new ArrayList<>();
        List<String> srcList = userService.getUserSourceList();
        if (CollectionUtil.isNotEmpty(srcList)) {
            srcList.stream().filter(item -> StrUtil.isNotBlank(item)).forEach(item -> {
                ret.add(new SelectVO(item, item));
            });
        }
        return CommonResponse.success(ret);
    }

    /**
     * 创建或更新用户
     */
    @PostMapping(value = "/saveOrUpdate")
    @SaCheckPermission(value = "satelliteManagement:display")
    public CommonResponse<Object> saveOrUpdate(HttpServletRequest request, @Valid @RequestBody UserDTO operUser) {
        /* 判断是否为新建用户 */
        Long userId = operUser.getId();
        SUser user = new SUser();
        if (ObjectUtil.isEmpty(userId)) { // 新建用户
            if (CollectionUtil.isNotEmpty(userService.lambdaQuery().eq(SUser::getUsername, operUser.getUsername()).or(item -> item.eq(SUser::getMobile, operUser.getMobile())).list())) {
                return CommonResponse.error("用户名已存在");
            }
            BeanUtil.copyProperties(operUser, user);
            user.setCreateTime(LocalDateTime.now());
            user.setStatus(UserStatusEnum.ENABLED);
            userService.save(user);
        } else {
            user = userService.getById(userId);
            if (ObjectUtil.isEmpty(user)) {
                return CommonResponse.error("ID错误");
            }
            BeanUtil.copyProperties(operUser, user, "username");
            this.userService.updateById(user);
        }
        /* 推送至日志MQ */
        Long operUserId = this.getUserInfo(ExtendedStpUtil.getToken(request)).getId();// 获取此时操作的用户ID
        UserLogInfoBO logInfo = new UserLogInfoBO(user.getId(), user.getNickname(), LocalDateTime.now(), "信息创建成功");
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USER_MANAGE, logInfo, user.getId(), null, operUserId);
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.CONSUMER_SERVICE_LOG_MSG_GROUP, log);
        return CommonResponse.success(user.getId());
    }

    /**
     * 排布任务提醒
     */
    @RequestMapping("/taskRemind")
    @SaCheckPermission(value = "satelliteManagement:display")
    public CommonResponse<Object> taskRemind(@RequestParam Long satId, @RequestParam String satName) {
        SRoleTemplate roleTemplate = roleTemplateService.lambdaQuery().eq(SRoleTemplate::getName, "运管专员").one();
        if (ObjectUtil.isNotEmpty(roleTemplate)) {
            Set<Long> userIds = roleService.getUserIdByTemplateId(roleTemplate.getId());
            List<String> userList = userService.lambdaQuery().in(SUser::getId, userIds).list().stream().filter(item -> StrUtil.isNotBlank(item.getMobile())).map(item -> item.getMobile()).collect(Collectors.toList());
            DingTalkMessage msg = new DingTalkMessage(satId, satName, "已无圈次任务，请注意添加",
                    DingTalkLogEnum.TASK_REMIND.getValue());
            if (CollectionUtil.isNotEmpty(userList)) {
                msg.setMobileList(userList);
            }
            ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(msg.getSatelliteId())), msg);
        }
        return CommonResponse.success();
    }

    /**
     * 修改用户状态
     *
     * @param userDto
     * @param request
     * @return
     */
    @RequestMapping("/changeUserStatus")
    @SaCheckPermission(value = "satelliteManagement:display")
    public CommonResponse<?> changeUserStatus(@Valid @RequestBody UserStatusDTO userDto, HttpServletRequest request) {
        SUser user = userService.getById(userDto.getUserId());
        if (ObjectUtil.isEmpty(user)) {
            return CommonResponse.error("ID错误");
        }
        boolean isUpdateSuccess = userService.lambdaUpdate().eq(SUser::getId, userDto.getUserId()).ne(SUser::getStatus, userDto.getStatus()).set(SUser::getStatus, userDto.getStatus()).update();
        if (isUpdateSuccess) {
            SUser operUser = this.getUserInfo(ExtendedStpUtil.getToken(request));
            UserLogInfoBO logInfo = new UserLogInfoBO(userDto.getUserId(), user.getNickname(), LocalDateTime.now(), "用户状态更改为==》" + userDto.getStatus().getDesc());
            SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USER_MANAGE, logInfo, user.getId(), null, operUser.getId());
            ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.CONSUMER_SERVICE_LOG_MSG_GROUP, log);
            if (!UserStatusEnum.ENABLED.equals(userDto.getStatus())) {
                StpUtil.logout(userDto.getUserId());
            }
            if (UserStatusEnum.ENABLED.equals(userDto.getStatus())
                    && UserStatusEnum.REVIEWING.equals(user.getStatus())) {
                List<BSatellite> satelliteList = satelliteService.lambdaQuery().select(BSatellite::getId).eq(BSatellite::getStatus, true).list();
                List<RUserPermission> addUserPerList = new ArrayList<>();
                satelliteList.forEach(satellite -> {
                    addUserPerList.add(RUserPermission.builder()
                            .userId(user.getId())
                            .type(UserPermissionTypeEnum.SATELLITE)
                            .modifyType(UserPermissionModifyTypeEnum.ADD)
                            .satelliteId(satellite.getId())
                            .typeDesc(satellite.getId()).build());
                    menuResourceService.lambdaQuery().select(SMenuResource::getId).eq(SMenuResource::isRequire, true).list().forEach(menuResource -> {
                        addUserPerList.add(RUserPermission.builder()
                                .userId(user.getId())
                                .type(UserPermissionTypeEnum.RESOURCE)
                                .modifyType(UserPermissionModifyTypeEnum.ADD)
                                .satelliteId(satellite.getId())
                                .typeDesc(menuResource.getId()).build());
                    });
                });
                userPermissionService.saveBatch(addUserPerList);
            }
        }
        return CommonResponse.success();
    }

    /**
     * 为角色分配信息
     *
     * @param assignInfo
     * @return
     */
    @PostMapping(value = "/assignRoles")
    @SaCheckPermission(value = "satelliteManagement:display")
    public CommonResponse<?> assignRoles(@RequestBody UseAssignDTO assignInfo) {
        if (ObjectUtil.isEmpty(userService.getById(assignInfo.getUserId()))) {
            return CommonResponse.error("用户不存在");
        }
        if (CollectionUtil.isNotEmpty(assignInfo.getAddList())) {
            List<RRole> allRoleList = roleService.getRoleList();
            Map<Long, RRole> roleMap = allRoleList.stream().collect(Collectors.toMap(RRole::getId, e -> e));
            List<RUserRole> userRoleList = new ArrayList<>();
            List<String> reqUserRoleList = assignInfo.getAddList().stream().filter(idInfo -> SystemGlobalConstant.SELECT_ID_START.equals(idInfo.substring(0, 1))).collect(Collectors.toList());
            for (String item : reqUserRoleList) {
                String[] idInfo = item.split("_");
                Long satId = Long.parseLong(idInfo[1]), checkRoleId = Long.parseLong(idInfo[2]);
                RRole roleEty = roleMap.get(checkRoleId);
                if (ObjectUtil.isEmpty(roleEty) || !Objects.equals(roleEty.getSatelliteId(), satId)) {
                    return CommonResponse.error("角色ID错误" + item);
                }
                userRoleList.add(RUserRole.builder()
                        .userId(assignInfo.getUserId())
                        .status(UserStatusEnum.ENABLED)
                        .roleId(checkRoleId).build()
                );
            }
            userRoleService.saveBatch(userRoleList);
        }
        if (CollectionUtil.isNotEmpty(assignInfo.getRemoveList())) {
            Set<Long> removeIdSet = new HashSet<>();
            assignInfo.getRemoveList().stream().filter(idInfo -> SystemGlobalConstant.SELECT_ID_START.equals(idInfo.substring(0, 1))).forEach(item -> {
                String[] idInfo = item.split("_");
                removeIdSet.add(Long.parseLong(idInfo[2]));
            });
            userRoleService.lambdaUpdate().eq(RUserRole::getUserId, assignInfo.getUserId()).in(RUserRole::getRoleId, removeIdSet).remove();
        }
        asyncRefreshPermission(assignInfo.getUserId());
        return CommonResponse.success();
    }

    private void checkUserPermission(Set<String> roleResourceSet, UserPermissionTypeEnum type, String itemKey, Set<Long> remvoeIdSet, List<RUserPermission> addList, Map<String, RUserPermission> srcMap, Long userId, UserPermissionModifyTypeEnum modifyType) {
        RUserPermission checkPer = srcMap.get(itemKey);
        if (ObjectUtil.isNotEmpty(checkPer) && modifyType.equals(checkPer.getModifyType())) {
            remvoeIdSet.add(checkPer.getId());
        } else if (ObjectUtil.isEmpty(checkPer)) {
            // 添加必须不包含在角色列表里面
            // 移除必须包含在角色列表里面
            if ((UserPermissionModifyTypeEnum.REMOVE.equals(modifyType) && !roleResourceSet.contains(itemKey))
                    || (UserPermissionModifyTypeEnum.ADD.equals(modifyType) && roleResourceSet.contains(itemKey))) {
                String[] idInfo = itemKey.split("_");
                Long dataId = Long.parseLong(idInfo[2]), satId = Long.parseLong(idInfo[1]);
                addList.add(RUserPermission.builder()
                        .userId(userId)
                        .modifyType(UserPermissionModifyTypeEnum.getEnum(3 - modifyType.getType()))
                        .satelliteId(satId)
                        .type(type)
                        .typeDesc(dataId).build());
            }
        }
    }

    /**
     * 用户分配参数
     *
     * @param assignInfo
     * @return
     */
    @PostMapping(value = "/assignParams")
    @SaCheckPermission(value = "satelliteManagement:display")
    public CommonResponse<?> assignParams(@RequestBody UseAssignDTO assignInfo) {
        if (ObjectUtil.isEmpty(userService.getById(assignInfo.getUserId()))) {
            return CommonResponse.error("用户不存在");
        }
        List<RRole> userRoleList = roleService.getRoleAssignInfo(assignInfo.getUserId());
        Set<String> roleParamSet = roleParamService.getAssignByRRoleIds(userRoleList.stream().map(item -> item.getId()).collect(Collectors.toList()));
        Set<Long> remvoeIdSet = new HashSet<>();
        Map<String, RUserPermission> rseMap = userPermissionService.lambdaQuery().eq(RUserPermission::getUserId, assignInfo.getUserId()).in(RUserPermission::getType, Arrays.asList(UserPermissionTypeEnum.PARAM, UserPermissionTypeEnum.CUSTOMIZED_PARAM)).list().stream().collect(Collectors.toMap(k -> String.format(SystemGlobalConstant.SELECT_PARAM_ID_FMT, k.getSatelliteId(), k.getTypeDesc(), UserPermissionTypeEnum.CUSTOMIZED_PARAM.equals(k.getType())), k -> k));
        // 添加
        if (CollectionUtil.isNotEmpty(assignInfo.getAddList())) {
            List<RUserPermission> addList = new ArrayList<>();
            assignInfo.getAddList().stream().filter(idInfo -> SystemGlobalConstant.SELECT_ID_START.equals(idInfo.substring(0, 1))).forEach(item -> {
                // 如果用户存在自定义移除的情况,只需要移除限制数据
                checkUserPermission(roleParamSet, Boolean.valueOf(item.split("_")[3]) ? UserPermissionTypeEnum.CUSTOMIZED_PARAM : UserPermissionTypeEnum.PARAM, item, remvoeIdSet, addList, rseMap, assignInfo.getUserId(), UserPermissionModifyTypeEnum.REMOVE);
            });
            userPermissionService.saveBatch(addList);
        }
        if (CollectionUtil.isNotEmpty(assignInfo.getRemoveList())) {
            List<RUserPermission> addList = new ArrayList<>();
            assignInfo.getRemoveList().stream().filter(idInfo -> SystemGlobalConstant.SELECT_ID_START.equals(idInfo.substring(0, 1))).forEach(item -> {
                // 如果用户存在自定义移除的情况,只需要移除限制数据
                checkUserPermission(roleParamSet, Boolean.valueOf(item.split("_")[3]) ? UserPermissionTypeEnum.CUSTOMIZED_PARAM : UserPermissionTypeEnum.PARAM, item, remvoeIdSet, addList, rseMap, assignInfo.getUserId(), UserPermissionModifyTypeEnum.ADD);
            });
            userPermissionService.saveBatch(addList);
        }
        if (CollectionUtil.isNotEmpty(assignInfo.getSatList())) {
            List<RUserPermission> addList = new ArrayList<>();
            // 获取角色卫星ID
            Set<String> userSatSet = roleParamService.getAssignInfoByUserId(assignInfo.getUserId(), true, null);
            // 卫星添加
            Map<Long, RUserPermission> satMap = userPermissionService.lambdaQuery().eq(RUserPermission::getUserId, assignInfo.getUserId()).eq(RUserPermission::getType, UserPermissionTypeEnum.SATELLITE).list().stream().collect(Collectors.toMap(k -> k.getSatelliteId(), k -> k));
            satMap.forEach((key, item) -> {
                String satKey = SystemGlobalConstant.SAT.concat(item.getSatelliteId().toString());
                switch (item.getModifyType()) {
                    case ADD:
                        userSatSet.add(satKey);
                        break;
                    case REMOVE:
                        userSatSet.remove(satKey);
                        break;
                    default:
                }
            });
            assignInfo.getSatList().forEach(satId -> {
                String satKey = SystemGlobalConstant.SAT.concat(satId.toString());
                // 用户有权限，不做操作
                if (!userSatSet.contains(satKey)) {
                    // 有可能之前的是自定义删除，这种直接移除该数据
                    RUserPermission userPermission =
                            userPermissionService.lambdaQuery().eq(RUserPermission::getUserId, assignInfo.getUserId())
                                    .eq(RUserPermission::getSatelliteId, satId)
                                    .eq(RUserPermission::getType, UserPermissionTypeEnum.SATELLITE)
                                    .eq(RUserPermission::getModifyType, UserPermissionModifyTypeEnum.REMOVE)
                                    .eq(RUserPermission::getTypeDesc, satId).last(SystemGlobalConstant.LAST_ONE).one();
                    if (ObjectUtil.isNotEmpty(userPermission)) {
                        userPermissionService.removeById(userPermission.getId());
//                        userPermissionService.lambdaUpdate().eq(RUserPermission::getUserId,assignInfo.getUserId())
//                                .eq(RUserPermission::getSatelliteId,satId)
//                                .eq(RUserPermission::getModifyType,UserPermissionModifyTypeEnum.REMOVE).remove();
                    } else {
                        addList.add(RUserPermission.builder()
                                .userId(assignInfo.getUserId())
                                .modifyType(UserPermissionModifyTypeEnum.ADD)
                                .satelliteId(satId)
                                .type(UserPermissionTypeEnum.SATELLITE)
                                .typeDesc(satId).build());
                    }
                }
            });
            Set<Long> moveSatId = new HashSet<>();
            userSatSet.forEach(satKey -> {
                Long satId = Long.parseLong(satKey.replaceAll(SystemGlobalConstant.SAT, ""));
                // 存在卫星移除的情况
                if (!assignInfo.getSatList().contains(satId)) {
                    RUserPermission userPermission = satMap.get(satId);
                    // 如果权限是自定义增加的，直接移除当前卫星所有自定义的信息
                    if (ObjectUtil.isEmpty(userPermission) ||
                            (ObjectUtil.isNotEmpty(userPermission) && UserPermissionModifyTypeEnum.ADD.equals(userPermission.getModifyType()))) {
                        moveSatId.add(satId);
                    }
                }
            });
            if (CollectionUtil.isNotEmpty(moveSatId)) {
                // 全部移除掉
                userPermissionService.lambdaUpdate().eq(RUserPermission::getUserId, assignInfo.getUserId()).in(RUserPermission::getSatelliteId, moveSatId).remove();
                List<RRole> moveRoleList = userRoleList.stream().filter(item -> moveSatId.contains(item.getSatelliteId())).collect(Collectors.toList());
                if (CollectionUtil.isNotEmpty(moveRoleList)) {
                    moveRoleList.forEach(roleInfo -> {
                        // 包含移除的卫星ID
                        addList.add(RUserPermission.builder()
                                .userId(assignInfo.getUserId())
                                .modifyType(UserPermissionModifyTypeEnum.REMOVE)
                                .satelliteId(roleInfo.getSatelliteId())
                                .type(UserPermissionTypeEnum.SATELLITE)
                                .typeDesc(roleInfo.getSatelliteId()).build());

                    });
                    Map<Long, RRole> roleMap = moveRoleList.stream().collect(Collectors.toMap(RRole::getId, e -> e));
                    roleResourceService.lambdaQuery().in(RRoleResource::getRoleId, roleMap.keySet()).list().forEach(item -> {
                        addList.add(RUserPermission.builder()
                                .userId(assignInfo.getUserId())
                                .modifyType(UserPermissionModifyTypeEnum.REMOVE)
                                .satelliteId(roleMap.get(item.getRoleId()).getSatelliteId())
                                .type(UserPermissionTypeEnum.RESOURCE)
                                .typeDesc(item.getResourceId()).build());
                    });
                    roleParamService.lambdaQuery().in(RRoleParam::getRoleId, roleMap.keySet()).isNotNull(RRoleParam::getParamId).list().forEach(item -> {
                        addList.add(RUserPermission.builder()
                                .userId(assignInfo.getUserId())
                                .modifyType(UserPermissionModifyTypeEnum.REMOVE)
                                .satelliteId(roleMap.get(item.getRoleId()).getSatelliteId())
                                .type(UserPermissionTypeEnum.PARAM)
                                .typeDesc(item.getParamId()).build());
                    });
                }
            }
            userPermissionService.saveBatch(addList);
        }
        if (CollectionUtil.isNotEmpty(remvoeIdSet)) {
            userPermissionService.lambdaUpdate().eq(RUserPermission::getUserId, assignInfo.getUserId()).in(RUserPermission::getId, remvoeIdSet).remove();
        }
        asyncRefreshPermission(assignInfo.getUserId());
        return CommonResponse.success();
    }


    /**
     * 用户分配资源
     *
     * @param assignInfo
     * @return
     */
    @PostMapping(value = "/assignResource")
    @SaCheckPermission(value = "satelliteManagement:display")
    public CommonResponse<?> assignResource(@RequestBody UseAssignDTO assignInfo) {
        if (ObjectUtil.isEmpty(userService.getById(assignInfo.getUserId()))) {
            return CommonResponse.error("用户不存在");
        }
        List<RRole> userRoleList = roleService.getRoleAssignInfo(assignInfo.getUserId());
        Set<String> roleResourceSet = roleResourceService.getAssignByRRoleIds(userRoleList.stream().map(item -> item.getId()).collect(Collectors.toList()));
        Set<Long> remvoeIdSet = new HashSet<>();
        Map<String, RUserPermission> rseMap = userPermissionService.lambdaQuery().eq(RUserPermission::getUserId, assignInfo.getUserId()).eq(RUserPermission::getType, UserPermissionTypeEnum.RESOURCE).list().stream().collect(Collectors.toMap(k -> String.format(SystemGlobalConstant.SELECT_RESOURCE_ID_FMT, k.getSatelliteId(), k.getTypeDesc()), k -> k));
        // 添加
        if (CollectionUtil.isNotEmpty(assignInfo.getAddList())) {
            List<RUserPermission> addList = new ArrayList<>();
            assignInfo.getAddList().stream().filter(idInfo -> SystemGlobalConstant.SELECT_ID_START.equals(idInfo.substring(0, 1))).forEach(item -> {
                // 如果用户存在自定义移除的情况,只需要移除限制数据
                checkUserPermission(roleResourceSet, UserPermissionTypeEnum.RESOURCE, item, remvoeIdSet, addList, rseMap, assignInfo.getUserId(), UserPermissionModifyTypeEnum.REMOVE);
            });
            userPermissionService.saveBatch(addList);
        }
        if (CollectionUtil.isNotEmpty(assignInfo.getRemoveList())) {
            List<RUserPermission> addList = new ArrayList<>();
            assignInfo.getRemoveList().stream().filter(idInfo -> SystemGlobalConstant.SELECT_ID_START.equals(idInfo.substring(0, 1))).forEach(item -> {
                // 如果用户存在自定义移除的情况,只需要移除限制数据
                checkUserPermission(roleResourceSet, UserPermissionTypeEnum.RESOURCE, item, remvoeIdSet, addList, rseMap, assignInfo.getUserId(), UserPermissionModifyTypeEnum.ADD);
            });
            userPermissionService.saveBatch(addList);
        }
        if (CollectionUtil.isNotEmpty(remvoeIdSet)) {
            userPermissionService.lambdaUpdate().eq(RUserPermission::getUserId, assignInfo.getUserId()).in(RUserPermission::getId, remvoeIdSet).remove();
        }
        asyncRefreshPermission(assignInfo.getUserId());
        return CommonResponse.success();
    }

    @PostMapping(value = "/checkUser")
    public CommonResponse<?> checkUser(@RequestParam("username") String username) {
        return CommonResponse.success(CollectionUtil.isNotEmpty(userService.lambdaQuery().eq(SUser::getUsername, username).list()));
    }

    @PostMapping(value = "/checkMobile")
    public CommonResponse<?> checkMobile(@RequestParam("mobile") String mobile) {
        return CommonResponse.success(CollectionUtil.isNotEmpty(userService.lambdaQuery().eq(SUser::getMobile, mobile).list()));
    }

    /**
     * 查询用户拥有权限的的星座卫星信息
     *
     * @param menuId 可选，若传入，则传入对应页面用户拥有权限的星座卫星信息
     */
    @RequestMapping(value = "/queryAuthedSatelliteGroup")
    public CommonResponse<Map<String, List<BSatellite>>> queryAuthedSatelliteGroup(HttpServletRequest request, Long menuId, boolean queryAis) {
        /* 获取用户拥有权限的卫星 */
        SUser user = getUserDetail(request).getInfo();
        Set<Long> satelliteIds = new HashSet<>();
        if (ObjectUtil.isNull(menuId)) {
            // 若未传入页面信息，则查询用户拥有权限的卫星
            for (String e : Arrays.asList(user.getSatellites().split(","))) {
                satelliteIds.add(Long.parseLong(e));
            }
        } else {
            // 若传入页面信息，则查询对应页面用户拥有权限的卫星
            satelliteIds = user.getMenuResources()
                    .stream()
                    .filter(e -> menuId.equals(e.getMenuId()) && "display".equals(e.getCode()))
                    .map(SMenuResource::getSatelliteId)
                    .collect(Collectors.toSet());
        }

        if (CollectionUtil.isEmpty(satelliteIds)) {
            return CommonResponse.error("用户不存在已授权卫星！");
        }

        /* 获取一个 key-星座id，value-星座名称的Map */
        Map<Long, String> constellationIdConstellationNameMap = constellationService.list()
                .stream()
                .collect(Collectors.toMap(BConstellation::getId, BConstellation::getConstellationName));

        /* 获取用户拥有权限的卫星 */
        List<BSatellite> satellites = this.satelliteService
                .lambdaQuery()
                .in(BSatellite::getId, satelliteIds)
                .isNotNull(queryAis, BSatellite::getAisConfig)
                .orderByAsc(BSatellite::getConstellationId, BSatellite::getSort)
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
     * 获取用户拥有权限的公共遥测包信息和参数信息
     */
    @PostMapping(value = "/queryAuthedComParamGroup")
    @SaCheckPermission(value = "关闭")
    public CommonResponse<?> queryAuthedComParamGroup(HttpServletRequest request, List<Long> satelliteIds) {
        /* 获取用户拥有的参数权限 */
        SUser user = getUserDetail(request).getInfo();
        /* 生成 key-卫星id value-key为包名称，value-为包中包含的所有遥测参数 的Map */
        Map<Long, Map<String, Object>> result = new HashMap<>();
        List<Long> userSatList = StrUtil.split(user.getSatellites(), ",").stream().map(item -> Long.parseLong(item)).collect(Collectors.toList());
        if (CollectionUtil.isEmpty(userSatList)) {
            for (Long satelliteId : satelliteIds) {
                if (!userSatList.contains(satelliteId)) {
                    return CommonResponse.error("用户不存在已授权卫星！" + satelliteId);
                }

            }
        }
        List<SelectVO> retList = new ArrayList<>();
        /* 先去掉非公共包的 */
        List<UserCachePackage> userCachePackageList = new ArrayList<>();
        satelliteIds.forEach(satelliteId -> {
            String redisKey = String.format(RedisGlobalConstant.HASH_SMC_USER_SATELLITE_CACHE, user.getId(), satelliteId);
            Object redisObj = redisService.get(redisKey);
            UserCacheSatellite userCacheSatellite = JacksonUtil.parseObject(redisObj.toString(), UserCacheSatellite.class);
            userCachePackageList.addAll(userCacheSatellite.getCachePackageList());
        });
        String joinSateId = StrUtil.join(",", satelliteIds);
        userCachePackageList.stream().collect(Collectors.groupingBy(UserCachePackage::getPkgCode))
                .values().stream().filter(userCachePackages -> userCachePackages.size() == satelliteIds.size())
                .forEach(userCachePackages -> {
                    /* 去掉非公共参数的 */
                    List<UserCacheParam> userCacheParamList = new ArrayList<>();
                    userCachePackages.forEach(userCachePackage -> {
                        userCacheParamList.addAll(userCachePackage.getCacheParamList());
                    });
                    List<UserCacheParam> userComCacheParams = userCacheParamList.stream().collect(Collectors.groupingBy(UserCacheParam::getParaCode))
                            .values().stream().filter(userCacheParams -> userCachePackages.size() == userCacheParams.size())
                            .findFirst().get();
                    UserCachePackage userCachePackage = userCachePackages.get(0);
                    SelectVO pkgVo = new SelectVO(userCachePackage.getPackageInfo(), userCachePackage.getPkgCode());
                    userComCacheParams.forEach(userCacheParam -> {
                        pkgVo.getChildren().add(new SelectVO(userCacheParam.getParaInfo(), StrUtil.join(joinSateId) + "_" + userCacheParam.getParaCode()));
                    });
                    retList.add(pkgVo);
                });
        return CommonResponse.success(retList);
    }

    /**
     * 获取用户拥有权限的遥测包信息和参数信息
     *
     * @param satelliteId 卫星id
     * @return key-卫星id value-key为包名称，value-为包中包含的所有遥测参数 的Map
     */
    @PostMapping(value = "/queryAuthedParamGroup")
    public CommonResponse<?> queryAuthedParamGroup(HttpServletRequest request, Long satelliteId, @RequestParam(required = false) boolean isQueryGroup, @RequestParam(required = false) boolean showParamIdMapping) {
        /* 获取用户拥有的参数权限 */
        SUser user = getUserDetail(request).getInfo();
        /* 生成 key-卫星id value-key为包名称，value-为包中包含的所有遥测参数 的Map */
        LinkedHashMap<Long, Map<String, Object>> result = new LinkedHashMap<>();
        List<Long> userSatList = StrUtil.split(user.getSatellites(), ",").stream().map(Long::parseLong).collect(Collectors.toList());
        if (CollectionUtil.isEmpty(userSatList)
                || (ObjectUtil.isNotEmpty(satelliteId) && !userSatList.contains(satelliteId))) {
            return CommonResponse.error("用户不存在已授权参数！");
        }
        if (ObjectUtil.isNotEmpty(satelliteId)) {
            userSatList.clear();
            userSatList.add(satelliteId);
        }
        userSatList.forEach(satId -> {
            String redisKey = String.format(RedisGlobalConstant.HASH_SMC_USER_SATELLITE_CACHE, user.getId(), satId);
            Object redisObj = redisService.get(redisKey);
            if (ObjectUtil.isEmpty(redisObj)) {
                return;
            }
            UserCacheSatellite userCacheSatellite = JacksonUtil.parseObject(redisObj.toString(), UserCacheSatellite.class);
            LinkedHashMap<String, Object> sortResultMap = new LinkedHashMap<>();
            List<String> showPackageList = new ArrayList<>();
            Map<Long, String> paramIdMapping = new HashMap<>();

            userCacheSatellite.getCachePackageList().forEach(pkg -> {
                sortResultMap.put(pkg.getPackageInfo(), pkg.getCacheParamList());
                showPackageList.add(pkg.getPackageInfo());
                if (showParamIdMapping) {
                    AtomicInteger count = new AtomicInteger();
                    pkg.getCacheParamList().forEach(param -> {
                        paramIdMapping.put(param.getId(), pkg.getPackageInfo() + "@" + count.incrementAndGet());
                    });
                }
            });
            sortResultMap.put("packages", showPackageList);
            if (showParamIdMapping) {
                sortResultMap.put("paramIdMapping", paramIdMapping);
            }
            result.put(satId, sortResultMap);
        });

        if (isQueryGroup) {
            List<BParam> paramList = userSubscribeService.getUserSubscribeParam(user.getId(), userSatList);
            if (CollectionUtil.isNotEmpty(paramList)) {
                Set<Long> groupId = paramList.stream().map(item -> item.getGroupId()).collect(Collectors.toSet());
                Map<Long, List<BParam>> subscribeParamGroup = paramList.stream().collect(Collectors.groupingBy(BParam::getGroupId));
                userSubscribeGroupService.lambdaQuery().in(RUserSubscribeGroup::getId, groupId).list().forEach(item -> {
                    String packageInfo = UserCachePackage.newCachePackage(BPackage.convertRUserSubscribeGroup(item)).getPackageInfo();
                    ((List<String>) result.get(item.getSatelliteId()).get("packages")).add(packageInfo);
                    List<BParam> subParamList = subscribeParamGroup.get(item.getId());
                    Collections.sort(subParamList, Comparator.comparing(BParam::getParaCode));
                    result.get(item.getSatelliteId()).put(packageInfo, subParamList);
                });

            }
        }
        return CommonResponse.success(result);
    }

    /**
     * 检索卫星下与参数代号和参数名称匹配的参数
     *
     * @param satelliteId
     * @param paramInfo
     * @return
     */
    @PostMapping(value = "/queryAuthedParamInfo")
    public CommonResponse<?> queryAuthedParamInfo(@RequestParam("satelliteId") Long satelliteId,
                                                  @RequestParam("paramInfo") String paramInfo) {
        /* 获取用户拥有的参数权限 */
        SUser user = ExtendedStpUtil.getUserInfo(StpUtil.getLoginId());
        /* 生成 key-卫星id value-key为包名称，value-为包中包含的所有遥测参数 的Map */
        List<UserCacheParam> result = new ArrayList<>();
        List<Long> userSatList = StrUtil.split(user.getSatellites(), ",").stream().map(Long::parseLong).collect(Collectors.toList());
        if (CollectionUtil.isEmpty(userSatList)
                || (ObjectUtil.isNotEmpty(satelliteId) && !userSatList.contains(satelliteId))) {
            return CommonResponse.error("用户不存在已授权参数！");
        }
        TimeInterval timeInterval = cn.hutool.core.date.DateUtil.timer();
        String redisKey = String.format(RedisGlobalConstant.HASH_SMC_USER_SATELLITE_CACHE, user.getId(), satelliteId);
        Object redisObj = redisService.get(redisKey);
        log.info("{} 卫星参数获取耗时==》》》{}", redisKey, timeInterval.intervalMs());
        if (ObjectUtil.isNotEmpty(redisObj)) {
            UserCacheSatellite userCacheSatellite = JacksonUtil.parseObject(redisObj.toString(), UserCacheSatellite.class);
            userCacheSatellite.getCachePackageList().forEach(pkg -> {
                pkg.getCacheParamList().forEach(param -> {
                    if (param.getParaCode().contains(paramInfo) || param.getParaName().contains(paramInfo)) {
                        result.add(param);
                    }
                });
            });
        }
        return CommonResponse.success(result);
    }


    @PostMapping(value = "/getUsersByRoleName")
    @SaCheckPermission(value = {"satelliteManagement:display", "taskManagement:display"})
    public CommonResponse<?> getUsersByRoleName(Long satelliteId, String roleName) {
        /* 查询角色模板 */
        List<SRoleTemplate> roleTemplates = this.roleTemplateService.lambdaQuery()
                .eq(SRoleTemplate::getName, roleName)
                .list();
        if (CollectionUtil.isEmpty(roleTemplates)) {
            return CommonResponse.error(String.format("角色[%s]不存在！", roleName));
        }
        SRoleTemplate roleTemplate = roleTemplates.get(0);

        /* 查询角色模板对应卫星的角色 */
        List<RRole> roles = this.roleService.lambdaQuery()
                .eq(RRole::getTemplateId, roleTemplate.getId())
                .eq(RRole::getSatelliteId, satelliteId)
                .list();
        if (CollectionUtil.isEmpty(roles)) {
            return CommonResponse.error(String.format("id为[%s]的卫星[%s]不存在角色！", satelliteId, roleName));
        }
        RRole role = roles.get(0);
        /* 查询角色用户id */
        Set<Long> userIds = this.userRoleService.lambdaQuery()
                .eq(RUserRole::getRoleId, role.getId())
                .eq(RUserRole::getStatus, UserStatusEnum.ENABLED)
                .list()
                .stream()
                .map(RUserRole::getUserId)
                .collect(Collectors.toSet());
        /* 查询角色用户 */
        List<SUser> users = this.userService.lambdaQuery()
                .select(SUser::getId, SUser::getNickname)
                .in(SUser::getId, userIds)
                .eq(SUser::getStatus, UserStatusEnum.ENABLED)
                .list();
        return CommonResponse.success(users);
    }

    @PostMapping(value = "/getUserIdsByCode")
    public CommonResponse<List<SUser>> getUserIdsByCode(@RequestParam("satelliteId") Long satelliteId,
                                                        @RequestParam("codeList") List<String> codeList) {
        return CommonResponse.success(userService.getUserIdsByCode(codeList, satelliteId));
    }

    @GetMapping(value = "/getAllUser")
    @SaCheckPermission(value = {"satelliteManagement:display", "healthMonitor:display"})
    public CommonResponse<?> getAllUser() {
        Map<Long, String> retMap = userService.lambdaQuery().eq(SUser::getSource, "公司内部").list().stream().collect(Collectors.toMap(SUser::getId, SUser::getNickname));
        return CommonResponse.success(retMap);
    }

    @PostMapping(value = "/getSendDirectlyUser")
    @SaCheckPermission(value = {"satelliteManagement:display", "screen:screen"}, mode = SaMode.OR)
    public CommonResponse<List<SUser>> getSendDirectlyUser(@RequestParam(required = false) Long satelliteId) {
        return CommonResponse.success(userService.getUserIdsByCode(Arrays.asList("sendDirectly"), satelliteId));
    }

    /**
     * 获取用户近2天的消息
     *
     * @param query
     * @return
     */
    @PostMapping(value = "/getUserMessage")
    @SaCheckPermission(value = {"satelliteManagement:display", "screen:screen"}, mode = SaMode.OR)
    public CommonResponse<?> getUserMessage(@Valid @RequestBody QueryUserMessageDTO query) {
        LocalDateTime endTime = LocalDateTime.now(), startTime = endTime.minusDays(1);
        query.setStartTime(startTime);
        query.setEndTime(endTime);
        query.setUserId(StpUtil.getLoginIdAsLong());
        return CommonResponse.success(userSubscribeMessageService.getUserMessage(query));
    }

    @PostMapping(value = "/getUserScreenMessage")
    @SaCheckPermission(value = {"satelliteManagement:display", "screen:screen"}, mode = SaMode.OR)
    public CommonResponse<?> getUserScreenMessage(@Valid @RequestBody QueryUserScreenMessageDTO query) {
        LocalDateTime endTime = LocalDateTime.now(), startTime = endTime.minusDays(1);
        if (ObjectUtil.isNull(query.getStartTime())) {
            query.setStartTime(startTime);
        }
        if (ObjectUtil.isNull(query.getEndTime())) {
            query.setEndTime(endTime);
        }
        query.setUserId(StpUtil.getLoginIdAsLong());
        return CommonResponse.success(userSubscribeMessageService.getUserScreenMessage(query));
    }

    @GetMapping(value = "/getLogoInfo")
    public CommonResponse<?> getLogoInfo() {
        String loginSource = ExtendedStpUtil.getLoginInfo().getSource();
        List<LogoConfigDto> dbConfigList = JacksonUtil.jsonToList(enumerateService.getValue("SYSTEM_LOGO_CFG"), LogoConfigDto.class);
        Map<String, LogoConfigDto> logoSourceMap = dbConfigList.stream().collect(Collectors.toMap(LogoConfigDto::getSource, Function.identity()));
        LogoConfigDto configDto = logoSourceMap.get(loginSource);
        if (ObjectUtil.isNull(configDto)) {
            return CommonResponse.success(new LogoConfigDto("DEF"));
        }
        return CommonResponse.success(configDto);
    }

}