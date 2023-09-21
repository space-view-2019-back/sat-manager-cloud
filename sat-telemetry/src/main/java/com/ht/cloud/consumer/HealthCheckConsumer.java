package com.ht.cloud.consumer;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.CheckSubscribe;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.bo.HealthCheckMessageBO;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.TelemetryTypeEnum;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.factory.CheckThreadFactory;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.utils.*;
import com.ht.cloud.vo.HealthCheckDetail;
import com.ht.cloud.vo.HealthCheckResult;
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerOrderly;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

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
@Order(2)
@Component
public class HealthCheckConsumer implements ApplicationRunner {
    @Autowired
    IBSatelliteService satelliteService;

    @Autowired
    private RocketMQProperties properties;

    @Override
    public void run(ApplicationArguments args) {
        satelliteService.lambdaQuery()
                .list()
                .forEach(satellite -> {
                    CachedThreadPoolSingleton.getInstance().execute(() -> {
                        try {
                            this.startConsumer(satellite);
                            log.info(String.format("[%s]星健康判读消费器启动成功！", satellite.getCnName()));
                        } catch (Exception e) {
                            log.error(String.format("[%s]星健康判读消费器启动失败！", satellite.getCnName()), e);
                        }
                    });
                });
    }

    /***
     * rocketMq健康判读消费类
     */
    public void startConsumer(BSatellite satellite) throws Exception {
        String satelliteId = satellite.getId().toString();
        DefaultMQPushConsumer consumer = new DefaultMQPushConsumer(RocketMQGlobalConstant.CONSUMER_PARAM_DATA_HEALTH_MSG_GROUP.concat(satelliteId));
        consumer.setNamesrvAddr(properties.getNameServer());
        consumer.setPullBatchSize(1024); // consumer去broker中拉取的消费条数，[1,1024]
        consumer.setConsumeMessageBatchMaxSize(1); // 批量消费消息最大条数，[1,1024],默认1
        consumer.setConsumeThreadMin(1); // 最小消费线程数
        consumer.setConsumeThreadMax(1); // 最大消费线程数
        consumer.setConsumeConcurrentlyMaxSpan(5000); // 单队列并行消费允许的最大跨度
        consumer.setPullThresholdForTopic(5000); // 拉消息本地队列缓存消息最大数
        consumer.subscribe(RocketMQGlobalConstant.TOPIC_PARAM_DATA_HEALTH_MSG.concat(satelliteId), "*");
        consumer.setMessageListener((MessageListenerOrderly) (msgs, consumeConcurrentlyContext) -> {
            ConsumeOrderlyStatus status;
            try {
                status = this.consume(msgs);
            } catch (Exception e) {
                status = ConsumeOrderlyStatus.SUCCESS;
                log.error(String.format("[%s]星健康判读消息消费失败！", satellite.getCnName()));
                e.printStackTrace();
            }
            return status;
        });
        consumer.start();
    }

    /**
     * 消息消费
     */
    public ConsumeOrderlyStatus consume(List<MessageExt> msgs) throws Exception {
        if (cn.hutool.core.collection.CollectionUtil.isEmpty(msgs)) {
            return ConsumeOrderlyStatus.SUCCESS;
        }

        /* 从mq中获取FrameMessageBO */
        HealthCheckMessageBO healthCheckMessageBO;
        try {
            String message = new String(msgs.get(0).getBody());
            healthCheckMessageBO = JacksonUtil.parseObject(message, HealthCheckMessageBO.class);
        } catch (Exception e) {
            throw new RuntimeException("参数健康判读消息体反序列化失败！");
        }

        if (ObjectUtil.isNull(healthCheckMessageBO)) {
            return ConsumeOrderlyStatus.SUCCESS;
        }

        /* 处理消息体 */
        this.handleMessage(healthCheckMessageBO);

        return ConsumeOrderlyStatus.SUCCESS;
    }

    public void handleMessage(HealthCheckMessageBO message) {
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
        TelemetryParseConfig parseConfig = message.getParseConfig();
        Boolean correctSatelliteTime = parseConfig.getCorrectSatelliteTime();
        Timestamp satelliteTime = message.getSatelliteTime();
        Timestamp frameInsertTime = message.getFrameInsertTime();
        Long timeOffset = null;
        if (correctSatelliteTime) {
            long durationSec = DateUtil.durationSeconds(satelliteTime, frameInsertTime);
            if (durationSec >= 604800) {
                // 星时与插入时间间隔大于一周则视为星时错误，进行校时操作
                timeOffset = durationSec;
            }
        }
        return timeOffset;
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
        /* 缓存新进值 */
        CacheService.cacheCurrentParamData(paramDataList);

        /* 将新进值放入Redis */
        Map<String, String> paramIdParamDataJsonMap = paramDataList.stream()
                .collect(Collectors.toMap(e -> e.getParamId().toString(), JacksonUtil::toJsonString, (e1, e2) -> e2));
        ServiceUtil.getRedisService().hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramIdParamDataJsonMap);
    }

    /**
     * @return true-校时成功 false-校时失败
     */
    private static Boolean correctSatelliteTime(BPackageData packageData, Timestamp frameInsertTime, Long timeRange) {
        TelemetryTypeEnum type = packageData.getType();
        boolean delayFlag = (type == TelemetryTypeEnum.DELAYED || type == TelemetryTypeEnum.CAN_DELAYED);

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
        TelemetryTypeEnum type = packageData.getType();
        if (type == TelemetryTypeEnum.DELAYED || type == TelemetryTypeEnum.CAN_DELAYED) {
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
        BSatellite satellite = CacheService.getSatellite(packageData.getBPackage().getSatelliteId());
        Long satelliteId = satellite.getId();
        paramDataList.forEach(paramData -> {
            try {
                /* 获取参数信息 */
                Long paramId = paramData.getParamId();
                BParam param = CacheService.getBParam(paramId);
                String paramIdStr = paramId.toString();

                /* 触发判读订阅 */
                // Set<Object> subscribeIdSet = ServiceUtil.getRedisService().sMembers(String.format(RedisGlobalConstant.SET_SMC_HEALTHMONITOR_CHECKPARAM_SUBSCRIBEID, paramId));
                // if (CollectionUtil.isNotEmpty(subscribeIdSet)) {
                //     triggerCheckSubscribe(param, subscribeIdSet);
                // }

                /* 不需要判读直接推WebSocket */
                List<BParamRule> paramRules = CacheService.getParamRules(paramId);
                HealthCheckResult checkResult = null;
                if (healthCheckFlag && paramRules != null) {
                    /* 健康状态判读 */
                    checkResult = ServiceUtil.getParamRuleService().healthCheck(false, satelliteId, param, paramData, paramRules);
                    paramData = checkResult.getParamData();
                }

                /* 记录推送到websocket的信息 */
                if (parseConfig.getPushByWebsocket()) {
                    paramDataWebSocketMessages.add(new WebSocketMessage(WebSocketPushEnum.PARAM, paramIdStr, JacksonUtil.toJsonString(paramData)));
                }

                /* 参数无异常直接返回 */
                if (checkResult == null) {
                    return;
                }
                List<HealthCheckDetail> checkDetails = checkResult.getCheckDtlList();
                if (checkDetails.isEmpty()) {
                    return;
                }

                /* 需要推送钉钉和用户消息,则生成对应的消息 */
                checkDetails.stream()
                        .filter(checkDtl -> ObjectUtil.isNotEmpty(checkDtl.getParamRule()))
                        .forEach(checkDtl -> {
                            Long paramRuleId = checkDtl.getParamRule().getId();
                            Object historyValue = ServiceUtil.getRedisService().hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_HISTORY_ERROR, paramRuleId.toString());
                            String currentRawValue = checkDtl.getParamData().getRawValue();
                            if (historyValue == null || !currentRawValue.equals(historyValue.toString())) {
                                /* 若不存在历史报错值 或 当前参数源码值不等于历史报错值，则报错 */
                                String errorFmt = "判断[%s]错误";
                                userMessageList.add(new RUserMessage(2, String.format(errorFmt, checkDtl.getErrorEnum().getDescription()), checkDtl.getMessage(), paramId, satellite, null));
                                ServiceUtil.getRedisService().hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_HISTORY_ERROR, paramRuleId.toString(), currentRawValue, 3600);
                                log.error(checkDtl.getMessage());
                            } else {
                                // log.info("相同报错，已经忽略，---》" + checkDtl.getMessage());
                            }
                        });
            } catch (Exception e) {
                log.error(String.format("卫星[%s]实时遥测参数[%s]健康判读异常",
                        satellite.getCnName(),
                        CacheService.getBParam(paramData.getParamId()).getParaCode()), e);
            }
        });

        CachedThreadPoolSingleton.getInstance().execute(() -> {
            // 参数数据推送至MQ转发至前端
            pushParamDataMessageToWebSocket(paramDataWebSocketMessages);
            // 处理用户消息（推送到钉钉、推送给系统用户）
            try {
                handleUserMessageList(userMessageList, parseConfig.getTelemetryPlanId());
            } catch (Exception e) {
                log.error("报警消息推送到钉钉系统用户异常！");
                e.printStackTrace();
            }
        });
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
        ServiceUtil.getRocketMQService().asyncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, paramDataListToPush);
    }

    /**
     * 将遥测帧List先放入Redis，由脚本完成Redis同步数据到TD
     */
    private static void saveFrameData(BFrameData frameData) {
        if (frameData == null) {
            return;
        }
        /* 将frameData置入圈次帧缓存中，用于前端查看实时遥测帧质量图 */
        CacheService.appendTaskFrameData(frameData.getTaskId(), frameData);

        /* 将frameData置入数据同步队列 */
        Timestamp correctedSatelliteTime = frameData.getCorrectedSatelliteTime();
        ServiceUtil.getRedisService().lPush(correctedSatelliteTime == null ? RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_FRAMEDATA : RedisGlobalConstant.LIST_SMC_MIGRATE_POSTGRE_FRAMEDATA, JacksonUtil.toJsonString(frameData));
    }

    private static void savePackageDataToTD(List<BPackageData> packageDataList) {
        if (CollectionUtil.isEmpty(packageDataList)) {
            return;
        }
        /* 将BPackageData置入数据同步队列 */
        ServiceUtil.getRedisService().lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PACKAGEDATA, packageDataList.stream().map(JacksonUtil::toJsonString).toArray());
    }

    private static void savePackageDataToPG(List<BPackageData> packageDataList) {
        if (CollectionUtil.isEmpty(packageDataList)) {
            return;
        }
        /* 将BPackageData置入数据同步队列 */
        ServiceUtil.getRedisService().lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_POSTGRE_PACKAGEDATA, packageDataList.stream().map(JacksonUtil::toJsonString).toArray());
    }

    /**
     * 处理用户消息（推送到钉钉、推送给系统用户）
     */
    private static void handleUserMessageList(List<RUserMessage> userMessageListToSave, Long telemetryPlanIdId) throws Exception {
        if (CollectionUtil.isEmpty(userMessageListToSave)) {
            return;
        }
        BSatellite satellite = userMessageListToSave.get(0).getSatellite();
        userMessageListToSave.forEach(item -> item.setTitle(satellite.getCnName() + "_" + item.getTitle()));
        /* 用户消息入库 */
        ServiceUtil.getUserMessageService().saveBatch(userMessageListToSave);
        // 圈次标识错误，有效期三天
        ServiceUtil.getRedisService().set(String.format(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_TELEMETRY_PLAN_ERROR, telemetryPlanIdId), Boolean.FALSE.toString(), 60 * 60 * 24 * 3);
        List<DingTalkMessage> dingMessageList = new ArrayList<>(); // 推送钉钉消息
        List<WebSocketMessage> userMsgList = new ArrayList<>(); // 推送给用户的消息
        List<RUserSubscribeMessage> addUserSubscribeList = new ArrayList<>(); // 需要保存的用户订阅消息

        List<SUser> pushUserList = ServiceUtil.getSatBasicFeignService().getUserIdsByCode(satellite.getId(), Collections.singletonList("screen")).getInfo();
        for (RUserMessage currMsg : userMessageListToSave) {
            String message = currMsg.getMessage();
            /* 生成钉钉消息对象 */
            DingTalkMessage dingMsg = transToDingTalkMessage(currMsg.getSatellite(), message, null);
            dingMessageList.add(dingMsg);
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
            ServiceUtil.getRocketMQService().asyncSendOrderly(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(dingMessageList.get(0).getSatelliteId().toString()), dingMessageList);
        } catch (Exception e) {
            log.error("健康判读钉钉消息推送异常!", e);
        }

        /* 用户消息持久化与推送 */
        if (CollectionUtil.isNotEmpty(addUserSubscribeList)) {
            ServiceUtil.getUserSubscribeMessageService().saveBatch(addUserSubscribeList);
            ServiceUtil.getRocketMQService().asyncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, userMsgList);
        }
    }

    /**
     * 根据卫星对象，消息内容，手机号生成钉钉对象
     *
     * @param satellite 卫星对象
     * @param message   消息内容
     * @param mobile    手机号
     * @return 钉钉对象
     */
    private static DingTalkMessage transToDingTalkMessage(BSatellite satellite, String message, String mobile) {
        DingTalkMessage msg = new DingTalkMessage(satellite.getId(), satellite.getCnName(), message,
                DingTalkLogEnum.PARAM_ERROR.getValue());
        if (StringUtils.isNotEmpty(mobile)) {
            List<String> mobileList = new ArrayList<>();
            mobileList.add(mobile);
            msg.setMobileList(mobileList);
        }
        return msg;
    }
}