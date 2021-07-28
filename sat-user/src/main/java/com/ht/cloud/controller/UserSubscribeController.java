package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.bo.*;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("subscribe")
@RefreshScope
public class UserSubscribeController {
    @Autowired
    IRUserParamService userParamService;
    @Autowired
    IRUserMessageService userMessageService;
    @Autowired
    IRUserSubscribeService userSubscribeService;
    @Autowired
    ISUserService userService;
    @Autowired
    IBParamService paramService;
    @Autowired
    IBSatelliteService satelliteService;
    @Autowired
    IRedisService redisService;
    @Autowired
    IRUserRoleService userRoleService;

    /**
     * 用户订阅信息
     *
     * @param userParam 用户订阅参数信息
     * @return 订阅成功
     */
    @RequestMapping(value = "/saveSubscribe", method = {RequestMethod.POST})
    public CommonResponse<String> saveOrUpdate(@RequestBody RUserParam userParam) {
        //保存订阅信息,订阅参数信息
        userParamService.saveOrUpdate(userParam);
        //刷新用户订阅信息redis缓存
        List<RUserParam> allMenu = userParamService.lambdaQuery().eq(RUserParam::getUserId, userParam.getUserId()).list();
        Map<Long, List<RUserParam>> userParamMap = allMenu.stream().collect(Collectors.groupingBy(RUserParam::getUserId));
        userParamMap.forEach((uId, paramList) -> {
            redisService.hSet(RedisGlobalConstant.HASH_SMC_USER_USERPARAM, uId.toString(), JacksonUtil.toJsonString(paramList));
        });
        /*获取用户信息以及订阅参数信息,方便生成日志*/
        SUser user = userService.lambdaQuery().eq(SUser::getId, userParam.getUserId()).one();
        BParam param = JacksonUtil.parseObject(redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID,
                userParam.getParamId().toString()).toString(), BParam.class);
        //记录用户订阅日志
        UserLogInfoBO logInfo = new UserLogInfoBO(user.getId(), user.getNickname(), LocalDateTime.now(), "订阅参数: " + param.getParaName());
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USRE_SUBSCRIPTION, logInfo, userParam.getId(),
                param.getSatelliteId());
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        return CommonResponse.success("订阅成功");
    }


    /**
     * 取消订阅参数信息
     *
     * @param userParam 用户订阅参数信息
     * @return 取消订阅成功
     */
    @RequestMapping(value = "/deleteSubscribe")
    public CommonResponse<String> deleteSubscribe(@RequestBody RUserParam userParam) {
        /*保存订阅信息,订阅参数信息*/
        Long id = userParam.getId();
        userParamService.lambdaUpdate().eq(RUserParam::getId, id).remove();
        //刷新用户订阅信息redis缓存
        List<RUserParam> allMenu = userParamService.lambdaQuery().eq(RUserParam::getUserId, userParam.getUserId()).list();
        Map<Long, List<RUserParam>> userParamMap = allMenu.stream().collect(Collectors.groupingBy(RUserParam::getUserId));
        userParamMap.forEach((uId, paramList) -> {
            redisService.hSet(RedisGlobalConstant.HASH_SMC_USER_USERPARAM, uId.toString(), JacksonUtil.toJsonString(paramList));
        });
        /*获取用户信息以及订阅参数信息,方便生成日志*/
        SUser user = userService.lambdaQuery().eq(SUser::getId, userParam.getUserId()).one();
        BParam param = JacksonUtil.parseObject(redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID,
                userParam.getParamId().toString()).toString(), BParam.class);
        //记录用户取消订阅日志
        UserLogInfoBO logInfo = new UserLogInfoBO(user.getId(), user.getNickname(), LocalDateTime.now(), "取消订阅参数: " + param.getParaName());
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USRE_SUBSCRIPTION, logInfo, userParam.getId(), param.getSatelliteId(), userParam.getUserId());
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        return CommonResponse.success("取消订阅成功");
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
        Long userId1 = Objects.requireNonNull(AuthUtil.getUserInfo(request)).getId();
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
                    Map<Long, Map<Long, List<BParam>>> userParam = new HashMap<>();
                    if (CollectionUtil.isNotEmpty(userIds) && userIds.size() > 0) {
                        for (Long userId : userIds) {
                            List<RUserParam> userParams = new ArrayList<>();
                            for (Long satId : satIds) {
                                List<RUserParam> userParamList = userParamService.lambdaQuery().eq(RUserParam::getSatelliteId, satId).eq(RUserParam::getUserId, userId).list();
                                userParams.addAll(userParamList);
                            }
                            Map<Long, Map<Long, List<BParam>>> userParamDetail = getUserParamDetail(userParams, userId);
                            userParam.putAll(userParamDetail);
                        }
                        return CommonResponse.success(userParam);
                    } else {
                        List<RUserParam> userParams = new ArrayList<>();
                        for (Long satId : satIds) {
                            List<RUserParam> userParamList = userParamService.lambdaQuery().eq(RUserParam::getSatelliteId, satId).eq(RUserParam::getUserId, userId1).list();
                            userParams.addAll(userParamList);
                        }
                        Map<Long, Map<Long, List<BParam>>> userParamDetail = getUserParamDetail(userParams, userId1);
                        userParam.putAll(userParamDetail);
                    }
                    return CommonResponse.success(userParam);
                } else {
                    //如果是普通用户,仅可以查看自己的订阅信息
                    List<RUserParam> userParams = new ArrayList<>();
                    for (Long satId : satIds) {
                        List<RUserParam> userPar = userParamService.lambdaQuery().eq(RUserParam::getUserId, userId1).eq(RUserParam::getSatelliteId, satId).list();
                        userParams.addAll(userPar);
                    }
                    Map<Long, Map<Long, List<BParam>>> userParamDetail = getUserParamDetail(userParams, userId1);
                    return CommonResponse.success(userParamDetail);
                }
            } else {
                Map<Long, Map<Long, List<BParam>>> userParam = new HashMap<>();
                //如果是管理员登录,则查看其他用户的订阅信息,如果是普通用户,仅可以查看自己的订阅信息
                if (userRole.size() > 0) {
                    if (CollectionUtil.isNotEmpty(userIds) && userIds.size() > 0) {
                        for (Long userId : userIds) {
                            Map<Long, Map<Long, List<BParam>>> maps = generateParamMap(userId);
                            userParam.putAll(maps);
                        }
                        return CommonResponse.success(userParam);
                    } else {
                        userParam = generateParamMap(userId1);
                        return CommonResponse.success(userParam);
                    }
                } else {
                    userParam = generateParamMap(userId1);
                    return CommonResponse.success(userParam);
                }
            }
        } else if (queryParamBO.getQueryType() == 2) {
            /*用户订阅卫星信息*/
            if (userRole.size() > 0) {
                //管理员
                if (CollectionUtil.isNotEmpty(userIds) && userIds.size() > 0) {
                    Map<Long, List<BSatellite>> userSatMap = new HashMap<>();
                    for (Long userId : userIds) {
                        List<Long> satelliteIds = userParamService.querySatelliteIds(userId);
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
                    List<Long> satelliteIds = userParamService.querySatelliteIds(userId1);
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
                List<Long> satelliteIds = userParamService.querySatelliteIds(userId1);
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
                if (CollectionUtil.isNotEmpty(satIds) && satIds.size() > 0 && paramIds.size() == 0) {
                    Map<Long, List<SUser>> satUserMap = new HashMap<>();
                    List<Long> satelliteIds = queryParamBO.getSatelliteIds();
                    for (Long satelliteId : satelliteIds) {
                        List<RUserParam> userSatList = userParamService.queryUserSat(satelliteId);
                        List<SUser> users = new ArrayList<>();
                        for (RUserParam userParam : userSatList) {
                            SUser user = userService.lambdaQuery().eq(SUser::getId, userParam.getUserId()).one();
                            user.setPassword(null);
                            users.add(user);
                        }
                        satUserMap.put(satelliteId, users);
                    }
                    return CommonResponse.success(satUserMap);
                } else if (CollectionUtil.isEmpty(satIds) || 0 == satIds.size() && CollectionUtil.isNotEmpty(paramIds) && paramIds.size() > 0) {
                    /*卫星id为空 参数id不为空,则查询参数被订阅信息*/
                    Map<Long, List<SUser>> map = new HashMap<>();
                    for (Long paramId : paramIds) {
                        List<SUser> users = new ArrayList<>();
                        List<RUserParam> userParams = userParamService.lambdaQuery().eq(RUserParam::getParamId, paramId).list();
                        for (RUserParam userParam : userParams) {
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
     * @param userParams 用户参数
     * @param userId     用户id
     * @return 用户参数信息详情
     */
    public Map<Long, Map<Long, List<BParam>>> getUserParamDetail(List<RUserParam> userParams, Long userId) {
        List<BParam> params = new ArrayList<>();
        for (RUserParam userParam : userParams) {
            Object object = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID, String.valueOf(userParam.getParamId()));
            BParam param = JacksonUtil.parseObject(object.toString(), BParam.class);
            params.add(param);
        }
        Map<Long, Map<Long, List<BParam>>> userParamMap = new HashMap<>();
        Map<Long, List<BParam>> satelliteParams = params.stream().collect(Collectors.groupingBy(BParam::getSatelliteId));
        userParamMap.put(userId, satelliteParams);
        return userParamMap;
    }

    /**
     * 组装map
     *
     * @param userId 用户id
     * @return map
     */
    public Map<Long, Map<Long, List<BParam>>> generateParamMap(Long userId) {
        List<RUserParam> userPar = userParamService.lambdaQuery().eq(RUserParam::getUserId, userId).list();
        return getUserParamDetail(userPar, userId);
    }


    /**
     * 记录用户查看订阅信息时间
     */
    @RequestMapping(value = "/viewSubscribe", method = {RequestMethod.POST})
    public CommonResponse<Object> viewSubscribe(@RequestBody RUserSubscribe userSubscribe) {
        Date date = new Date();
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        userSubscribe.setReadTime(LocalDateTime.parse(format.format(date)));
        userSubscribeService.lambdaUpdate().eq(RUserSubscribe::getMessageId, userSubscribe.getMessageId()).update(userSubscribe);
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
        List<RUserParam> userParamList = userParamService.lambdaQuery().eq(RUserParam::getSatelliteId, satelliteId).eq(RUserParam::getIsSatelliteEntryReminder,true).list();
        if (CollectionUtil.isEmpty(userParamList)) {
            return;
        }
        String userIds = "";
        for (int i = 0; i < userParamList.size(); i++) {
            for (int j = userParamList.size() - 1; j > i; j--) {
                if (userParamList.get(j).getUserId().equals(userParamList.get(i).getUserId())) {
                    userParamList.remove(j);
                }
            }
        }
        for (int i = 0; i < userParamList.size(); i++) {
            userIds += userParamList.get(i).getUserId() + ",";
        }
        RUserMessage userMessage = new RUserMessage();
        userMessage.setTitle(title);
        userMessage.setType(1);
        userMessage.setMessage(content);
        userMessage.setLable(satellite.getCnName() + " " + "出入境提醒");
        WebSocketMessage msgInfo = new WebSocketMessage(WebSocketPushEnum.USER, userIds, JacksonUtil.toJsonString(userMessage));
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, msgInfo);
        userMessageService.save(userMessage);
        List<Long> ids = Arrays.stream(userIds.split(",")).map(s -> Long.parseLong(s.trim())).collect(Collectors.toList());
        RUserSubscribe userSubscribe = new RUserSubscribe();
        for (Long id : ids) {
            userSubscribe.setUserId(id);
            userSubscribe.setMessageId(userMessage.getId());
            userSubscribeService.save(userSubscribe);
        }
    }


    /**
     * 用户未读消息
     *
     * @param request 请求
     * @return list
     */
    @RequestMapping("/userUnreadMessage")
    public CommonResponse<List<RUserSubscribeBO>> userUnreadMessage(HttpServletRequest request) {
        Long userId = AuthUtil.getUserInfo(request).getId();
        List<RUserSubscribeBO> list = userSubscribeService.queryUnReadMessage(userId);
        return CommonResponse.success(list);
    }

    /**
     * 用户设置消息已读
     */
    @RequestMapping("/userReadMsg")
    public CommonResponse userReadMsg(Long[] messageIds) {
        List<RUserSubscribe> userSubscribes = userSubscribeService.lambdaQuery().in(RUserSubscribe::getMessageId, messageIds).list();
        for (RUserSubscribe userSubscribe : userSubscribes) {
            userSubscribe.setReadTime(LocalDateTime.now());
        }
        userSubscribeService.lambdaUpdate().in(RUserSubscribe::getMessageId, messageIds).remove();
        userSubscribeService.saveBatch(userSubscribes);
        return CommonResponse.success("success");
    }

    /**
     * 删除用户订阅消息
     */
    @RequestMapping("/deleteUserMessage")
    public CommonResponse deleteUserMessage(Long[] messageIds) {
        userMessageService.lambdaUpdate().in(RUserMessage::getId, messageIds).remove();
        userSubscribeService.lambdaUpdate().in(RUserSubscribe::getMessageId, messageIds).remove();
        return CommonResponse.success("success");
    }

    /**
     * 卫星订阅配置
     */
    @RequestMapping("/satSubscribeConfig")
    public CommonResponse satSubscribeConfig(Long [] satelliteIds,Boolean isPushSat,Boolean isPushPara,HttpServletRequest request){
        Long userId = AuthUtil.getUserInfo(request).getId();
        List<RUserParam> userParams = userParamService.lambdaQuery().in(RUserParam::getSatelliteId,satelliteIds).eq(RUserParam::getUserId,userId).list();
        userParams.forEach(userParam -> {
            if (null != isPushSat){
                userParam.setIsSatelliteEntryReminder(isPushSat);
            }
            if (null != isPushPara){
                userParam.setIsParamErrorAlarm(isPushPara);
            }
        });
        userParamService.lambdaUpdate().eq(RUserParam::getUserId,userId).in(RUserParam::getSatelliteId,satelliteIds).remove();
        userParamService.saveBatch(userParams);
        //刷新用户订阅参数redis缓存

        return CommonResponse.success("卫星订阅配置修改成功");
    }

    /**
     * 参数订阅配置
     */
    @RequestMapping("/paramSubscribeConfig")
    public CommonResponse paramSubscribeConfig(Long [] paraIds,Boolean isPushSat,Boolean isPushPara,Boolean isParamRulePush,HttpServletRequest request){
        Long userId = AuthUtil.getUserInfo(request).getId();
        List <RUserParam> userParams = userParamService.lambdaQuery().eq(RUserParam::getUserId,userId).in(RUserParam::getParamId,paraIds).list();
        userParams.forEach(userParam -> {
            if (null != isPushSat){
                userParam.setIsSatelliteEntryReminder(isPushSat);
            }
            if (null != isPushPara){
                userParam.setIsParamErrorAlarm(isPushPara);
            }
            if (isParamRulePush){
                userParam.setIsParamRulePush(isParamRulePush);
            }
        });
        userParamService.lambdaUpdate().eq(RUserParam::getUserId,userId).in(RUserParam::getParamId,paraIds).remove();
        userParamService.saveBatch(userParams);
        return CommonResponse.success("参数订阅配置修改成功");
    }
}
