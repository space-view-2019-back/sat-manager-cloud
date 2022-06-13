package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.*;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.service.feign.SatAuthUserFeignService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StpUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("subscribe")
@RefreshScope
public class UserSubscribeController {
    @Autowired
    private SatAuthUserFeignService satAuthUserFeignService;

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
    private IRUserRoleService userRoleService;

    @Autowired
    private IRUserSatelliteService userSatelliteService;

    @Autowired
    private IBConstellationService constellationService;

    @Autowired
    private ISServiceLogService serviceLogService;

    @Autowired
    private IBParamRuleService paramRuleService;

    @Autowired
    private IRUserSubscribeGroupService groupService;

    @Autowired
    private IBParamDataService paramDataService;

    @Autowired
    private IBPackageService packageService;

    /**
     * 用户订阅参数信息
     *
     * @param subscribeCondition 需要订阅的参数集合
     * @return 订阅成功
     */
    @RequestMapping(value = "/saveSubscribe")
    public CommonResponse saveOrUpdate(String subscribeCondition, Long groupId, HttpServletRequest request) {
        Long userId = satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId();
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
            //保存用户参数订阅信息
            List<RUserSubscribe> subscribes = userSubscribeService.lambdaQuery().eq(RUserSubscribe::getUserId, userId).eq(RUserSubscribe::getParamId, param.getId()).list();
            if (0 == subscribes.size()) {
                userSubscribeService.saveOrUpdate(userSubscribe);
                BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, param.getSatelliteId()).one();
                paramNames.add(satellite.getCnName());
            }
        }
        /*获取用户信息以及订阅名集合,方便生成日志*/
        SUser user = userService.lambdaQuery().eq(SUser::getId, userId).one();
        //记录用户订阅日志
        UserLogInfoBO logInfo = new UserLogInfoBO(user.getId(), user.getNickname(), LocalDateTime.now(), "订阅参数: " + paramNames.toString().replaceAll("(?:\\[|null|\\]| +)", ""));
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USRE_SUBSCRIPTION, logInfo, userId, null, userId);
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        //刷新用户订阅信息redis缓存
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
    public CommonResponse subscribeSatellite(@RequestParam Long[] satellieIds, HttpServletRequest request) {
        Long userId = satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId();
        List<RUserRole> userRoleList = userRoleService.lambdaQuery().eq(RUserRole::getUserId, userId).list();
        //获取用户有权限的卫星id集合
        List<Long> satIds = new ArrayList<>();
        for (RUserRole userRole : userRoleList) {
//            satIds.add(userRole.getSatelliteId());
        }
        //用户想要订阅的卫星id集合
        List<Long> satIdss = new ArrayList<Long>();
        for (Long satellieId : satellieIds) {
            satIdss.add(satellieId);
        }
        //取交集入库 取差集返回错误消息
        List<Long> intersection = satIdss.stream().filter(item -> satIds.contains(item)).collect(Collectors.toList());
        List<RUserSatellite> userSatellites = new ArrayList<>();
        intersection.forEach(satelliteId -> {
            RUserSatellite userSatellite1 = userSatelliteService.lambdaQuery().eq(RUserSatellite::getSatelliteId, satelliteId).eq(RUserSatellite::getUserId, userId).one();
            if (null != userSatellite1) {
                return;
            }
            RUserSatellite userSatellite = new RUserSatellite();
            userSatellite.setUserId(userId);
            userSatellite.setSatelliteId(satelliteId);
            userSatellite.setIsSatelliteInfoReminder(true);
            userSatellites.add(userSatellite);
        });
        userSatelliteService.saveBatch(userSatellites);
        List<Long> reduce1 = satIdss.stream().filter(item -> !satIds.contains(item)).collect(Collectors.toList());
        if (reduce1.size() > 0) {
            List<String> list = new ArrayList<>();
            reduce1.forEach(satelliteId -> {
                BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, satelliteId).one();
                list.add(satellite.getCnName());
            });
            return CommonResponse.error("用户没有订阅卫星: " + list.toString() + "的权限");
        }
        return CommonResponse.success(" success ");
    }

    /**
     * 取消订阅参数信息
     *
     * @param userSubScribe 用户订阅参数信息
     * @return 取消订阅成功
     */
    @RequestMapping(value = "/deleteSubscribe")
    public CommonResponse<String> deleteSubscribe(@RequestBody RUserSubscribe userSubScribe) {
        /*保存订阅信息,订阅参数信息*/
        Long id = userSubScribe.getId();
        userSubscribeService.lambdaUpdate().eq(RUserSubscribe::getId, id).remove();
        //刷新用户订阅信息redis缓存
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
        //记录用户取消订阅日志
        UserLogInfoBO logInfo = new UserLogInfoBO(user.getId(), user.getNickname(), LocalDateTime.now(), "取消订阅参数: " + param.getParaName());
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USRE_SUBSCRIPTION, logInfo, userSubScribe.getId(), param.getSatelliteId(), userSubScribe.getUserId());
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        return CommonResponse.success("取消订阅成功");
    }

    /**
     * 取消订阅参数
     */
    @RequestMapping("/deleteParamSubscribe")
    public CommonResponse deleteParamSubscribe(@RequestParam Long[] paramIds, HttpServletRequest request) {
        Long userId = satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId();
        /*获取用户信息以及订阅参数信息,方便生成日志*/
        SUser user = userService.lambdaQuery().eq(SUser::getId, userId).one();
        List<String> paramNames = new ArrayList<>();
        for (Long paramId : paramIds) {
            BParam param = JacksonUtil.parseObject(redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID,
                    paramId.toString()).toString(), BParam.class);
            paramNames.add(param.getParaCode());
        }
        userSubscribeService.lambdaUpdate().eq(RUserSubscribe::getUserId, userId).in(RUserSubscribe::getParamId, paramIds).remove();
        //刷新用户订阅信息redis缓存
        List<RUserSubscribe> allUserPara = userSubscribeService.lambdaQuery().eq(RUserSubscribe::getUserId, userId).eq(RUserSubscribe::getIsParamErrorAlarm, true).list();
        Map<Long, List<RUserSubscribe>> userParamMap = allUserPara.stream().collect(Collectors.groupingBy(RUserSubscribe::getParamId));
        Map<String, String> userSubScribeMap = new HashMap<>();
        userParamMap.forEach((uId, paramList) -> {
            userSubScribeMap.put(uId.toString(), paramList.toString());
        });
        redisService.del(RedisGlobalConstant.HASH_SMC_USER_USERPARAM);
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_USER_USERPARAM, userSubScribeMap);
        //记录用户取消订阅日志
        UserLogInfoBO logInfo = new UserLogInfoBO(user.getId(), user.getNickname(), LocalDateTime.now(), "取消订阅参数: " + paramNames.toString());
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USRE_SUBSCRIPTION, logInfo, userId, null, userId);
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        return CommonResponse.success("");
    }


    /**
     * 取消订阅卫星
     */
    @RequestMapping("/deleteSatelliteSubscribe")
    public CommonResponse deleteSatelliteSubscribe(@RequestParam Long[] satelliteIds, HttpServletRequest request) {
        Long userId = satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId();
        userSatelliteService.lambdaUpdate().eq(RUserSatellite::getUserId, userId).in(RUserSatellite::getSatelliteId, satelliteIds).remove();
        userSubscribeService.lambdaUpdate().eq(RUserSubscribe::getUserId, userId).in(RUserSubscribe::getSatelliteId, satelliteIds).remove();
        //刷新用户订阅信息redis缓存
        List<RUserSubscribe> allUserPara = userSubscribeService.list();
        Map<Long, List<RUserSubscribe>> userParamMap = allUserPara.stream().collect(Collectors.groupingBy(RUserSubscribe::getUserId));
        Map<String, String> userSubscribeMap = new HashMap<>();
        userParamMap.forEach((uId, paramList) -> {
            userSubscribeMap.put(uId.toString(), paramList.toString());
        });
        redisService.del(RedisGlobalConstant.HASH_SMC_USER_USERPARAM);
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_USER_USERPARAM, userSubscribeMap);
        //记录用户取消订阅日志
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
    public CommonResponse<Object> querySubscribeInfo(String queryCondition, HttpServletRequest request) {
        QueryParamBO queryParamBO = JacksonUtil.parseObject(queryCondition, QueryParamBO.class);
        Long userId1 = Objects.requireNonNull(satAuthUserFeignService.getUserInfo(StpUtil.getToken(request))).getId();
        List<RUserRole> userRole = userRoleService.lambdaQuery().eq(RUserRole::getUserId, userId1).eq(RUserRole::getRoleId, 1).list();
        List<Long> userIds = queryParamBO.getUserIds();
        List<Long> satIds = queryParamBO.getSatelliteIds();
        List<Long> paramIds = queryParamBO.getParamIds();
        /*查询用户订阅参数*/
        if (queryParamBO.getQueryType() == 1) {
            //首先判断目前登录的人员是否是管理员身份
            /*判断是否有卫星id*/
            if (null != satIds && satIds.size() > 0) {
                if (userRole.size() > 0) {
                    //通过satId获取所有用户订阅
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
                    //如果是普通用户,仅可以查看自己的订阅信息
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
                //如果是管理员登录,则查看其他用户的订阅信息,如果是普通用户,仅可以查看自己的订阅信息
                if (userRole.size() > 0) {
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
            if (userRole.size() > 0) {
                //管理员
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
                //普通用户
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
            //此功能仅支持管理员操作
            if (userRole.size() > 0) {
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
                    //不支持此查询条件下同时传卫星id和参数id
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
    public CommonResponse<Object> viewSubscribe(Long messageId, HttpServletRequest request) {
        Long userId = satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId();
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
    public void pushUserSatelliteMsg(Long satelliteId, String title, String content) {
        BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, satelliteId).one();
        List<RUserSatellite> userSatellites = userSatelliteService.lambdaQuery().eq(RUserSatellite::getSatelliteId, satelliteId).eq(RUserSatellite::getIsSatelliteInfoReminder, true).list();
        if (CollectionUtil.isEmpty(userSatellites)) {
            return;
        }
        String userIds = "";
        for (int i = 0; i < userSatellites.size(); i++) {
            for (int j = userSatellites.size() - 1; j > i; j--) {
                if (userSatellites.get(j).getUserId().equals(userSatellites.get(i).getUserId())) {
                    userSatellites.remove(j);
                }
            }
        }
        for (int i = 0; i < userSatellites.size(); i++) {
            userIds += userSatellites.get(i).getUserId() + ",";
        }
        RUserMessage userMessage = new RUserMessage();
        userMessage.setTitle(title);
        userMessage.setType(1);
        userMessage.setMessage(content);
        userMessage.setMsgType(1);
        userMessage.setLabel(satellite.getCnName() + " " + "出入境提醒");
        WebSocketMessage msgInfo = new WebSocketMessage(WebSocketPushEnum.USER, userIds, JacksonUtil.toJsonString(userMessage));
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, msgInfo);
        userMessageService.save(userMessage);
        List<Long> ids = Arrays.stream(userIds.split(",")).map(s -> Long.parseLong(s.trim())).collect(Collectors.toList());
        RUserSubscribeMessage userSubscribe = new RUserSubscribeMessage();
        for (Long id : ids) {
            userSubscribe.setUserId(id);
            userSubscribe.setMessageId(userMessage.getId());
            userSubscribeMessageService.save(userSubscribe);
        }
    }


    /**
     * 用户未读消息
     *
     * @param request 请求
     * @return list
     */
    @RequestMapping("/userUnreadMessage")
    public CommonResponse<IPage<RUserSubscribeBO>> userUnreadMessage(Long current, Long size, HttpServletRequest request) {
        Long userId = satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId();
        Page<RUserSubscribeBO> page = new Page<>();
        page.setCurrent(current);
        page.setSize(size);
        IPage<RUserSubscribeBO> listPaging = userSubscribeMessageService.queryUnReadMessage(page, userId);
        return CommonResponse.success(listPaging);
    }

    /**
     * 用户设置消息已读
     */
    @RequestMapping("/setMessageRead")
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
     * 删除用户订阅消息
     */
    @RequestMapping("/deleteUserMessage")
    public CommonResponse deleteUserMessage(@RequestParam Long[] messageIds) {
        userMessageService.lambdaUpdate().in(RUserMessage::getId, messageIds).remove();
        userSubscribeMessageService.lambdaUpdate().in(RUserSubscribeMessage::getMessageId, messageIds).remove();
        return CommonResponse.success("success");
    }

    /**
     * 卫星订阅配置
     */
    @RequestMapping("/satSubscribeConfig")
    public CommonResponse satSubscribeConfig(@RequestParam Long[] satelliteIds, Boolean isSatelliteInfo, Boolean isParamAlarm, HttpServletRequest request) {
        Long userId = satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId();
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
    public CommonResponse paramSubscribeConfig(@RequestParam Long[] paraIds, Boolean isPushPara, Boolean isPushParamRule, HttpServletRequest request) {
        Long userId = satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId();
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
    public CommonResponse<Object> subscribableSat(HttpServletRequest request) {
        Long userId = satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId();
        List<Long> satIds = new ArrayList<>();
        List<RUserSatellite> userSatellites = userSatelliteService.lambdaQuery().eq(RUserSatellite::getUserId, userId).list();
        if (userSatellites.size() == 0) {
            return CommonResponse.success("当前用户未订阅卫星");
        }
        for (RUserSatellite userSatellite : userSatellites) {
            satIds.add(userSatellite.getSatelliteId());
        }
        List<BSatellite> satellites = satelliteService.lambdaQuery().in(BSatellite::getId, satIds).list();
        for (BSatellite satellite : satellites) {
            RUserSatellite userSatellite = userSatelliteService.lambdaQuery().eq(RUserSatellite::getSatelliteId, satellite.getId()).eq(RUserSatellite::getUserId, userId).one();
            satellite.setIsSatelliteInfoReminder(userSatellite.getIsSatelliteInfoReminder());
            satellite.setIsParamErrorAlarm(userSatellite.getIsParamErrorAlarm());
        }
        return CommonResponse.success(satellites);
    }

    /**
     * 用户有权限订阅的参数
     */
    @RequestMapping("/parasWithPermission")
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
    public CommonResponse<List<BParam>> subscribableParam(HttpServletRequest request) {
        Long userId = satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId();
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
//            else {
//                param = paramService.lambdaQuery().eq(BParam::getId, userSubscribe.getParamId()).one();
//            }
            if (null != param) {
                param.setIsParamErrorAlarm(userSubscribe.getIsParamErrorAlarm());
                param.setIsParamRuleReminder(userSubscribe.getIsParamRuleReminder());
                Object satelliteObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_BSATELLITE, param.getSatelliteId().toString());
                if (null != satelliteObj) {
                    BSatellite satellite = JacksonUtil.parseObject(satelliteObj.toString(), BSatellite.class);
                    if (null != satellite) {
                        param.setSatelliteName(satellite.getCnName());
                    }
                }
                Object paramRuleObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID, param.getId().toString());
                if (null != paramRuleObj) {
                    List<BParamRule> paramRules = JacksonUtil.parseObject(paramRuleObj.toString(), new TypeReference<List<BParamRule>>() {
                    });
                    if (paramRules.size() > 0) {
                        List<String> paramRuleDescs = new ArrayList<>();
                        for (BParamRule paramRule : paramRules) {
                            paramRuleDescs.add(paramRule.getRuleDesc());
                        }
                        param.setParamRuleDesc(paramRuleDescs.toString());
                    }
                }
                params.add(param);
            } else {
//                userSubscribeService.lambdaUpdate().eq(RUserSubscribe::getId,userSubscribe.getId()).remove();
            }
        });
        return CommonResponse.success(params);
    }

    //用户有权限订阅的卫星list
    private List<BSatellite> getsatelliteByUserRole(HttpServletRequest request) {
        Long userId = satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId();
        List<RUserRole> userRoleList = userRoleService.lambdaQuery().eq(RUserRole::getUserId, userId).list();
        List<BSatellite> satellites = new ArrayList<>();
        if (userRoleList.size() > 0) {
            userRoleList.forEach(userRole -> {
//                BSatellite satellite = satelliteService.lambdaQuery().eq(null != userRole.getSatelliteId(), BSatellite::getId, userRole.getSatelliteId()).one();
//                if (null != satellite) {
//                    BConstellation constellation = constellationService.lambdaQuery().eq(BConstellation::getId, satellite.getConstellationId()).one();
//                    satellite.setConstellation(constellation.getConstellationName());
//                    satellites.add(satellite);
//                }
            });
            satellites.stream().sorted(Comparator.comparing(BSatellite::getCnName)).collect(Collectors.toList());
            return satellites;
        } else {
            return satellites;
        }
    }

    /**
     * 设置全部消息已读
     */
    @RequestMapping("/allMessageRead")
    public CommonResponse allMessageRead(HttpServletRequest request) {
        Long userId = satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId();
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
    public CommonResponse deleteAllMessage(HttpServletRequest request) {
        Long userId = satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId();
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
    public CommonResponse saveOrUpdateGroup(String subscribeGroup, HttpServletRequest request) {
        Long userId = satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId();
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
        //重复订阅的抛异常信息,没有被订阅的入库
        if (null != paramIds && paramIds.size() > 0) {
            for (Long paramId : paramIds) {
                //防止重复订阅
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
     * @param request
     * @return
     */
    @RequestMapping("/queryAllGroup")
    public CommonResponse<Map<Long, List<RUserSubscribeGroup>>> queryAllGroup(HttpServletRequest request) {
        Long userId = satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId();
        Map<Long, List<BPackage>> packageMap = packageService.list().stream().collect(Collectors.groupingBy(BPackage::getSatelliteId));
        List<RUserSubscribeGroup> userSubscribeGroups = groupService.lambdaQuery().eq(RUserSubscribeGroup::getUserId, userId).list();
        for (RUserSubscribeGroup userSubscribeGroup : userSubscribeGroups) {
            Long groupId = userSubscribeGroup.getId();
            List<RUserSubscribe> userSubscribes = userSubscribeService.lambdaQuery().eq(RUserSubscribe::getGroupId, groupId).list();
            List<BParam> params = new ArrayList<>();
            for (RUserSubscribe userSubscribe : userSubscribes) {
                BParam param = new BParam();
                Object obj = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID, userSubscribe.getParamId().toString());
                if (null != obj) {
                    param = JacksonUtil.parseObject(obj.toString(), BParam.class);
                }
//                else {
//                    param = paramService.lambdaQuery().eq(BParam::getId, userSubscribe.getParamId()).one();
//                }
                if (null != param) {
                    BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, param.getSatelliteId()).one();
                    param.setIsSubscribed(true);
                    param.setIsCompareWithPrevious(null);
                    Object logObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_LOG_LOGS_TYPEINFO, userSubscribe.getParamId().toString());
                    if (null != logObj) {
                        List<SServiceLog> paramDataList = JacksonUtil.parseObject(logObj.toString(), new TypeReference<List<SServiceLog>>() {
                        });
                        param.setErrorCount(paramDataList.size());
                    } else {
                        param.setErrorCount(0);
                    }
                    param.setSatelliteName(satellite.getCnName());
                    String paraCode = param.getParaCode().substring(0, 2);
                    List<BPackage> packages = packageMap.get(param.getSatelliteId());
                    for (BPackage aPackage : packages) {
                        if (paraCode.equals(aPackage.getPkgCode())) {
                            param.setPackageName(aPackage.getPkgCode() + aPackage.getPkgDesc());
                        }
                    }
                    params.add(param);
                } else {
//                    userSubscribeService.lambdaUpdate().eq(RUserSubscribe::getId,userSubscribe.getId()).remove();
                }
            }
            userSubscribeGroup.setParams(params);
        }
        Map<Long, List<RUserSubscribeGroup>> map = userSubscribeGroups.stream().collect(Collectors.groupingBy(RUserSubscribeGroup::getSatelliteId));
        return CommonResponse.success(map);
    }

    /**
     * 删除订阅组信息
     *
     * @param ids
     * @return
     */
    @RequestMapping("/deleteAllGroup")
    public CommonResponse deleteAllGroup(Long[] ids) {
        for (Long id : ids) {
            groupService.lambdaUpdate().eq(RUserSubscribeGroup::getId, id).remove();
            userSubscribeService.lambdaUpdate().eq(RUserSubscribe::getGroupId, id).remove();
        }
        return CommonResponse.success("success");
    }

    /**
     * 查询所有分组
     */
    @RequestMapping("/queryGroupMsg")
    public CommonResponse<Map<Long, List<RUserSubscribeGroup>>> queryGroupMsg(HttpServletRequest request, Long satelliteId) {
        Long userId = satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId();
        List<RUserSubscribeGroup> userSubscribeGroups = groupService.lambdaQuery()
                .eq(RUserSubscribeGroup::getUserId, userId)
                .eq(RUserSubscribeGroup::getSatelliteId, satelliteId)
                .orderByAsc(RUserSubscribeGroup::getCreateTime).list();
        Map<Long, List<RUserSubscribeGroup>> groupMap = userSubscribeGroups.stream().collect(Collectors.groupingBy(RUserSubscribeGroup::getSatelliteId));
        return CommonResponse.success(groupMap);
    }

    /**
     * 取消订阅参数
     *
     * @param ids
     */
    @RequestMapping("/unSubParam")
    public CommonResponse unSubParam(Long[] ids, HttpServletRequest request) {
        Long userId = satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId();
        for (Long id : ids) {
            userSubscribeService.lambdaUpdate().eq(RUserSubscribe::getParamId, id).eq(RUserSubscribe::getUserId, userId).remove();
        }
        return CommonResponse.success("success");
    }

    /**
     * 查询最近的遥测参数参数和订阅参数最新遥测值
     */
    @RequestMapping("/queryLatestAndSubscribe")
    public CommonResponse<List<BParamData>> queryLatestAndSubscribe(HttpServletRequest request) {
        List<BParamData> subscribeData = new ArrayList<>();
        Long userId = satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId();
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
        for (int i = 0; i < 50; i++) {
            String[] keys = dataMap.keySet().toArray(new String[0]);
            Random random = new Random();
            String randomKey = keys[random.nextInt(keys.length)];
            Object paramObj = paramMap.get(randomKey);
            BParam param = JacksonUtil.parseObject(paramObj.toString(), BParam.class);
            Object obj = dataMap.get(randomKey);
            BParamData paramData = JacksonUtil.parseObject(obj.toString(), BParamData.class);
            if (null != param) {
                paramData.setParaCode(param.getParaCode());
                paramData.setParaName(param.getParaName());
            }
            subscribeData.add(paramData);
        }
        return CommonResponse.success(subscribeData);
    }
}
