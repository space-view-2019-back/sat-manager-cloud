package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.RUserParam;
import com.ht.cloud.entity.RUserSubscribe;
import com.ht.cloud.service.IRUserMessageService;
import com.ht.cloud.service.IRUserParamService;
import com.ht.cloud.service.IRUserSubscribeService;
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
