package com.ht.cloud.rocketmq;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerOrderly;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.RUserMessage;
import com.ht.cloud.entity.RUserSubscribe;
import com.ht.cloud.entity.RUserSubscribeMessage;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBParamRuleService;
import com.ht.cloud.service.IRUserMessageService;
import com.ht.cloud.service.IRUserSubscribeMessageService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.vo.HealthCheckDetail;
import com.ht.cloud.vo.HealthCheckResult;

import cn.hutool.core.collection.CollectionUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat-manager-cloud
 * @description: BParamData健康判读数据消费类
 * @author: JiachengLai
 * @create: 2021-03-31
 **/
@Slf4j
@Component
@Order(2)
public class ParamDataHealthMsgConsumer implements ApplicationRunner {
    @Autowired
    private RocketMQProperties properties;

    @Autowired
    private IBParamRuleService paramRuleService;

    @Autowired
    private IRUserMessageService userMessageService;

    @Autowired
    private IRUserSubscribeMessageService userSubscribeMessageService;

    @Autowired
    private RocketMQService rocketMQService;

    @Autowired
    private IRedisService redisService;
    
    private AtomicInteger count = new AtomicInteger();

    @Override
    public void run(ApplicationArguments args) {
        try {
            this.consume();
        } catch (Exception e) {
            log.error("健康判读异常!", e);
        }
    }

    /***
     * rocketMq健康判读消费类
     */
    public void consume() throws Exception {
        DefaultMQPushConsumer consumer = new DefaultMQPushConsumer(
                RocketMQGlobalConstant.CONSUMER_PARAM_DATA_HEALTH_MSG_GROUP);
        consumer.setNamesrvAddr(properties.getNameServer());
        consumer.setPullBatchSize(1024); // consumer去broker中拉取的消费条数，[1,1024]
        consumer.setConsumeMessageBatchMaxSize(1); // 批量消费消息最大条数，[1,1024],默认1
        consumer.setConsumeThreadMin(1); // 最小消费线程数
        consumer.setConsumeThreadMax(2); // 最大消费线程数
        consumer.setConsumeConcurrentlyMaxSpan(5000); // 单队列并行消费允许的最大跨度
        consumer.setPullThresholdForTopic(3000); // 拉消息本地队列缓存消息最大数
        consumer.subscribe(RocketMQGlobalConstant.TOPIC_PARAM_DATA_HEALTH_MSG, "*");
        consumer.setMessageListener((MessageListenerOrderly) (list, consumeConcurrentlyContext) -> {
            if (CollectionUtil.isEmpty(list)) {
                return ConsumeOrderlyStatus.SUCCESS;
            }

            /* 从mq中获取paramDataList */
            List<BParamData> paramDataList = JacksonUtil.parseObject(new String(list.get(0).getBody()), new TypeReference<List<BParamData>>() {
            });
            
            /*for (BParamData data : paramDataList) {
                if(data.getParamId().equals(1352055705842094080L) && !data.getDelayFlag()) {
                    pushLog(data.getFrameData().getFrameData());
                }
            }*/

            if (CollectionUtil.isEmpty(paramDataList)) {
                return ConsumeOrderlyStatus.SUCCESS;
            }

            /* 处理paramDataList */
//            try {
                this.handleParamDataList(paramDataList);
//            } catch (Exception e) {
//                e.printStackTrace();
//                return ConsumeOrderlyStatus.SUCCESS;
//            }

            return ConsumeOrderlyStatus.SUCCESS;
        });
        consumer.start();
    }

    private static synchronized boolean pushLog(String sendData) {
    try {
        File file = new File("G:\\out\\error_Delaylog.txt");
        BufferedWriter output = new BufferedWriter(new FileWriter(file, true));
        log.info("write to txt....");
        output.write(sendData);
        output.write("\r\n");// 换行
        output.flush();
        output.close();
    } catch (IOException e) {
        e.printStackTrace();
    }
    return true;
    }
    
    /**
     * MQ中ParamDataList处理
     *
     * @param paramDataList 遥测参数List
     */
    public void handleParamDataList(List<BParamData> paramDataList) {
        /* 计算当前帧插入时间与实遥星时之间的差值,第一个参数值一定是实时遥测的YY001 */
        BParamData baseRealTimeParam = paramDataList.get(0);
        LocalDateTime realTimeSatelliteTime = baseRealTimeParam.getSatelliteTime();
        LocalDateTime frameInsertTime = baseRealTimeParam.getFrameDataInsertTime();
        long satelliteTimeSecDuration = Duration.between(realTimeSatelliteTime, frameInsertTime).getSeconds();

        /* 获取当前帧的卫星 */
        Long satelliteId = baseRealTimeParam.getSatelliteId();
        BSatellite satellite = JacksonUtil.parseObject(ServiceUtil.util.getSatelliteIdSatelliteCache().get(satelliteId.toString()).toString(), BSatellite.class);
        Integer realTimeOffsetRange = satellite.getRealTimeOffsetRange();

        /* 生成数据存储Collection */
        List<String> paramDataListToSave = Collections.synchronizedList(new LinkedList<>());// 需入库的遥测参数
        List<WebSocketMessage> paramDataListToPush = Collections.synchronizedList(new ArrayList<>()); // 推送到页面的实时遥测参数
        Map<String, String> paramDataMapToRedis = Collections.synchronizedMap(new HashMap<>()); // 批量放入redis的历史数据
        List<RUserMessage> userMessageListToSave = Collections.synchronizedList(new ArrayList<>()); // 需入库的用户消息
        List<SServiceLog> serviceLogListToPush = Collections.synchronizedList(new ArrayList<>()); // 推送日志到MQ

        /* 数据处理 */
        int paramDataSize = paramDataList.size();
        CountDownLatch countDownLatch = new CountDownLatch(paramDataSize);
        for (final BParamData paramData : paramDataList) {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                try {
                    /* 参数id */
                    Long paramId = paramData.getParamId();
                    String paramIdStr = paramId.toString();

                    /* 星时校时 */
                    if (paramData.getDelayFlag()) {
                        /* 延时遥测，延遥星时与插入时间对比>设定的时间最大偏差值 则说明星时错乱 */
                        LocalDateTime satelliteTime = paramData.getSatelliteTime();
                        
                        // String testBackupTime = DateUtil.formatByDefault(paramData.getSatelliteTime());
                        long secDuration = Math.abs(Duration.between(satelliteTime, frameInsertTime).getSeconds());

                        /* 进行延遥星时校准,校准后直接入库，无需健康判读 */
                        if (secDuration >= satellite.getDelayOffsetRange()) {
                            /* 判断实遥是否星时错乱，实遥星时没有错乱校准不了延遥 */
                            if (secDuration < realTimeOffsetRange) {
                                return;
                            }

                            paramData.setSatelliteTime(satelliteTime.plusSeconds(satelliteTimeSecDuration));
                            // log.info("延时遥测{}已进行星时校准,原:{},当前:{}", paramData.getParam().getParaCode(), testBackupTime, paramData.getSatelliteTime());
                        }
                        paramDataListToSave.add(JacksonUtil.toJsonString(paramData));
                        return;
                    } else {
                        /* 实时遥测 */
                        LocalDateTime satelliteTime = paramData.getSatelliteTime();
                        // String testBackupTime = DateUtil.formatByDefault(paramData.getSatelliteTime());
                        long secDuration = Math.abs(Duration.between(satelliteTime, frameInsertTime).getSeconds());
                        if (secDuration >= realTimeOffsetRange) {
                            paramData.setSatelliteTime(satelliteTime.plusSeconds(satelliteTimeSecDuration));
                            // log.info("实时遥测{}已进行星时校准,原:{},当前:{}", paramData.getParam().getParaCode(), testBackupTime, paramData.getSatelliteTime());
                        }
                    }

                    /* 无判读规则直接推送至页面、持久化与缓存历史值 */
                    Object paramRulesJson = ServiceUtil.util.getParamRulesCache().get(paramIdStr);
                    if (paramRulesJson == null) {
                        String paramDataJson = JacksonUtil.toJsonString(paramData);

                        /* 记录推送到websocket的信息 */
                        WebSocketMessage paramDataWSMessage = new WebSocketMessage(WebSocketPushEnum.PARAM, paramIdStr, paramDataJson);
                        paramDataListToPush.add(paramDataWSMessage);

                        /* 健康判读后数据加入 待持久化队列 与 待缓存Map */
                        paramDataListToSave.add(paramDataJson);
                        paramDataMapToRedis.put(paramIdStr, paramDataJson);
                        return;
                    }

                    /* 如果为非延时类型且存在判读规则则判读 */
                    BParam bParam = paramData.getParam();// 获取对应的参数信息
                    if(null == bParam) {
                     // 获取对应的参数信息
                        bParam = JacksonUtil.parseObject(redisService
                                .hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID,paramData.getParamId().toString())
                                .toString(), BParam.class);
                    }
                    
                    List<BParamRule> paramRules = JacksonUtil.parseObject(paramRulesJson.toString(),
                            new TypeReference<List<BParamRule>>() {
                            });// 参数对应的规则

                    /* 接收到消息后进行健康状态判读 */
                    HealthCheckResult checkResult = paramRuleService.healthCheck(false, satellite, bParam, paramData, paramRules);

                    BParamData checkedParamData = checkResult.getParamData();
                    String checkedParamDataJson = JacksonUtil.toJsonString(checkedParamData);

                    /* 记录推送到websocket的信息 */
                    WebSocketMessage paramDataWSMessage = new WebSocketMessage(WebSocketPushEnum.PARAM, paramIdStr, checkedParamDataJson);
                    paramDataListToPush.add(paramDataWSMessage);

                    /* 健康判读后数据加入 待持久化队列 与  待缓存Map */
                    paramDataListToSave.add(JacksonUtil.toJsonString(checkedParamData));
                    paramDataMapToRedis.put(paramIdStr, checkedParamDataJson);

                    /* 参数无异常直接返回 */
                    if (checkResult.getCheckDtlList().isEmpty()) {
                        return;
                    }

                    /* 记录参数报警日志 */
                    SServiceLog logInfo = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.PARAM_CHECK_ERROR,
                            JacksonUtil.toJsonString(checkResult), paramId, satelliteId);
                    serviceLogListToPush.add(logInfo);

                    /* 需要推送钉钉和用户消息,则生成对应的消息 */
                    if (paramData.getNeedPushMessage()) {
                        for (HealthCheckDetail checkDtl : checkResult.getCheckDtlList()) {
                            Long paramRuleId = checkDtl.getParamRule().getId();
                            Object historyValue = this.redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_HISTORY_ERROR, paramRuleId.toString());
                            String currentRawValue = paramData.getRawValue();
                            if (historyValue == null || !currentRawValue.equals(historyValue.toString())) {
                                /* 若不存在历史报错值 或 当前参数源码值不等于历史报错值，则报错 */
                                String errorFmt = "判断[%s]错误";
                                userMessageListToSave.add(new RUserMessage(2, String.format(errorFmt, checkDtl.getErrorEnum().getDescription()), checkDtl.getMessage(), paramId, satellite, null));
                                this.redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_HISTORY_ERROR, paramRuleId.toString(), currentRawValue, 3600);
                                log.error(checkDtl.getMessage());
                            } else {
//                                log.info("相同报错，已经忽略，---》" + checkDtl.getMessage());
                            }
                        }
                    }
                } catch (Exception e) {
                    log.error(e.getMessage(), e);
                } finally {
                    countDownLatch.countDown();
                }
            });
        }

        /* 等待多线程执行完毕 */
        try {
            countDownLatch.await();
        } catch (Exception e) {
            e.printStackTrace();
        }
        /* 数据统一处理 */
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            this.handleUserMessageList(userMessageListToSave); // 处理用户消息（推送到钉钉、推送给系统用户）
        });
        this.pushParamDataList(paramDataListToPush);// 参数数据推送至MQ转发至前端
        this.pushServiceLogList(serviceLogListToPush);// 推送参数报警日志到MQ
        this.cacheParamDataList(paramDataMapToRedis);// 缓存历史参数值到Redis
        this.cacheParamDataListToSave(paramDataListToSave); // 缓存待持久化数据到Redis
    }

    /**
     * 将健康判读完成的参数推送至前端
     */
    public void pushParamDataList(List<WebSocketMessage> paramDataListToPush) {
        rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, paramDataListToPush);
    }

    /**
     * 推送参数报警日志到MQ
     */
    public void pushServiceLogList(List<SServiceLog> serviceLogListToPush) {
        if (CollectionUtil.isNotEmpty(serviceLogListToPush)) {
            ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, serviceLogListToPush);
        }
    }

    /**
     * 缓存历史遥测参数值
     */
    public void cacheParamDataList(Map<String, String> paramDataMapToRedis) {
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramDataMapToRedis);
    }

    /**
     * 将遥测参数List先放入Redis，由脚本完成Redis同步数据到PG
     */
    public void cacheParamDataListToSave(List<String> paramDataListJsonToSave) {
        redisService.lPushAll(RedisGlobalConstant.LIST_SMC_HEALTHMONITOR_PARAMDATA_TO_SAVE, paramDataListJsonToSave.toArray());
    }

    /**
     * 处理用户消息（推送到钉钉、推送给系统用户）
     */
    private void handleUserMessageList(List<RUserMessage> userMessageListToSave) {
        if (CollectionUtil.isEmpty(userMessageListToSave)) {
            return;
        }
        /* 用户消息入库 */
        userMessageService.saveBatch(userMessageListToSave);

        List<DingTalkMessage> dingMessageList = new ArrayList<>(); // 推送钉钉消息
        List<WebSocketMessage> userMsgList = new ArrayList<>(); // 推送给用户的消息
        List<RUserSubscribeMessage> addUserSubscribeList = new ArrayList<>(); // 需要保存的用户订阅消息

        /* 获取参数-订阅用户List的数据 */
        Map<Object, Object> paramIdUserParamsMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_USERPARAM_ID);

        for (int msgIndex = 0, msgLength = userMessageListToSave.size(); msgIndex < msgLength; msgIndex++) {
            RUserMessage currMsg = userMessageListToSave.get(msgIndex);

            String message = currMsg.getMessage();
            /* 生成钉钉消息对象 */
            DingTalkMessage dingMsg = transToDingTalkMessage(currMsg.getSatellite(), message, null);
            dingMessageList.add(dingMsg);

            /* 查询参数订阅者,如果参数有用户订阅,通过webSocket将信息推送给用户 */
            Object userParamsObj = paramIdUserParamsMap.get(currMsg.getParamId().toString());
            if (userParamsObj == null) {
                continue;
            }

            List<RUserSubscribe> userParams = JacksonUtil.parseObject(userParamsObj.toString(), new TypeReference<List<RUserSubscribe>>() {
            });
            for (int paramIndex = 0, paramLength = userParams.size(); paramIndex < paramLength; paramIndex++) {
                RUserSubscribe userParam = userParams.get(paramIndex);

                /* 生成用户WebSocket推送消息 */
                WebSocketMessage userMsg = new WebSocketMessage(WebSocketPushEnum.USER, userParam.getUserId().toString(), message);
                userMsgList.add(userMsg);

                /* 将用户消息入库 */
                RUserSubscribeMessage addMsg = new RUserSubscribeMessage();
                addMsg.setUserId(userParam.getUserId());
                addMsg.setMessageId(currMsg.getId());
                addUserSubscribeList.add(addMsg);
            }
        }

        /* 钉钉消息推送 */
        rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG, dingMessageList);

        /* 用户消息持久化与推送 */
        if (CollectionUtil.isNotEmpty(addUserSubscribeList)) {
            userSubscribeMessageService.saveBatch(addUserSubscribeList);
            rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, userMsgList);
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
    private DingTalkMessage transToDingTalkMessage(BSatellite satellite, String message, String mobile) {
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