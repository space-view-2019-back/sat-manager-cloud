package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.WebSocketMessage;
import com.ht.cloud.model.dto.release.QueryReleaseLogDTO;
import com.ht.cloud.model.dto.release.ReleaseLogDTO;
import com.ht.cloud.model.entity.RUserMessage;
import com.ht.cloud.model.entity.RUserSubscribeMessage;
import com.ht.cloud.model.entity.SReleaseLog;
import com.ht.cloud.model.entity.SUser;
import com.ht.cloud.model.enums.MessageTypeEnum;
import com.ht.cloud.model.enums.WebSocketPushEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 两行数相关Controller
 */
@Slf4j
@RestController
@RequestMapping("releaseLog")
public class ReleaseLogController {

    @Autowired
    private ISReleaseLogService releaseLogService;

    @Autowired
    private ISUserService userService;

    @Autowired
    private IRUserMessageService userMessageService;

    @Autowired
    private IRUserSubscribeMessageService userSubscribeMessageService;

    @Autowired
    private RocketMQService rocketMQService;


    @RequestMapping(value = "/saveOrUpdate")
    @SaCheckPermission(value = "editionPublish:manage")
    public CommonResponse<?> saveOrUpdate(@Valid @RequestBody ReleaseLogDTO dto) {
        SReleaseLog log = new SReleaseLog();
        if (ObjectUtil.isNotEmpty(dto.getId())) {
            log = releaseLogService.getById(dto.getId());
            if (ObjectUtil.isEmpty(log) || ObjectUtil.isNotEmpty(log.getReleaseUserId())) {
                return CommonResponse.error("ID错误");
            }
        } else {
            log.setInsertTime(LocalDateTime.now());
            log.setInsertUserId(StpUtil.getLoginIdAsLong());
        }
        log.setUpdateTime(LocalDateTime.now());
        log.setContent(dto.getContent());
        log.setReleaseTime(dto.getReleaseTime());
        log.setTitle(dto.getTitle());
        releaseLogService.saveOrUpdate(log);
        return CommonResponse.success();
    }


    @RequestMapping(value = "/listPage")
    @SaCheckPermission(value = "editionPublish:display")
    public CommonResponse<?> listPage(@RequestBody QueryReleaseLogDTO dto) {
        dto.setContent(StrUtil.isBlank(dto.getContent()) ? null : dto.getContent());
        dto.setTitle(StrUtil.isBlank(dto.getTitle()) ? null : dto.getTitle());
        return CommonResponse.success(releaseLogService.listPage(dto));
    }

    @RequestMapping(value = "/remove")
    @SaCheckPermission(value = "editionPublish:manage")
    public CommonResponse<?> remove(@RequestParam("id") Long id) {
        releaseLogService.removeById(id);
        return CommonResponse.success();
    }

    @RequestMapping(value = "/push")
    @SaCheckPermission(value = "editionPublish:manage")
    public CommonResponse<?> push(@RequestParam("id") Long id) {
        SReleaseLog log = releaseLogService.getById(id);
        if (ObjectUtil.isEmpty(log)) {
            return CommonResponse.error("ID不存在");
        }
        log.setUpdateTime(LocalDateTime.now());
        log.setReleaseUserId(StpUtil.getLoginIdAsLong());
        releaseLogService.updateById(log);
        asyncPushMessage(log);
        return CommonResponse.success("用户信息推送中");
    }

    private void asyncPushMessage(SReleaseLog log) {
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            LocalDateTime now = log.getUpdateTime();
            RUserMessage userMessage = new RUserMessage();
            userMessage.setMessage(log.getContent());
            userMessage.setTitle(log.getTitle());
            userMessage.setType(1);
            userMessage.setInsertTime(now);
            userMessage.setLabel("系统更新");
            userMessageService.save(userMessage);
            List<RUserSubscribeMessage> userSubscribeMessageList = new ArrayList<>();
            List<SUser> userList = userService.list();
            List<String> userIds = new ArrayList<>();
            userList.forEach(user -> {
                RUserSubscribeMessage subscribeMessage = new RUserSubscribeMessage();
                subscribeMessage.setMessageId(userMessage.getId());
                subscribeMessage.setInsertTime(now);
                subscribeMessage.setUserId(user.getId());
                userSubscribeMessageList.add(subscribeMessage);
                // 在线的用户，直接推送信息
                if (ObjectUtil.isNotEmpty(user.getLastLoginTime())
                        && ObjectUtil.isNotEmpty(StpUtil.getSessionByLoginId(user.getId(), false))) {
                    userIds.add(String.valueOf(user.getId()));
                }
            });
            userSubscribeMessageService.saveBatch(userSubscribeMessageList);
            SReleaseLog pushLog = new SReleaseLog();
            pushLog.setAliasId("R" + log.getId());
            pushLog.setReleaseTime(log.getReleaseTime());
            pushLog.setContent(log.getContent());
            pushLog.setTitle(log.getTitle());
            RUserMessage pushMsg = new RUserMessage();
            pushMsg.setMsgType(MessageTypeEnum.SYS_VERSION);
            pushMsg.setMessage(JacksonUtil.toJsonString(pushLog));
            String pushInfo = JacksonUtil.toJsonString(pushMsg);
            CollectionUtil.split(userIds, 100).forEach(pushIds -> {
                WebSocketMessage webSocketMessage = new WebSocketMessage(WebSocketPushEnum.USER, pushIds.stream().collect(Collectors.toSet()), pushInfo);
                rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, webSocketMessage);
            });
        });
    }

}