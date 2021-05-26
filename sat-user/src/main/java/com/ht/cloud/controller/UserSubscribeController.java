package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.RUserParamBO;
import com.ht.cloud.bo.RUserSubscribeBO;
import com.ht.cloud.bo.WebSocketMessage;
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
import java.util.Date;
import java.util.List;
import java.util.Map;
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
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USRE_SUBSCRIPTION,
                "用户:" + user.getUsername() + "在 " + LocalDateTime.now() + "订阅了参数: " + param.getParaName(), userParam.getId(),
                param.getSatelliteId());
        ServiceUtil.serviceUtil.rocketMQTemplate.syncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, JacksonUtil.toJsonString(log));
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
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USRE_SUBSCRIPTION,
                "用户: " + user.getUsername() + "在 " + LocalDateTime.now() + "取消订阅参数: " + param.getParaName(), userParam.getId(),
                param.getSatelliteId());
        ServiceUtil.serviceUtil.rocketMQTemplate.syncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, JacksonUtil.toJsonString(log));
        return CommonResponse.success("取消订阅成功");
    }

    /**
     * 查询所有订阅信息
     */
    @RequestMapping("/queryAllSubscribe")
    public CommonResponse<List<RUserParamBO>> querySubscribeInfo(Long satelliteId, HttpServletRequest request) {
        //获取用户ID
        Long userId = AuthUtil.getUserInfo(request).getId();
        List<RUserParamBO> userParamList = userParamService.querySubscribeInfo(userId, satelliteId);
        return CommonResponse.success(userParamList);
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
     * @param type        消息类型  1-卫星过境  2-卫星出境
     */
    @RequestMapping("/pushUserSatelliteMsg")
    public void pushUserSatelliteMsg(Long satelliteId, Integer type) {
        Long userId = null;
        BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, satelliteId).one();
        List<RUserParam> userParamList = userParamService.lambdaQuery().eq(RUserParam::getSatelliteId, satelliteId).list();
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
        for (RUserParam rUserParam : userParamList) {
            userId = rUserParam.getUserId();
            WebSocketMessage msgInfo = new WebSocketMessage(WebSocketPushEnum.USER, userIds, "卫星" + satellite.getCnName() + (type == 1 ? "正在过境" : "正在出境"));
            ServiceUtil.serviceUtil.rocketMQTemplate.syncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, msgInfo, userId.toString());
            RUserMessage userMessage = new RUserMessage();
            userMessage.setMessage(msgInfo.getContent());
            userMessage.setTitle("卫星过境信息");
            userMessage.setType(type);
            userMessageService.save(userMessage);
        }
    }


    /**
     * 用户未读消息
     *
     * @param request
     * @return
     */
    @RequestMapping("/userUnreadMessage")
    public CommonResponse userUnreadMessage(HttpServletRequest request) {
        Long userId = AuthUtil.getUserInfo(request).getId();
        List<RUserSubscribeBO> list = userSubscribeService.queryUnReadMessage(userId);
        return CommonResponse.success(list);
    }
}
