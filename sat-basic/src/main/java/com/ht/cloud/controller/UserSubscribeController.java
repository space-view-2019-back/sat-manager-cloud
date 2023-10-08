package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.model.bo.*;
import com.ht.cloud.model.dto.UserSubscribeDTO;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.MessageTypeEnum;
import com.ht.cloud.model.enums.ServiceLogTypeEnum;
import com.ht.cloud.model.enums.WebSocketPushEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/subscribe")
@RefreshScope
public class UserSubscribeController {
    @Autowired
    private IRUserSubscribeService userSubscribeService;
    @Autowired
    private IRUserMessageService userMessageService;
    @Autowired
    private IRUserSubscribeMessageService userSubscribeMessageService;
    @Autowired
    private ISUserService userService;
    @Autowired
    private IBParamService paramService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IRedisService redisService;
    @Autowired
    private IRUserSatelliteService userSatelliteService;
    @Autowired
    private IRUserSubscribeGroupService groupService;
    @Autowired
    private IBPackageService packageService;
    @Autowired
    private IRRoleService roleService;
    @Autowired
    private UserController userController;
    @Autowired
    private ISReleaseLogService releaseLogService;

    /**
     * 用户订阅参数信息
     *
     * @param subscribeCondition 需要订阅的参数集合
     * @return 订阅成功
     */
    @RequestMapping(value = "/saveSubscribe")
    @SaCheckPermission(value = "realTimeTelemetry:display")
    public CommonResponse saveOrUpdate(String subscribeCondition, Long groupId, HttpServletRequest request) {
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        List<BParam> bParams = JacksonUtil.jsonToList(subscribeCondition, BParam.class);
        List<String> paramNames = new ArrayList<>();
        for (BParam param : bParams) {
            RUserSubscribe userSubscribe = new RUserSubscribe();
            userSubscribe.setUserId(userId);
            userSubscribe.setParamId(param.getId());
            userSubscribe.setIsParamRuleReminder(true);
            userSubscribe.setIsParamErrorAlarm(true);
            userSubscribe.setSatelliteId(param.getSatelliteId());
            userSubscribe.setGroupId(groupId);
            // 保存用户参数订阅信息
            List<RUserSubscribe> subscribes = userSubscribeService.lambdaQuery().eq(RUserSubscribe::getUserId, userId).eq(RUserSubscribe::getParamId, param.getId()).list();
            if (0 == subscribes.size()) {
                userSubscribeService.saveOrUpdate(userSubscribe);
                BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, param.getSatelliteId()).one();
                paramNames.add(satellite.getCnName());
            }
        }
        /*获取用户信息以及订阅名集合,方便生成日志*/
        SUser user = userService.lambdaQuery().eq(SUser::getId, userId).one();
        // 记录用户订阅日志
        UserLogInfoBO logInfo = new UserLogInfoBO(user.getId(), user.getNickname(), LocalDateTime.now(), "订阅参数: " + paramNames.toString().replaceAll("(?:\\[|null|\\]| +)", ""));
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USRE_SUBSCRIPTION, logInfo, userId, null, userId);
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        // 刷新用户订阅信息redis缓存
        List<RUserSubscribe> allMenu = userSubscribeService.list();
        Map<Long, List<RUserSubscribe>> userParamMap = allMenu.stream().collect(Collectors.groupingBy(RUserSubscribe::getUserId));
        Map<String, String> userSubScribeMap = new HashMap<>();
        userParamMap.forEach((uId, paramList) -> {
            userSubScribeMap.put(uId.toString(), paramList.toString());
        });
        redisService.del(RedisGlobalConstant.HASH_SMC_USER_USERPARAM);
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_USER_USERPARAM, userSubScribeMap);
        return CommonResponse.success("订阅成功");
    }

    /**
     * 用户订阅卫星信息
     */
    @RequestMapping("/subscribeSatellite")
    @SaCheckPermission(value = "realTimeTelemetry:display")
    public CommonResponse subscribeSatellite(@RequestParam Long[] satellieIds, HttpServletRequest request) {
        if (ArrayUtil.isEmpty(satellieIds)) {
            return CommonResponse.error("satellieIds必传");
        }
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        // 获取用户有权限的卫星id集合
        Set<Long> satIds = userService.getSatelliteIds(userId);
        for (Long satId : satellieIds) {
            if (!satIds.contains(satId)) {
                return CommonResponse.error("缺失卫星权限:" + satId);
            }
        }
        Map<Long, RUserSatellite> userSatelliteMap = userSatelliteService.lambdaQuery().in(RUserSatellite::getSatelliteId, satellieIds).eq(RUserSatellite::getUserId, userId).list().stream().collect(Collectors.toMap(item -> item.getSatelliteId(), e -> e));
        List<RUserSatellite> addUserSatList = new ArrayList<>();
        for (Long satelliteId : satellieIds) {
            if (!userSatelliteMap.containsKey(userSatelliteMap)) {
                RUserSatellite userSatellite = new RUserSatellite();
                userSatellite.setUserId(userId);
                userSatellite.setSatelliteId(satelliteId);
                userSatellite.setIsParamErrorAlarm(true);
                userSatellite.setIsSatelliteInfoReminder(true);
                addUserSatList.add(userSatellite);
            }
        }
        userSatelliteService.saveBatch(addUserSatList);
        return CommonResponse.success("  ");
    }

    /**
     * 取消订阅参数信息
     *
     * @param userSubScribe 用户订阅参数信息
     * @return 取消订阅成功
     */
    @RequestMapping(value = "/deleteSubscribe")
    @SaCheckPermission(value = "realTimeTelemetry:display")
    public CommonResponse<String> deleteSubscribe(@RequestBody RUserSubscribe userSubScribe) {
        /*保存订阅信息,订阅参数信息*/
        Long id = userSubScribe.getId();
        userSubscribeService.lambdaUpdate().eq(RUserSubscribe::getId, id).remove();
        // 刷新用户订阅信息redis缓存
        List<RUserSubscribe> allSubscribe = userSubscribeService.list();
        Map<Long, List<RUserSubscribe>> userParamMap = allSubscribe.stream().collect(Collectors.groupingBy(RUserSubscribe::getUserId));
        Map<String, String> userSubScribeMap = new HashMap<>();
        userParamMap.forEach((uId, paramList) -> {
            userSubScribeMap.put(uId.toString(), paramList.toString());
        });
        redisService.del(RedisGlobalConstant.HASH_SMC_USER_USERPARAM);
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_USER_USERPARAM, userSubScribeMap);
        /*获取用户信息以及订阅参数信息,方便生成日志*/
        SUser user = userService.lambdaQuery().eq(SUser::getId, userSubScribe.getUserId()).one();
        BParam param = JacksonUtil.parseObject(redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID,
                userSubScribe.getParamId().toString()).toString(), BParam.class);
        // 记录用户取消订阅日志
        UserLogInfoBO logInfo = new UserLogInfoBO(user.getId(), user.getNickname(), LocalDateTime.now(), "取消订阅参数: " + param.getParaName());
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USRE_SUBSCRIPTION, logInfo, userSubScribe.getId(), param.getSatelliteId(), userSubScribe.getUserId());
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        return CommonResponse.success("取消订阅成功");
    }

    /**
     * 取消订阅参数
     */
    @RequestMapping("/deleteParamSubscribe")
    @SaCheckPermission(value = {"realTimeTelemetry:display", "userProfile:display"}, mode = SaMode.OR)
    public CommonResponse deleteParamSubscribe(@RequestParam Long[] paramIds, HttpServletRequest request) {
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        /*获取用户信息以及订阅参数信息,方便生成日志*/
        SUser user = userService.lambdaQuery().eq(SUser::getId, userId).one();
        List<String> paramNames = new ArrayList<>();
        for (Long paramId : paramIds) {
            BParam param = JacksonUtil.parseObject(redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID,
                    paramId.toString()).toString(), BParam.class);
            paramNames.add(param.getParaCode());
        }
        userSubscribeService.lambdaUpdate().eq(RUserSubscribe::getUserId, userId).in(RUserSubscribe::getParamId, paramIds).remove();
        // 刷新用户订阅信息redis缓存
        List<RUserSubscribe> allUserPara = userSubscribeService.lambdaQuery().eq(RUserSubscribe::getUserId, userId).eq(RUserSubscribe::getIsParamErrorAlarm, true).list();
        Map<Long, List<RUserSubscribe>> userParamMap = allUserPara.stream().collect(Collectors.groupingBy(RUserSubscribe::getParamId));
        Map<String, String> userSubScribeMap = new HashMap<>();
        userParamMap.forEach((uId, paramList) -> {
            userSubScribeMap.put(uId.toString(), paramList.toString());
        });
        redisService.del(RedisGlobalConstant.HASH_SMC_USER_USERPARAM);
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_USER_USERPARAM, userSubScribeMap);
        // 记录用户取消订阅日志
        UserLogInfoBO logInfo = new UserLogInfoBO(user.getId(), user.getNickname(), LocalDateTime.now(), "取消订阅参数: " + paramNames.toString());
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USRE_SUBSCRIPTION, logInfo, userId, null, userId);
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        return CommonResponse.success("");
    }


    /**
     * 取消订阅卫星
     */
    @RequestMapping("/deleteSatelliteSubscribe")
    @SaCheckPermission(value = "userProfile:display")
    public CommonResponse deleteSatelliteSubscribe(@RequestParam Long[] satelliteIds, HttpServletRequest request) {
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        userSatelliteService.lambdaUpdate().eq(RUserSatellite::getUserId, userId).in(RUserSatellite::getSatelliteId, satelliteIds).remove();
        userSubscribeService.lambdaUpdate().eq(RUserSubscribe::getUserId, userId).in(RUserSubscribe::getSatelliteId, satelliteIds).remove();
        // 刷新用户订阅信息redis缓存
        List<RUserSubscribe> allUserPara = userSubscribeService.list();
        Map<Long, List<RUserSubscribe>> userParamMap = allUserPara.stream().collect(Collectors.groupingBy(RUserSubscribe::getUserId));
        Map<String, String> userSubscribeMap = new HashMap<>();
        userParamMap.forEach((uId, paramList) -> {
            userSubscribeMap.put(uId.toString(), paramList.toString());
        });
        redisService.del(RedisGlobalConstant.HASH_SMC_USER_USERPARAM);
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_USER_USERPARAM, userSubscribeMap);
        // 记录用户取消订阅日志
        SUser user = userService.lambdaQuery().eq(SUser::getId, userId).one();
        List<String> satNames = new ArrayList<>();
        for (Long satelliteId : satelliteIds) {
            BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, satelliteId).one();
            satNames.add(satellite.getCnName());
        }
        UserLogInfoBO logInfo = new UserLogInfoBO(user.getId(), user.getNickname(), LocalDateTime.now(), "取消订阅卫星: " + satNames.toString());
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USRE_SUBSCRIPTION, logInfo, userId, null, userId);
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        return CommonResponse.success("");
    }

    /**
     * 查询用户订阅参数以及卫星信息
     *
     * @param queryCondition 查询条件
     * @param request        请求
     * @return 用户订阅详情
     */
    @RequestMapping("/querySubscribeInfo")
    @SaCheckPermission(value = "userProfile:display")
    public CommonResponse<Object> querySubscribeInfo(String queryCondition, HttpServletRequest request) {
        QueryParamBO queryParamBO = JacksonUtil.parseObject(queryCondition, QueryParamBO.class);
        Long userId1 = Objects.requireNonNull(userController.getUserInfo(ExtendedStpUtil.getToken(request))).getId();
        boolean isAdmin = roleService.isAdmin(userId1);
        List<Long> userIds = queryParamBO.getUserIds();
        List<Long> satIds = queryParamBO.getSatelliteIds();
        List<Long> paramIds = queryParamBO.getParamIds();
        /*查询用户订阅参数*/
        if (queryParamBO.getQueryType() == 1) {
            // 首先判断目前登录的人员是否是管理员身份
            /*判断是否有卫星id*/
            if (null != satIds && satIds.size() > 0) {
                if (isAdmin) {
                    // 通过satId获取所有用户订阅
                    Map<Long, Map<Long, List<RUserSubscribe>>> userSubscribe = new HashMap<>();
                    if (CollectionUtil.isNotEmpty(userIds) && userIds.size() > 0) {
                        for (Long userId : userIds) {
                            List<RUserSubscribe> userParams = new ArrayList<>();
                            for (Long satId : satIds) {
                                List<RUserSubscribe> userParamList = userSubscribeService.lambdaQuery().eq(RUserSubscribe::getSatelliteId, satId).eq(RUserSubscribe::getUserId, userId).list();
                                userParams.addAll(userParamList);
                            }
                            Map<Long, Map<Long, List<RUserSubscribe>>> userParamDetail = getUserParamDetail(userParams, userId);
                            userSubscribe.putAll(userParamDetail);
                        }
                        return CommonResponse.success(userSubscribe);
                    } else {
                        List<RUserSubscribe> userSubscribes = new ArrayList<>();
                        for (Long satId : satIds) {
                            List<RUserSubscribe> userSubscribeList = userSubscribeService.lambdaQuery().eq(RUserSubscribe::getSatelliteId, satId).eq(RUserSubscribe::getUserId, userId1).list();
                            userSubscribes.addAll(userSubscribeList);
                        }
                        Map<Long, Map<Long, List<RUserSubscribe>>> userParamDetail = getUserParamDetail(userSubscribes, userId1);
                        userSubscribe.putAll(userParamDetail);
                    }
                    return CommonResponse.success(userSubscribe);
                } else {
                    // 如果是普通用户,仅可以查看自己的订阅信息
                    List<RUserSubscribe> userSubscribes = new ArrayList<>();
                    for (Long satId : satIds) {
                        List<RUserSubscribe> userPar = userSubscribeService.lambdaQuery().eq(RUserSubscribe::getUserId, userId1).eq(RUserSubscribe::getSatelliteId, satId).list();
                        userSubscribes.addAll(userPar);
                    }
                    Map<Long, Map<Long, List<RUserSubscribe>>> userParamDetail = getUserParamDetail(userSubscribes, userId1);
                    return CommonResponse.success(userParamDetail);
                }
            } else {
                Map<Long, Map<Long, List<RUserSubscribe>>> userSubscribeMap = new HashMap<>();
                // 如果是管理员登录,则查看其他用户的订阅信息,如果是普通用户,仅可以查看自己的订阅信息
                if (isAdmin) {
                    if (CollectionUtil.isNotEmpty(userIds) && userIds.size() > 0) {
                        for (Long userId : userIds) {
                            Map<Long, Map<Long, List<RUserSubscribe>>> maps = generateParamMap(userId);
                            userSubscribeMap.putAll(maps);
                        }
                        return CommonResponse.success(userSubscribeMap);
                    } else {
                        userSubscribeMap = generateParamMap(userId1);
                        return CommonResponse.success(userSubscribeMap);
                    }
                } else {
                    userSubscribeMap = generateParamMap(userId1);
                    return CommonResponse.success(userSubscribeMap);
                }
            }
        } else if (queryParamBO.getQueryType() == 2) {
            /*用户订阅卫星信息*/
            if (isAdmin) {
                // 管理员
                if (CollectionUtil.isNotEmpty(userIds) && userIds.size() > 0) {
                    Map<Long, List<BSatellite>> userSatMap = new HashMap<>();
                    for (Long userId : userIds) {
                        List<Long> satelliteIds = userSatelliteService.querySatelliteIds(userId);
                        List<BSatellite> satellites = new ArrayList<>();
                        for (Long satelliteId : satelliteIds) {
                            List<BSatellite> satelliteList = satelliteService.lambdaQuery().eq(BSatellite::getId, satelliteId).list();
                            satellites.addAll(satelliteList);
                        }
                        userSatMap.put(userId, satellites);
                    }
                    return CommonResponse.success(userSatMap);
                } else {
                    Map<Long, List<BSatellite>> userSatMap = new HashMap<>();
                    List<Long> satelliteIds = userSatelliteService.querySatelliteIds(userId1);
                    List<BSatellite> satellites = new ArrayList<>();
                    for (Long satelliteId : satelliteIds) {
                        List<BSatellite> satelliteList = satelliteService.lambdaQuery().eq(BSatellite::getId, satelliteId).list();
                        satellites.addAll(satelliteList);
                    }
                    userSatMap.put(userId1, satellites);
                    return CommonResponse.success(userSatMap);
                }
            } else {
                // 普通用户
                Map<Long, List<BSatellite>> userSatMap = new HashMap<>();
                List<Long> satelliteIds = userSubscribeService.querySatelliteIds(userId1);
                List<BSatellite> satellites = new ArrayList<>();
                for (Long satelliteId : satelliteIds) {
                    List<BSatellite> satelliteList = satelliteService.lambdaQuery().eq(BSatellite::getId, satelliteId).list();
                    satellites.addAll(satelliteList);
                }
                userSatMap.put(userId1, satellites);
                return CommonResponse.success(userSatMap);
            }
        } else {
            /*查询卫星或参数被订阅情况,仅支持管理员操作*/
            /*卫星id不为空,但是paramId为空,仅查询卫星被订阅信息*/
            // 此功能仅支持管理员操作
            if (isAdmin) {
                if (CollectionUtil.isNotEmpty(satIds) && satIds.size() > 0 && null == paramIds || paramIds.size() == 0) {
                    Map<Long, List<SUser>> satUserMap = new HashMap<>();
                    List<Long> satelliteIds = queryParamBO.getSatelliteIds();
                    for (Long satelliteId : satelliteIds) {
                        List<RUserSubscribe> userSatList = userSubscribeService.queryUserSat(satelliteId);
                        List<SUser> users = new ArrayList<>();
                        for (RUserSubscribe userParam : userSatList) {
                            SUser user = userService.lambdaQuery().eq(SUser::getId, userParam.getUserId()).one();
                            user.setPassword(null);
                            users.add(user);
                        }
                        satUserMap.put(satelliteId, users);
                    }
                    return CommonResponse.success(satUserMap);
                } else if (CollectionUtil.isEmpty(satIds) || 0 == satIds.size() && CollectionUtil.isNotEmpty(paramIds) && null == paramIds || paramIds.size() > 0) {
                    /*卫星id为空 参数id不为空,则查询参数被订阅信息*/
                    Map<Long, List<SUser>> map = new HashMap<>();
                    for (Long paramId : paramIds) {
                        List<SUser> users = new ArrayList<>();
                        List<RUserSubscribe> userSubscribes = userSubscribeService.lambdaQuery().eq(RUserSubscribe::getParamId, paramId).list();
                        for (RUserSubscribe userParam : userSubscribes) {
                            Object object = redisService.hGet(RedisGlobalConstant.HASH_SMC_USER_USER, String.valueOf(userParam.getUserId()));
                            SUser user = JacksonUtil.parseObject(object.toString(), SUser.class);
                            user.setPassword(null);
                            users.add(user);
                        }
                        map.put(paramId, users);
                    }
                    return CommonResponse.success(map);
                } else {
                    // 不支持此查询条件下同时传卫星id和参数id
                    return CommonResponse.success("参数错误");
                }
            }
            return CommonResponse.validateError("仅支持管理员操作");

        }
    }


    /**
     * 用户参数信息转换为用户参数详情
     *
     * @param userSubscribes 用户参数
     * @param userId         用户id
     * @return 用户参数信息详情
     */
    public Map<Long, Map<Long, List<RUserSubscribe>>> getUserParamDetail(List<RUserSubscribe> userSubscribes, Long userId) {
        List<RUserSubscribe> params = new ArrayList<>();
        for (RUserSubscribe userSubscribe : userSubscribes) {
            Object object = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID, String.valueOf(userSubscribe.getParamId()));
            RUserSubscribe userSubScribe = JacksonUtil.parseObject(object.toString(), RUserSubscribe.class);
            params.add(userSubScribe);
        }
        Map<Long, Map<Long, List<RUserSubscribe>>> userSuscribeMap = new HashMap<>();
        Map<Long, List<RUserSubscribe>> satelliteParams = params.stream().collect(Collectors.groupingBy(RUserSubscribe::getSatelliteId));
        userSuscribeMap.put(userId, satelliteParams);
        return userSuscribeMap;
    }

    /**
     * 组装map
     *
     * @param userId 用户id
     * @return map
     */
    public Map<Long, Map<Long, List<RUserSubscribe>>> generateParamMap(Long userId) {
        List<RUserSubscribe> userSubScribes = userSubscribeService.lambdaQuery().eq(RUserSubscribe::getUserId, userId).list();
        return getUserParamDetail(userSubScribes, userId);
    }


    /**
     * 记录用户查看单条消息时间
     */
    @RequestMapping(value = "/viewSubscribe", method = {RequestMethod.POST})
    @SaCheckPermission(value = "userProfile:display")
    public CommonResponse<Object> viewSubscribe(Long messageId, HttpServletRequest request) {
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        RUserSubscribeMessage message = userSubscribeMessageService.lambdaQuery().eq(RUserSubscribeMessage::getMessageId, messageId).eq(RUserSubscribeMessage::getUserId, userId).one();
        message.setReadTime(LocalDateTime.now());
        userSubscribeMessageService.saveOrUpdate(message);
        return CommonResponse.success();
    }

    /**
     * 推送用户订阅卫星信息,内部调用,不允许外部调用
     *
     * @param satelliteId 卫星id
     * @param title       标题
     * @param content     消息内容
     */
    @RequestMapping("/pushUserSatelliteMsg")
    @SaCheckPermission(value = "realTimeTelemetry:display")
    public void pushUserSatelliteMsg(Long satelliteId, String title, String content) {
        BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, satelliteId).one();

        List<SUser> userList = userService.getUserIdsByCode(Arrays.asList("sendDirectly", "screen"), satelliteId);
        List<Long> userIdList = userList.stream().map(item -> item.getId()).collect(Collectors.toList());

        RUserMessage userMessage = new RUserMessage();
        userMessage.setTitle(title);
        userMessage.setType(1);
        userMessage.setMessage(content);
        userMessage.setMsgType(MessageTypeEnum.EXIT_ENTRY);
        userMessage.setLabel(satellite.getCnName() + " " + "出入境提醒");
        userMessageService.save(userMessage);

        WebSocketMessage msgInfo = new WebSocketMessage(WebSocketPushEnum.USER, StrUtil.join(",", userIdList), JacksonUtil.toJsonString(userMessage));
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, msgInfo);

        List<RUserSubscribeMessage> userSubscribeMessageList = new ArrayList<>();
        userIdList.forEach(item -> {
            userSubscribeMessageList.add(RUserSubscribeMessage.builder()
                    .userId(item)
                    .messageId(userMessage.getId())
                    .build());
        });
        userSubscribeMessageService.saveBatch(userSubscribeMessageList);
    }


    /**
     * 用户未读消息
     *
     * @param request 请求
     * @return list
     */
    @RequestMapping("/userUnreadMessage")
    @SaCheckPermission(value = "userProfile:display")
    public CommonResponse<IPage<RUserSubscribeBO>> userUnreadMessage(Long current, Long size, HttpServletRequest request) {
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        Page<RUserSubscribeBO> page = new Page<>();
        page.setCurrent(current);
        page.setSize(size);
        IPage<RUserSubscribeBO> listPaging = userSubscribeMessageService.queryUnReadMessage(page, userId);
        return CommonResponse.success(listPaging);
    }

    /**
     * 用户设置消息已读-首页
     */
    @RequestMapping("/setMessageReadByHome")
    @SaCheckPermission(value = "userProfile:display")
    public CommonResponse setMessageRead(@RequestParam List<Long> messageIds) {
        userSubscribeMessageService.lambdaUpdate()
                .eq(RUserSubscribeMessage::getUserId, StpUtil.getLoginIdAsLong())
                .in(RUserSubscribeMessage::getMessageId, messageIds)
                .set(RUserSubscribeMessage::getReadTime, LocalDateTime.now()).update();
        return CommonResponse.success();
    }

    /**
     * 用户设置消息已读
     */
    @RequestMapping("/setMessageRead")
    @SaCheckPermission(value = "userProfile:display")
    public CommonResponse setMessageRead(@RequestParam Long[] messageIds) {
        List<RUserSubscribeMessage> userSubscribes = userSubscribeMessageService.lambdaQuery().in(RUserSubscribeMessage::getMessageId, messageIds).list();
        for (RUserSubscribeMessage userSubscribe : userSubscribes) {
            userSubscribe.setReadTime(LocalDateTime.now());
        }
        userSubscribeMessageService.lambdaUpdate().in(RUserSubscribeMessage::getMessageId, messageIds).remove();
        userSubscribeMessageService.saveBatch(userSubscribes);
        return CommonResponse.success("success");
    }

    /**
     * 用户设置消息已读
     */
    @RequestMapping("/readMessage")
    @SaCheckPermission(value = "userProfile:display")
    public CommonResponse<?> readMessage(@RequestParam("messageId") String messageId) {
        // 后台发布推送
        Long userMessageId = null, queryMessageId;
        if ("R".equals(messageId.substring(0, 1))) {
            SReleaseLog releaseLog = releaseLogService.getById(Long.valueOf(messageId.substring(1)));
            if (ObjectUtil.isEmpty(releaseLog)) {
                return CommonResponse.error("消息ID错误");
            }
            RUserMessage userMessage = userMessageService.lambdaQuery().eq(RUserMessage::getTitle, releaseLog.getTitle()).eq(RUserMessage::getInsertTime, releaseLog.getUpdateTime()).last("limit 1 offset 0").one();
            if (ObjectUtil.isEmpty(userMessage)) {
                return CommonResponse.error("版本不存在");
            }
            userMessageId = userMessage.getId();
            queryMessageId = null;
        } else {
            try {
                queryMessageId = Long.valueOf(messageId);
            } catch (Exception e) {
                return CommonResponse.error("消息ID错误");
            }
        }
        // 用户登录推送
        RUserSubscribeMessage message = userSubscribeMessageService.lambdaQuery()
                .eq(ObjectUtil.isNotEmpty(queryMessageId), RUserSubscribeMessage::getId, queryMessageId)
                .eq(ObjectUtil.isNotEmpty(userMessageId), RUserSubscribeMessage::getMessageId, userMessageId)
                .last("limit 1 offset 0").one();
        if (ObjectUtil.isEmpty(message) || ObjectUtil.isNotEmpty(message.getReadTime())) {
            return CommonResponse.error("消息ID错误");
        }
        message.setReadTime(LocalDateTime.now());
        userSubscribeMessageService.updateById(message);
        return CommonResponse.success();
    }

    /**
     * 删除用户订阅消息
     */
    @RequestMapping("/deleteUserMessage")
    @SaCheckPermission(value = "userProfile:display")
    public CommonResponse deleteUserMessage(@RequestParam Long[] messageIds) {
        userMessageService.lambdaUpdate().in(RUserMessage::getId, messageIds).remove();
        userSubscribeMessageService.lambdaUpdate().in(RUserSubscribeMessage::getMessageId, messageIds).remove();
        return CommonResponse.success("success");
    }

    /**
     * 卫星订阅配置
     */
    @RequestMapping("/satSubscribeConfig")
    @SaCheckPermission(value = "userProfile:display")
    public CommonResponse satSubscribeConfig(@RequestParam Long[] satelliteIds, Boolean isSatelliteInfo, Boolean isParamAlarm, HttpServletRequest request) {
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        List<Long> satIds = Arrays.asList(satelliteIds);
        List<RUserSatellite> userSatellites = userSatelliteService.lambdaQuery().eq(RUserSatellite::getUserId, userId).in(RUserSatellite::getSatelliteId, satIds).list();
        for (RUserSatellite userSatellite : userSatellites) {
            if (null != isSatelliteInfo) {
                userSatellite.setIsSatelliteInfoReminder(isSatelliteInfo);
            }
            if (null != isParamAlarm) {
                userSatellite.setIsParamErrorAlarm(isParamAlarm);
            }
        }
        userSatelliteService.lambdaUpdate().eq(RUserSatellite::getUserId, userId).in(RUserSatellite::getSatelliteId, satIds).remove();
        userSatelliteService.saveBatch(userSatellites);
        return CommonResponse.success("卫星订阅配置修改成功");
    }

    /**
     * 参数订阅配置
     */
    @RequestMapping("/paramSubscribeConfig")
    @SaCheckPermission(value = "userProfile:display")
    public CommonResponse paramSubscribeConfig(@RequestParam Long[] paraIds, Boolean isPushPara, Boolean isPushParamRule, HttpServletRequest request) {
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        List<Long> paramIds = Arrays.asList(paraIds);
        List<RUserSubscribe> userParams = userSubscribeService.lambdaQuery().eq(RUserSubscribe::getUserId, userId).in(paramIds.size() > 0, RUserSubscribe::getParamId, paramIds).list();
        userParams.forEach(userParam -> {
            if (null != isPushPara) {
                userParam.setIsParamErrorAlarm(isPushPara);
            }
            if (null != isPushParamRule) {
                userParam.setIsParamRuleReminder(isPushParamRule);
            }
        });
        userSubscribeService.lambdaUpdate().eq(RUserSubscribe::getUserId, userId).in(RUserSubscribe::getParamId, paramIds).remove();
        userSubscribeService.saveBatch(userParams);
        return CommonResponse.success("参数订阅配置修改成功");
    }

    /**
     * 用户用户已订阅的卫星和状态
     */
    @RequestMapping("/subscribableSat")
    @SaCheckPermission(value = {"userProfile:display", "screen:screen"}, mode = SaMode.OR)
    public CommonResponse<Object> subscribableSat(HttpServletRequest request) {
        String satelliteId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getSatellites();
        List<Long> queryIds = StrUtil.split(satelliteId, ",").stream().map(item -> Long.valueOf(item)).collect(Collectors.toList());
        return CommonResponse.success(satelliteService.lambdaQuery().in(BSatellite::getId, queryIds).list());
    }

    /**
     * 用户有权限订阅的参数
     */
    @RequestMapping("/parasWithPermission")
    @SaCheckPermission(value = "userProfile:display")
    public CommonResponse<IPage<BParam>> parasWithPermission(Long size, Long current, HttpServletRequest request) {
        List<BSatellite> satellites = getsatelliteByUserRole(request);
        List<Long> satelliteIds = new ArrayList<>();
        for (BSatellite satellite : satellites) {
            satelliteIds.add(satellite.getId());
        }
        Page<BParam> page = new Page<>();
        page.setCurrent(current);
        page.setSize(size);
        IPage<BParam> params = paramService.queryBySatellites(page, satelliteIds);
        return CommonResponse.success(params);
    }

    /**
     * 页面显示已订阅参数和参数状态
     */
    @RequestMapping("/subscribableParam")
    @SaCheckPermission(value = "userProfile:display")
    public CommonResponse<List<BParam>> subscribableParam(HttpServletRequest request) {
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        Map<Object, Object> objMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_USER_USERPARAM);
        Object obj = objMap.get(userId.toString());
        List<RUserSubscribe> userSubscribes = JacksonUtil.parseObject(obj.toString(), new TypeReference<List<RUserSubscribe>>() {
        });
        List<BParam> params = new ArrayList<>();
        userSubscribes.forEach(userSubscribe -> {
            BParam param = new BParam();
            Object paramObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID, String.valueOf(userSubscribe.getParamId()));
            if (null != paramObj) {
                param = JacksonUtil.parseObject(paramObj.toString(), BParam.class);
            }
            if (null != param) {
                param.setIsParamErrorAlarm(userSubscribe.getIsParamErrorAlarm());
                param.setIsParamRuleReminder(userSubscribe.getIsParamRuleReminder());
                BSatellite satellite = CacheService.getSatellite(param.getSatelliteId());
                if (null != satellite) {
                    param.setSatelliteName(satellite.getCnName());
                }
                List<BParamRule> paramRules = CacheService.getParamRules(param.getId());
                if (paramRules.size() > 0) {
                    List<String> paramRuleDescs = new ArrayList<>();
                    for (BParamRule paramRule : paramRules) {
                        paramRuleDescs.add(paramRule.getRuleDesc());
                    }
                    param.setParamRuleDesc(paramRuleDescs.toString());
                }
                params.add(param);
            } else {
//                userSubscribeService.lambdaUpdate().eq(RUserSubscribe::getId,userSubscribe.getId()).remove();
            }
        });
        return CommonResponse.success(params);
    }

    // 用户有权限订阅的卫星list
    private List<BSatellite> getsatelliteByUserRole(HttpServletRequest request) {
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        return satelliteService.lambdaQuery().in(BSatellite::getId, userService.getSatelliteIds(userId)).list();
    }

    /**
     * 设置全部消息已读
     */
    @RequestMapping("/allMessageRead")
    @SaCheckPermission(value = "userProfile:display")
    public CommonResponse allMessageRead(HttpServletRequest request) {
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        List<RUserSubscribeMessage> userSubscribeMessage = userSubscribeMessageService.queryUserUnreadMessage(userId);
        if (0 < userSubscribeMessage.size()) {
            List<Long> subscribes = new ArrayList<>();
            userSubscribeMessage.forEach(subscribeMessage -> {
                subscribeMessage.setReadTime(LocalDateTime.now());
                subscribes.add(subscribeMessage.getId());
            });
            userSubscribeMessageService.lambdaUpdate().in(RUserSubscribeMessage::getId, subscribes).remove();
            userSubscribeMessageService.saveBatch(userSubscribeMessage);
        }
        return CommonResponse.success("success");
    }

    /**
     * 删除全部消息
     */
    @RequestMapping("/deleteAllMessage")
    @SaCheckPermission(value = "userProfile:display")
    public CommonResponse deleteAllMessage(HttpServletRequest request) {
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        List<RUserSubscribeMessage> userSubscribeMessage = userSubscribeMessageService.lambdaQuery().eq(RUserSubscribeMessage::getUserId, userId).list();
        if (0 < userSubscribeMessage.size()) {
            List<Long> messageIds = new ArrayList<>();
            userSubscribeMessage.forEach(rUserSubscribeMessage -> {
                messageIds.add(rUserSubscribeMessage.getMessageId());
            });
            userSubscribeMessageService.lambdaUpdate().eq(RUserSubscribeMessage::getUserId, userId).remove();
            userMessageService.lambdaUpdate().in(RUserMessage::getId, messageIds).remove();
        }
        return CommonResponse.success("success");
    }

    /**
     * 用户创建或更新订阅组信息
     *
     * @param subscribeGroup
     * @param request
     * @return
     */
    @RequestMapping("/saveOrUpdateGroup")
    @SaCheckPermission(value = "realTimeTelemetry:display")
    public CommonResponse saveOrUpdateGroup(String subscribeGroup, HttpServletRequest request) {
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        RUserSubscribeGroup userSubscribeGroup = JacksonUtil.parseObject(subscribeGroup, RUserSubscribeGroup.class);
        userSubscribeGroup.setUserId(userId);
        List<RUserSubscribeGroup> groups = groupService.lambdaQuery().eq(RUserSubscribeGroup::getUserId, userId).eq(RUserSubscribeGroup::getGroupName, userSubscribeGroup.getGroupName()).list();
        if (null == userSubscribeGroup.getId() && groups.size() > 0) {
            for (RUserSubscribeGroup group : groups) {
                return CommonResponse.error("该分组已存在: <" + group.getGroupName() + ">");
            }
        }
        groupService.saveOrUpdate(userSubscribeGroup);
        List<Long> paramIds = userSubscribeGroup.getParamIds();
        // 重复订阅的抛异常信息,没有被订阅的入库
        if (null != paramIds && paramIds.size() > 0) {
            for (Long paramId : paramIds) {
                // 防止重复订阅
                BParam param = paramService.lambdaQuery().eq(BParam::getId, paramId).one();
                List<RUserSubscribe> userSubscribe = userSubscribeService.lambdaQuery().eq(RUserSubscribe::getUserId, userId)
                        .eq(RUserSubscribe::getParamId, paramId).list();
                if (userSubscribe.size() > 0) {
                    for (RUserSubscribe rUserSubscribe : userSubscribe) {
                        RUserSubscribeGroup rUserSubscribeGroups = groupService.lambdaQuery()
                                .eq(RUserSubscribeGroup::getUserId, userId)
                                .eq(RUserSubscribeGroup::getId, rUserSubscribe.getGroupId())
                                .one();
                        return CommonResponse.error("您已在 <" + rUserSubscribeGroups.getGroupName() + "> 中订阅了参数: " + param.getParaName());
                    }
                } else {
                    RUserSubscribe rUserSubscribe = new RUserSubscribe();
                    rUserSubscribe.setUserId(userId);
                    rUserSubscribe.setParamId(paramId);
                    rUserSubscribe.setSatelliteId(param.getSatelliteId());
                    rUserSubscribe.setIsParamErrorAlarm(true);
                    rUserSubscribe.setIsParamRuleReminder(true);
                    rUserSubscribe.setGroupId(userSubscribeGroup.getId());
                    userSubscribeService.save(rUserSubscribe);
                    List<RUserSatellite> rUserSatellites = userSatelliteService.lambdaQuery().eq(RUserSatellite::getUserId, userId)
                            .eq(RUserSatellite::getSatelliteId, param.getSatelliteId()).list();
                    if (rUserSatellites.size() == 0) {
                        RUserSatellite userSatellite = new RUserSatellite();
                        userSatellite.setUserId(userId);
                        userSatellite.setSatelliteId(param.getSatelliteId());
                        userSatellite.setIsSatelliteInfoReminder(true);
                        userSatellite.setIsParamErrorAlarm(true);
                        userSatelliteService.save(userSatellite);
                    }

                }
            }
        }
        return CommonResponse.success("success");
    }

    /**
     * 查询用户订阅组信息及其下参数信息
     *
     * @return
     */
    @RequestMapping("/querySubscribeParamGroup")
    @SaCheckPermission(value = "realTimeTelemetry:display")
    public CommonResponse<?> querySubscribeParamGroup() {
        Long userId = StpUtil.getLoginIdAsLong();
        List<RUserSubscribeGroup> userSubscribeGroups = groupService.lambdaQuery().eq(RUserSubscribeGroup::getUserId, userId).orderByDesc(RUserSubscribeGroup::getCreateTime).list();
        if (CollectionUtil.isEmpty(userSubscribeGroups)) {
            return CommonResponse.success();
        }
        Set<Long> groupIds = userSubscribeGroups.stream().map(item -> item.getId()).collect(Collectors.toSet());
        List<RUserSubscribe> userSubscribeList = userSubscribeService.lambdaQuery().in(RUserSubscribe::getGroupId, groupIds).list();
        Map<Long, List<RUserSubscribe>> userSubGroups = userSubscribeList.stream().collect(Collectors.groupingBy(RUserSubscribe::getGroupId));
        Map<Long, BParam> paramMap = paramService.lambdaQuery().in(BParam::getId, userSubscribeList.stream().map(item -> item.getParamId()).collect(Collectors.toSet())).list().stream().collect(Collectors.toMap(item -> item.getId(), e -> e));
        userSubscribeGroups.forEach(groupInfo -> {
            userSubGroups.get(groupInfo.getId()).forEach(item -> {
                groupInfo.getParams().add(paramMap.get(item.getParamId()));
            });
        });
        return CommonResponse.success(userSubscribeGroups.stream().collect(Collectors.groupingBy(e -> e.getSatelliteId())));
    }


    /**
     * 查询所有分组
     */
    @RequestMapping("/querySubscribeGroup")
    @SaCheckPermission(value = "realTimeTelemetry:display")
    public CommonResponse<?> querySubscribeGroup(@RequestParam Long paramId, @RequestParam Long satelliteId) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<RUserSubscribeGroup> userSubscribeGroupList = groupService.lambdaQuery()
                .select(RUserSubscribeGroup::getId, RUserSubscribeGroup::getGroupName)
                .eq(RUserSubscribeGroup::getUserId, userId)
                .eq(RUserSubscribeGroup::getSatelliteId, satelliteId)
                .orderByDesc(RUserSubscribeGroup::getCreateTime).list();
        if (CollectionUtil.isNotEmpty(userSubscribeGroupList)) {
            Set<Long> assignSubscribeSet = userSubscribeService.lambdaQuery().eq(RUserSubscribe::getUserId, userId)
                    .eq(RUserSubscribe::getParamId, paramId)
                    .in(RUserSubscribe::getGroupId, userSubscribeGroupList.stream().map(item -> item.getId()).collect(Collectors.toList()))
                    .list().stream().map(item -> item.getGroupId()).collect(Collectors.toSet());
            userSubscribeGroupList.forEach(item -> {
                item.setSubscribe(assignSubscribeSet.contains(item.getId()));
            });
        }
        return CommonResponse.success(userSubscribeGroupList);
    }


    /**
     * 取消订阅参数
     *
     * @param id
     */
    @RequestMapping("/cancelSubscribe")
    @SaCheckPermission(value = "realTimeTelemetry:display")
    public CommonResponse cancelSubscribe(Long id) {
        userSubscribeService.lambdaUpdate().eq(RUserSubscribe::getId, id).eq(RUserSubscribe::getUserId, StpUtil.getLoginIdAsLong()).remove();
        groupService.removeInvalidGroup(StpUtil.getLoginIdAsLong());
        return CommonResponse.success();
    }

    /**
     * 批量订阅参数
     * 2022-09-23
     *
     * @param dto
     */
    @RequestMapping("/batchSubscribe")
    @SaCheckPermission(value = "realTimeTelemetry:display")
    public CommonResponse batchSubscribe(@Valid @RequestBody UserSubscribeDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        if (ObjectUtil.isEmpty(satelliteService.getById(dto.getSatelliteId()))
                || ObjectUtil.isEmpty(paramService.getById(dto.getParamId()))) {
            return CommonResponse.error("卫星或者参数ID错误！！！");
        }
        userSubscribeService.lambdaUpdate().eq(RUserSubscribe::getParamId, dto.getParamId()).eq(RUserSubscribe::getUserId, userId).remove();
        if (CollectionUtil.isNotEmpty(dto.getGroupInfo())) {
            List<Long> checkId = dto.getGroupInfo().stream().filter(item -> ObjectUtil.isNotEmpty(item.getId())).map(item -> item.getId()).collect(Collectors.toList());
            if (CollectionUtil.isNotEmpty(checkId) && checkId.size() != groupService.lambdaQuery().in(RUserSubscribeGroup::getId, checkId).count()) {
                return CommonResponse.error("分组ID数错误！！！");
            }
            List<RUserSubscribeGroup> saveSubscribeGroupList = new ArrayList<>();
            List<RUserSubscribe> saveSubscribeList = new ArrayList<>();
            dto.getGroupInfo().forEach(item -> {
                if (ObjectUtil.isEmpty(item.getId())) {
                    item = RUserSubscribeGroup.builder()
                            .id(IdUtil.getSnowflake(0, 0).nextId())
                            .groupName(item.getGroupName())
                            .userId(userId)
                            .createTime(LocalDateTime.now())
                            .satelliteId(dto.getSatelliteId()).build();
                    saveSubscribeGroupList.add(item);
                }
                saveSubscribeList.add(RUserSubscribe.builder()
                        .groupId(item.getId())
                        .userId(userId)
                        .paramId(dto.getParamId())
                        .satelliteId(dto.getSatelliteId())
                        .isParamErrorAlarm(true)
                        .isParamErrorAlarm(true).build());
            });
            if (CollectionUtil.isNotEmpty(saveSubscribeGroupList)) {
                groupService.saveBatch(saveSubscribeGroupList);
            }
            userSubscribeService.saveBatch(saveSubscribeList);
        }
        groupService.removeInvalidGroup(userId);

        return CommonResponse.success();
    }


    /**
     * 查询最近的遥测参数参数和订阅参数最新遥测值
     */
    @RequestMapping("/queryLatestAndSubscribe")
    @SaCheckPermission(value = {"userProfile:display", "dashboard:display"})
    public CommonResponse<List<BParamData>> queryLatestAndSubscribe(HttpServletRequest request) {
        List<BParamData> subscribeData = new ArrayList<>();
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        Map<Object, Object> dataMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID);
        Map<Object, Object> paramMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID);
        List<RUserSubscribe> userSubscribes = userSubscribeService.lambdaQuery().eq(RUserSubscribe::getUserId, userId).list();
        for (RUserSubscribe userSubscribe : userSubscribes) {
            Object paramObj = paramMap.get(userSubscribe.getParamId().toString());
            BParam param;
            if (null != paramObj) {
                param = JacksonUtil.parseObject(paramObj.toString(), BParam.class);
            } else {
                param = paramService.lambdaQuery().eq(BParam::getId, userSubscribe.getParamId()).one();
            }
            Object obj = dataMap.get(userSubscribe.getParamId().toString());
            BParamData paramData = new BParamData();
            if (null != obj) {
                paramData = JacksonUtil.parseObject(obj.toString(), BParamData.class);
            }
            if (null != param && null != paramData) {
                paramData.setParaCode(param.getParaCode());
                paramData.setParaName(param.getParaName());
                subscribeData.add(paramData);
            }
        }
        return CommonResponse.success(subscribeData);
    }

}
