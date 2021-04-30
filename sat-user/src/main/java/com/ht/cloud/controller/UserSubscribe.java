package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("subscribe")
@RefreshScope
public class UserSubscribe {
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
        SUser user = userService.lambdaQuery().eq(SUser::getId, userParam.getUserId()).one();
        BParam param = paramService.lambdaQuery().eq(BParam::getId, userParam.getParamId()).one();
        //记录用户登录日志
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USER_LOGIN,
                "用户:" + user.getUsername() + "在" + LocalDateTime.now() + "订阅了参数" + param.getParaName(), userParam.getId(),
                param.getSatelliteId());
        ServiceUtil.serviceUtil.rocketMQTemplate.syncSend(RocketMQGlobalConstant.TOPIC_PARAM_CHECK_DATA_MSG, log);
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
        //保存订阅信息,订阅参数信息
        Long id = userParam.getId();
        userParamService.lambdaUpdate().eq(RUserParam::getId, id).remove();
        SUser user = userService.lambdaQuery().eq(SUser::getId, userParam.getUserId()).one();
        BParam param = paramService.lambdaQuery().eq(BParam::getId, userParam.getParamId()).one();
        //记录用户登录日志
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USER_LOGIN,
                "用户:" + user.getUsername() + "在" + LocalDateTime.now() + "取消订阅了参数 " + param.getParaName(), userParam.getId(),
                param.getSatelliteId());
        ServiceUtil.serviceUtil.rocketMQTemplate.syncSend(RocketMQGlobalConstant.TOPIC_PARAM_CHECK_DATA_MSG, log);
        return CommonResponse.success("取消订阅成功");
    }

    /**
     * 查询所有订阅信息
     */
    @RequestMapping("/queryAllSubscribe")
    public CommonResponse<List<RUserParam>> queryAllSubscribe(Long userId) {
        List<RUserParam> userParamList = userParamService.lambdaQuery().eq(RUserParam::getUserId, userId).orderByAsc(RUserParam::getId).list();
        return CommonResponse.success(userParamList);
    }

    /**
     * 用户查看订阅信息,记录用户查看信息时间
     */
    @RequestMapping(value = "/viewSubscribe", method = {RequestMethod.POST})
    public CommonResponse<Object> viewSubscribe(@RequestBody RUserSubscribe userSubscribe) {
        Date date = new Date();
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        userSubscribe.setReadTime(LocalDateTime.parse(format.format(date)));
        userSubscribeService.lambdaUpdate().eq(RUserSubscribe::getMessageId, userSubscribe.getMessageId()).update(userSubscribe);
        return CommonResponse.success();
    }
}
