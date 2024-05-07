package com.ht.cloud.consumer;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.cache.CacheManager;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.factory.CheckThreadFactory;
import com.ht.cloud.factory.HealthCheckMessageThreadPoolSingleton;
import com.ht.cloud.model.bo.CheckSubscribe;
import com.ht.cloud.model.bo.DingTalkMessage;
import com.ht.cloud.model.bo.HealthCheckMessageBO;
import com.ht.cloud.model.bo.WebSocketMessage;
import com.ht.cloud.model.bo.watch.DingHandleConfigDTO;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.DelayFlagEnum;
import com.ht.cloud.model.enums.DingTalkLogEnum;
import com.ht.cloud.model.enums.WebSocketPushEnum;
import com.ht.cloud.model.vo.ParamHealthCheckResult;
import com.ht.cloud.model.vo.TelemetryParseConfig;
import com.ht.cloud.service.*;
import com.ht.cloud.service.feign.SatBasicFeignService;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.support.MessageBuilder;

import java.sql.Timestamp;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description: BParamData健康判读数据消费类
 * @author: JiachengLai
 * @create: 2021-03-31
 **/
@Slf4j
public class HealthCheckConsumer {
    private static final int PARAM_ERROR_HISTORY_EXPIRE_SECOND = 3600;

    public static void consume(HealthCheckMessageBO message) {
        try {
            TimerUtil.begin("健康判读消费");
            /* 判断实遥是否需要进行校时 */
            Long timeOffset = calculateTimeOffset(message);
            /* 处理遥测帧 */
            handleFrameData(message, timeOffset);
            /* 处理遥测包 */
            handlePackageDataList(message, timeOffset);
            TimerUtil.finish("健康判读消费");
        } catch (Exception e) {
            log.error("遥测帧健康判读失败！", e);
            e.printStackTrace();
        }
    }

    private static Long calculateTimeOffset(HealthCheckMessageBO message) {
        long durationSec = DateUtil.durationSeconds(message.getSatelliteTime(), message.getFrameInsertTime());
        //使用一周的时间判定
        if (durationSec >= 604800) {
            // 星时与插入时间间隔大于半年则视为星时错误，进行校时操作
            return durationSec;
        }
        return null;
    }

    /**
     * 处理遥测帧
     */
    private static void handleFrameData(HealthCheckMessageBO message, Long timeOffset) {
        BFrameData frameData = message.getFrameData();
        if (frameData == null) {
            return;
        }
        if (timeOffset != null) {
            // 若需要校时则设置校时星时
            frameData.setCorrectedSatelliteTime(message.getFrameInsertTime());
        }
        // 将遥测帧推送到缓存与入库
        saveFrameData(frameData);
    }

    private static void handlePackageDataList(HealthCheckMessageBO message, Long timeOffset) {
        /* 判断是否存在遥测包 */
        List<BPackageData> packageDataList = message.getPackageDataList();
        if (CollectionUtil.isEmpty(packageDataList)) {
            return;
        }

        /* 获取基本属性 */
        TelemetryParseConfig parseConfig = message.getParseConfig();
        Timestamp frameInsertTime = message.getFrameInsertTime();

        /* 处理包数据 */
        List<BPackageData> pgPackageDataList = Collections.synchronizedList(new ArrayList<>());
        List<BPackageData> tdPackageDataList = Collections.synchronizedList(new ArrayList<>());
        /* 缓存新进值 */
        packageDataList.forEach(packageData -> CacheManager.cacheCurrentParamData(SystemGlobalConstant.SYS_USER_ID, packageData.getParamDataList()));
        CountDownLatch countDownLatch = new CountDownLatch(packageDataList.size());
        packageDataList.forEach(packageData ->
                CachedThreadPoolSingleton.getInstance().execute(() -> {
                    try {
                        /* 星时校准 */
                        Boolean correctSuccess = correctSatelliteTime(packageData, frameInsertTime, timeOffset);
                        if (!correctSuccess) {
                            // 星时校正失败无需进行后续步骤
                            return;
                        }
                        /* 参数判读 */
                        paramDataHealthCheck(parseConfig, packageData);
                        /* 待入库遥测包归类 */
                        packageData.setParamDataList(null);
                        packageData.setBPackage(null);
                        if (packageData.getCorrectedSatelliteTime() == null) {
                            tdPackageDataList.add(packageData);
                        } else {
                            pgPackageDataList.add(packageData);
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    } finally {
                        countDownLatch.countDown();
                    }
                }));
        ThreadUtil.safeAwait(countDownLatch);

        /* 遥测包入库 */
        savePackageDataToPG(pgPackageDataList);
        savePackageDataToTD(tdPackageDataList);
    }

    private static void updateParamDataRedisCache(List<BParamData> paramDataList) {
        /* 将新进值放入Redis */
        Map<String, String> paramIdParamDataJsonMap = paramDataList.stream()
                .collect(Collectors.toMap(e -> e.getParamId().toString(), JacksonUtil::toJsonString, (e1, e2) -> e2));
        SpringUtil.getBean(IRedisService.class)
                .hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramIdParamDataJsonMap);
    }

    /**
     * @return true-校时成功 false-校时失败
     */
    private static Boolean correctSatelliteTime(BPackageData packageData, Timestamp frameInsertTime, Long timeRange) {
        boolean delayFlag = packageData.getDelayFlagEnum() == DelayFlagEnum.DELAYED;

        /* 实时遥测包星时校准 */
        if (!delayFlag) {
            if (timeRange == null) {
                // 无需校时，直接返回
                return true;
            }
            // 需要校时，加上偏移量（不直接设为frameInsertTime的原因是可能存在上一帧实时遗留包）
            Timestamp satelliteTime = packageData.getSatelliteTime();
            Timestamp correctedSatelliteTime = DateUtil.plusSeconds(satelliteTime, timeRange);
            packageData.setCorrectedSatelliteTime(correctedSatelliteTime);
            log.info("实时遥测{}包已进行星时校准,原:{},当前:{}",
                    packageData.getBPackage().getPkgDesc(),
                    DateUtil.format(satelliteTime, "yyyy-MM-dd HH:mm:ss.SSS"),
                    DateUtil.format(correctedSatelliteTime, "yyyy-MM-dd HH:mm:ss.SSS")
            );
            return true;
        }

        /* 延遥包星时校准 */
        Timestamp satelliteTime = packageData.getSatelliteTime();
        if (DateUtil.durationDays(packageData.getSatelliteTime(), frameInsertTime) >= 7) {
            // 延遥星时错误，需要校时
            if (timeRange == null) {
                // 实遥正常，延遥错误，无法校时
                return false;
            }
            /* 利用实遥星时偏移量去校正延遥星时 */
            Timestamp correctedSatelliteTime = DateUtil.plusSeconds(satelliteTime, timeRange);
            // 校准后延遥星时大于当前时间3分钟,忽略此条数据不入库
            if (DateUtil.plusMinutes(new Timestamp(System.currentTimeMillis()), 3).toInstant().isBefore(correctedSatelliteTime.toInstant())) {
                log.error("校准后延遥星时大于当前时间3分钟，已舍弃！");
                return false;
            }
            packageData.setCorrectedSatelliteTime(correctedSatelliteTime);
            log.info("延时遥测包{}已进行星时校准,原:{},当前:{}",
                    packageData.getBPackage().getPkgDesc(),
                    DateUtil.format(satelliteTime, "yyyy-MM-dd HH:mm:ss.SSS"),
                    DateUtil.format(correctedSatelliteTime, "yyyy-MM-dd HH:mm:ss.SSS"));
            return true;
        }
        return true;
    }

    private static void paramDataHealthCheck(TelemetryParseConfig parseConfig, BPackageData packageData) {
        /* 延遥数据不更新Redis缓存、不健康判读、不推送WebSocket */
        boolean delayFlag = packageData.getDelayFlagEnum() == DelayFlagEnum.DELAYED;
        if (delayFlag) {
            return;
        }
        /* 遥测参数数据为空则不更新 */
        List<BParamData> paramDataList = packageData.getParamDataList();
        if (CollectionUtil.isEmpty(paramDataList)) {
            return;
        }

        /* 生成数据存储Collection */
        List<WebSocketMessage> paramDataWebSocketMessages = Collections.synchronizedList(new ArrayList<>()); // 推送到页面的实时遥测参数
        List<RUserMessage> userMessageList = Collections.synchronizedList(new ArrayList<>()); // 需入库的用户消息
        /* 将需要健康判读的当前遥测包数据置入Redis */
        Boolean healthCheckFlag = parseConfig.getHealthCheck();
        if (healthCheckFlag) {
            updateParamDataRedisCache(paramDataList);
        }

        /* 开始进行健康判读 */
        BSatellite satellite = CacheManager.getSatellite(packageData.getBPackage().getSatelliteId());
        TimerUtil.begin("参数判读");
        paramDataList.forEach(paramData -> {
            try {
                /* 不需要判读直接推WebSocket */
                ParamHealthCheckResult paramHealthCheckResult = ParamHealthCheckResult.empty();
                if (healthCheckFlag) {
                    /* 健康状态判读 */
                    paramHealthCheckResult = SpringUtil.getBean(IBWatchRuleService.class).healthCheck(SystemGlobalConstant.SYS_USER_ID, paramData);
                }
                /* 记录推送到websocket的信息 */
                if (parseConfig.getPushByWebsocket()) {
                    paramDataWebSocketMessages.add(new WebSocketMessage(WebSocketPushEnum.PARAM, paramData.getParamId().toString(), JacksonUtil.toJsonString(paramData)));
                }
                /* 参数无异常直接返回 */
                if (!paramHealthCheckResult.hasError()) {
                    return;
                }
                /* 需要推送钉钉和用户消息,则生成对应的消息 */
                paramHealthCheckResult.getErrorRuleList().stream()
                        .forEach(handleWatchRule -> {
                            //按表达式进行消息去重（用关联的错误参数源码值拼接）
                            handleWatchRule.tranJoinParamData();
                            String messageKey = handleWatchRule.getFormula(), messageValue = handleWatchRule.getRuleTitle();
                            if (!CacheManager.containsParamErrorMessage(SystemGlobalConstant.SYS_USER_ID, messageKey, messageValue)) {
                                /* 若不存在历史报错值 或 当前参数源码值不等于历史报错值，则报错 */
                                StringBuilder msgBuilder = new StringBuilder(MarkdownUtil.boldContent(handleWatchRule.getRuleTitle())).append(MarkdownUtil.LINE_BREAK);
                                msgBuilder.append(String.format("星上时间：%s", DateUtil.formatByDefault(paramData.getSatelliteTime()))).append(MarkdownUtil.LINE_BREAK);
                                msgBuilder.append(String.format("判读次数：%s", handleWatchRule.getValidCount())).append(MarkdownUtil.LINE_BREAK);
                                msgBuilder.append(String.format("%s判读公式：%s", (handleWatchRule.getFormulaResult() ? "" : "不") + "满足", handleWatchRule.getCodeFormula())).append(MarkdownUtil.LINE_BREAK);
                                msgBuilder.append("参数详情：").append(MarkdownUtil.LINE_BREAK);
                                handleWatchRule.getJoinParamDataList().stream().map(item -> item.dingErrorMsg()).forEach(errorMsg -> {
                                    msgBuilder.append(errorMsg).append(MarkdownUtil.LINE_BREAK);
                                });
                                String errorMsg = msgBuilder.toString();
                                RUserMessage userMessage = new RUserMessage(2, handleWatchRule.getRuleTitle(), errorMsg, JacksonUtil.toJsonString(handleWatchRule.getJoinParamIdList()), satellite, null);
                                userMessageList.add(userMessage);
                                DingHandleConfigDTO dingHandleConfigDTO = handleWatchRule.getHandleConfig().getDingHandleConfig();
                                userMessage.setDingHandleConfig(dingHandleConfigDTO);
                                CacheManager.putParamErrorMessage(SystemGlobalConstant.SYS_USER_ID, messageKey, messageValue);
                            }
                        });
            } catch (Exception e) {
                log.error(String.format("卫星[%s]实时遥测参数[%s]健康判读异常",
                        satellite.getCnName(),
                        CacheManager.getBParam(paramData.getParamId()).getParaCode()), e);
            }
        });
        TimerUtil.finish("参数判读");
        // 参数数据推送至MQ转发至前端
        pushParamDataMessageToWebSocket(paramDataWebSocketMessages);
        if (CollectionUtil.isNotEmpty(userMessageList)) {
            HealthCheckMessageThreadPoolSingleton.getInstance().execute(() -> {
                // 处理用户消息（推送到钉钉、推送给系统用户）
                try {
                    handleUserMessageList(userMessageList, parseConfig.getTelemetryPlanId());
                } catch (Exception e) {
                    log.error("报警消息推送到钉钉系统用户异常！");
                    e.printStackTrace();
                }
            });
        }
    }

    /**
     * 触发判读订阅
     *
     * @param param          当前参数
     * @param subscribeIdSet 参数关联的订阅规则id
     */
    private static void triggerCheckSubscribe(BParam param, Set<Object> subscribeIdSet) {
        String paramId = param.getId().toString();
        String paraName = param.getParaName();
        /* 触发判读订阅线程 */
        subscribeIdSet.forEach(subscribeId -> {
            String subscribeIdStr = subscribeId.toString();
            Long subscribeIdLong = Long.valueOf(subscribeIdStr);
            CheckSubscribe subscribe = CheckThreadFactory.getCheckSubscribe(subscribeIdLong);
            if (ObjectUtil.isNull(subscribe)) {
                log.warn("检测到参数关联到了不存在的订阅id({})，已移除关联！", subscribeIdStr);
                CheckThreadFactory.cancelParamSubscribeConnection(paramId, subscribeIdStr);
            } else {
                log.info("检测到遥测参数“{}”,存在判读订阅“{}”，已触发！", paraName, subscribe.getDescription());
                CheckThreadFactory.triggerCheckThread(subscribeIdLong);
            }
        });
    }

    /**
     * 将健康判读完成的参数推送至前端
     */
    private static void pushParamDataMessageToWebSocket(List<WebSocketMessage> paramDataListToPush) {
        if (CollectionUtil.isEmpty(paramDataListToPush)) {
            return;
        }
        SpringUtil.getBean(IRocketMQService.class).asyncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, paramDataListToPush);
    }

    /**
     * 将遥测帧List先放入Redis，由脚本完成Redis同步数据到TD
     */
    private static void saveFrameData(BFrameData frameData) {
        if (frameData == null) {
            return;
        }
        /* 将frameData置入圈次帧缓存中，用于前端查看实时遥测帧质量图 */
        CacheManager.appendTaskFrameData(frameData.getTaskId(), frameData);

        /* 将frameData置入数据同步队列 */
        Timestamp correctedSatelliteTime = frameData.getCorrectedSatelliteTime();
        if (correctedSatelliteTime == null) {
            // 若未进行星时校准，将数据录入TDengine
            SpringUtil.getBean(IRocketMQService.class).syncSendOrderly(RocketMQGlobalConstant.TOPIC_TDENGINE_FRAME_DATA_SAVE_MSG, frameData);
        } else {
            // 若未进行星时校准，将数据录入PostgreSQL
            SpringUtil.getBean(IRocketMQService.class).syncSendOrderly(RocketMQGlobalConstant.TOPIC_POSTGRESQL_FRAME_DATA_SAVE_MSG, frameData);
        }
    }

    private static void savePackageDataToTD(List<BPackageData> packageDataList) {
        if (CollectionUtil.isEmpty(packageDataList)) {
            return;
        }
        /* 将BPackageData置入数据同步队列 */
        SpringUtil.getBean(IRocketMQService.class)
                .syncBatchSendOrderly(
                        RocketMQGlobalConstant.TOPIC_TDENGINE_PACKAGE_DATA_SAVE_MSG,
                        packageDataList.stream()
                                .map(e -> {
                                    e.setBPackage(null);
                                    e.setParamDataList(null);
                                    return MessageBuilder.withPayload(JacksonUtil.toJsonString(e)).build();
                                })
                                .toList()
                );
    }

    private static void savePackageDataToPG(List<BPackageData> packageDataList) {
        if (CollectionUtil.isEmpty(packageDataList)) {
            return;
        }
        /* 将BPackageData置入数据同步队列 */
        SpringUtil.getBean(IRocketMQService.class)
                .syncBatchSendOrderly(
                        RocketMQGlobalConstant.TOPIC_POSTGRESQL_PACKAGE_DATA_SAVE_MSG,
                        packageDataList.stream()
                                .map(e -> {
                                    e.setBPackage(null);
                                    e.setParamDataList(null);
                                    return MessageBuilder.withPayload(JacksonUtil.toJsonString(e)).build();
                                })
                                .toList()
                );
    }

    /**
     * 处理用户消息（推送到钉钉、推送给系统用户）
     */
    private static void handleUserMessageList(List<RUserMessage> userMessageListToSave, Long telemetryPlanIdId) {

        BSatellite satellite = userMessageListToSave.get(0).getSatellite();
        userMessageListToSave.forEach(item -> item.setTitle(satellite.getCnName() + "_" + item.getTitle()));
        /* 用户消息入库 */
        SpringUtil.getBean(IRUserMessageService.class).saveBatch(userMessageListToSave);
        // 圈次标识错误，有效期三天
        SpringUtil.getBean(IRedisService.class).set(String.format(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_TELEMETRY_PLAN_ERROR, telemetryPlanIdId), Boolean.FALSE.toString(), 60 * 60 * 24 * 3);
        List<DingTalkMessage> dingMessageList = new ArrayList<>(); // 推送钉钉消息
        List<WebSocketMessage> userMsgList = new ArrayList<>(); // 推送给用户的消息
        List<RUserSubscribeMessage> addUserSubscribeList = new ArrayList<>(); // 需要保存的用户订阅消息

        List<SUser> pushUserList = SpringUtil.getBean(SatBasicFeignService.class).getUserIdsByCode(satellite.getId(), Collections.singletonList("screen")).getInfo();
        Map<Long, String> mobileMap = SpringUtil.getBean(ISUserService.class).lambdaQuery().select(SUser::getId, SUser::getMobile)
                .isNotNull(SUser::getMobile).list().stream()
                .collect(Collectors.toMap(SUser::getId, SUser::getMobile, (e1, e2) -> e2));

        for (RUserMessage currMsg : userMessageListToSave) {
            String message = currMsg.getMessage();

            if (currMsg.getDingHandleConfig().isOpen()) {
                /* 生成钉钉消息对象 */
                List<Long> personList = currMsg.getDingHandleConfig().getPersonList();
                DingTalkMessage dingMsg = transToDingTalkMessage(currMsg.getSatellite(), message,
                        CollectionUtil.isEmpty(personList) ? new ArrayList<>() :
                                personList.stream().map(item -> mobileMap.get(item)).collect(Collectors.toList()));
                dingMessageList.add(dingMsg);
            }
            /* 查询参数订阅者,如果参数有用户订阅,通过webSocket将信息推送给用户 */
            if (CollectionUtil.isEmpty(pushUserList)) {
                continue;
            }
            pushUserList.forEach(user -> {
                /* 生成用户WebSocket推送消息 */
                WebSocketMessage userMsg = new WebSocketMessage(WebSocketPushEnum.USER, user.getId().toString(), JacksonUtil.toJsonString(currMsg));
                userMsgList.add(userMsg);
                /* 将用户消息入库 */
                RUserSubscribeMessage addMsg = new RUserSubscribeMessage();
                addMsg.setUserId(user.getId());
                addMsg.setMessageId(currMsg.getId());
                addUserSubscribeList.add(addMsg);
            });
        }

        try {
            /* 钉钉消息推送 */
            SpringUtil.getBean(IRocketMQService.class).asyncSendOrderly(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(dingMessageList.get(0).getSatelliteId().toString()), dingMessageList);
        } catch (Exception e) {
            log.error("健康判读钉钉消息推送异常!", e);
        }

        /* 用户消息持久化与推送 */
        if (CollectionUtil.isNotEmpty(addUserSubscribeList)) {
            SpringUtil.getBean(IRUserSubscribeMessageService.class).saveBatch(addUserSubscribeList);
            SpringUtil.getBean(IRocketMQService.class).asyncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, userMsgList);
        }
    }

    /**
     * 根据卫星对象，消息内容，手机号生成钉钉对象
     *
     * @param satellite  卫星对象
     * @param message    消息内容
     * @param mobileList 手机号列表
     * @return 钉钉对象
     */
    private static DingTalkMessage transToDingTalkMessage(BSatellite satellite, String message, List<String> mobileList) {
        DingTalkMessage msg = new DingTalkMessage(satellite.getId(), satellite.getCnName(), message,
                DingTalkLogEnum.PARAM_ERROR.getValue());
        msg.setMobileList(mobileList);
        return msg;
    }
}