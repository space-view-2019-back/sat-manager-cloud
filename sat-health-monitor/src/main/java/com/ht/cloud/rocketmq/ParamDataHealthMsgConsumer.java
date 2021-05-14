package com.ht.cloud.rocketmq;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import javax.annotation.PostConstruct;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.springframework.beans.factory.annotation.Autowired;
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
import com.ht.cloud.entity.RUserParam;
import com.ht.cloud.entity.RUserSubscribe;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.factory.DataHealthThreadFactory;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.IBParamRuleService;
import com.ht.cloud.service.IRUserMessageService;
import com.ht.cloud.service.IRUserSubscribeService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.vo.HealthCheckResult;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.TimeInterval;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat-manager-cloud
 * @description: BParamData健康判读数据消费类
 * @author: JiachengLai
 * @create: 2021-03-31
 **/

@Slf4j
@Component
public class ParamDataHealthMsgConsumer {
    @Autowired
    private RocketMQProperties properties;

    @Autowired
    private IBParamRuleService paramRuleService;

    @Autowired
    private IBParamDataService paramDataService;

    @Autowired
    private IRUserMessageService userMessageService;

    @Autowired
    private IRUserSubscribeService userSubscribeService;

    @Autowired
    private RocketMQService rocketMQService;

    @Autowired
    private IRedisService redisService;
    /* 定义校验paramdata线程池 */
    private ExecutorService validateThreadPool = new ThreadPoolExecutor(0, // 核心线程大小
            Runtime.getRuntime().availableProcessors() + 1, // 最大线程数:CPU核数+1个线程的线程池【计算密集型】
            60L, // 空闲线程闲置时间
            TimeUnit.SECONDS, // 时间单位
            new SynchronousQueue<Runnable>(), // 无限长度的阻塞队列
            new DataHealthThreadFactory("validatekParamData"), // 自定义线程工厂
            new ThreadPoolExecutor.DiscardOldestPolicy()// 丢弃最早的未处理请求，然后重试执行
    );
    /* 定义校验入库线程池 */
    private ExecutorService saveDataThreadPool = new ThreadPoolExecutor(0, // 核心线程大小
            50, // 最大线程数
            60L, // 空闲线程闲置时间
            TimeUnit.SECONDS, // 时间单位
            new SynchronousQueue<Runnable>(), // 无限长度的阻塞队列
            new DataHealthThreadFactory("insertParamData"), // 自定义线程工厂
            new ThreadPoolExecutor.DiscardOldestPolicy()// 丢弃最早的未处理请求，然后重试执行
    );

    /**
     * recketMq健康判读消费类
     *
     * @throws Exception
     */
    @PostConstruct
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
        consumer.setMessageListener((MessageListenerConcurrently) (list, consumeConcurrentlyContext) -> {
            if (CollectionUtil.isEmpty(list)) {
                return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
            }
            for (int msgIndex = 0, msgSize = list.size(); msgIndex < msgSize; msgIndex++) {
                MessageExt messageExt = list.get(0);
                // 从mq中获取paramData
                List<BParamData> paramDataList = JacksonUtil.parseObject(new String(messageExt.getBody()),
                        new TypeReference<List<BParamData>>() {
                        });
                List<BParamData> paramDatasToSave = Collections.synchronizedList(new ArrayList<>());// 需入库的遥测参数
                Map<String, String> paramDataMapToRedis = Collections.synchronizedMap(new HashMap<>()); // 批量放入redis的历史数据
                List<RUserMessage> userMessageToSave = Collections.synchronizedList(new ArrayList<>()); // 需入库的用户消息
                List<WebSocketMessage> paramDataToPush = Collections.synchronizedList(new ArrayList<>()); // 推送到页面的实时遥测参数
                List<SServiceLog> serviceLogToPush = Collections.synchronizedList(new ArrayList<>()); // 推送日志到MQ

                // 从缓存中拿取所有的卫星缓存
                Map<Object, Object> satelliteMap = redisService
                        .hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_BSATELLITE);
                // 从缓存中拿取所有的参数缓存
                Map<Object, Object> paramMap = redisService
                        .hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID);
                // 从缓存中拿取所有的参数规则缓存
                Map<Object, Object> paramRulesMap = redisService
                        .hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID);

                CountDownLatch countDownLatch = new CountDownLatch(paramDataList.size());
                for (int paramDataIndex = 0,
                     paramDataSize = paramDataList.size(); paramDataIndex < paramDataSize; paramDataIndex++) {
                    BParamData paramData = paramDataList.get(paramDataIndex);
                    validateThreadPool.execute(() -> {
                        try {
                            /* 如果为延时类型,直接入库 */
                            if (paramData.getDelayFlag()) {
                                paramDatasToSave.add(paramData);
                                return;
                            }
                            /* 如果为非延时类型,则判读 */
                            Object satelliteObj = satelliteMap.get(paramData.getSatelliteId().toString());// 参数对应的卫星
                            Object paramRulesObj = paramRulesMap.get(paramData.getParamId().toString());// 参数对应的规则
                            Object paramObj = paramMap.get(paramData.getParamId().toString());// 获取对应的参数信息
                            /* 记录推送到websocket的信息 */
                            paramDataToPush.add(new WebSocketMessage(WebSocketPushEnum.PARAM,
                                    paramData.getParamId().toString(), JacksonUtil.toJsonString(paramData)));
                            if (null != satelliteObj && null != paramRulesObj && null != paramObj) {
                                BSatellite satellite = JacksonUtil.parseObject(satelliteObj.toString(),
                                        BSatellite.class);
                                List<BParamRule> paramRules = JacksonUtil.parseObject(paramRulesObj.toString(),
                                        new TypeReference<List<BParamRule>>() {
                                        });
                                BParam bParam = JacksonUtil.parseObject(paramObj.toString(), BParam.class);
                                // 接收到消息后进行健康状态判读
                                HealthCheckResult checkResult = paramRuleService.healthCheck(satellite, bParam,
                                        paramData, paramRules);
                                // add to list
                                paramDatasToSave.add(checkResult.getParamData());
                                paramDataMapToRedis.put(checkResult.getParamData().getParamId().toString(),
                                        JacksonUtil.toJsonString(checkResult.getParamData()));
                                if (ObjectUtils.isEmpty(checkResult.getParamValidateEnum())) {
                                    return;
                                }
                                // 生成用户订阅的消息,放入message表
                                RUserMessage userMessage = new RUserMessage();
                                userMessage.setMessage(checkResult.getMessage());
                                userMessage.setTitle(checkResult.getParamValidateEnum().getDesc());
                                userMessage.setParamId(checkResult.getParamData().getParamId());
                                userMessage.setSatellite(satellite);
                                // !!!!!!
                                userMessage.setType(2);
                                userMessageToSave.add(userMessage);
                                /* 记录日志 */
                                SServiceLog logInfo = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.PARAM_CHECK_ERROR,
                                        checkResult, paramData.getParamId(), paramData.getSatelliteId());
                                serviceLogToPush.add(logInfo);
                            } else {
                                paramDatasToSave.add(paramData);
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
                } catch (InterruptedException e) {
                }

                // 推送消息至MQ
                rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, paramDataToPush);
                redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramDataMapToRedis);

                // 批量入库线程池开始
                saveDataThreadPool.execute(() -> {
                    //计时工具
                    TimeInterval timer2 = DateUtil.timer();
                    paramDataService.saveBatch(paramDatasToSave, 500);
                    if (CollectionUtil.isNotEmpty(userMessageToSave)) {
                        userMessageService.saveBatch(userMessageToSave);
                        List<DingTalkMessage> dingMessageList = new ArrayList<>(); // 推送钉钉消息
                        List<WebSocketMessage> userMsgList = new ArrayList<>(); // 推送给用户的消息
                        List<RUserSubscribe> addUserSubscribeList = new ArrayList<>(); // 需要保存的用户订阅消息
                        // 获取用户订阅缓存
                        Map<Object, Object> userParamMap = redisService
                                .hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_USERPARAM_ID);
                        for (int userMsgIndex = 0,
                             msgLength = userMessageToSave.size(); userMsgIndex < msgLength; userMsgIndex++) {
                            RUserMessage currMsg = userMessageToSave.get(userMsgIndex);
                            // 查询参数订阅者,如果参数有用户订阅,通过webSocket将信息推送给用户
                            Object userParamsObj = userParamMap.get(String.valueOf(currMsg.getParamId()));
                            // 拿到list,取出userId
                            if (null != userParamsObj) {
                                List<RUserParam> userParams = JacksonUtil.parseObject(userParamsObj.toString(),
                                        new TypeReference<List<RUserParam>>() {
                                        });
                                for (int paramIndex = 0,
                                     paramLength = userParams.size(); paramIndex < paramLength; paramIndex++) {
                                    RUserParam userParam = userParams.get(paramIndex);
                                    // 生成钉钉消息对象
                                    DingTalkMessage dingMsg = transToDingTalkMessage(currMsg.getSatellite(),
                                            currMsg.getMessage(), userParam.getMobile());
                                    dingMessageList.add(dingMsg);
                                    /* 生成用户推送消息 */
                                    WebSocketMessage userMsg = new WebSocketMessage(WebSocketPushEnum.USER,
                                            userParam.getUserId().toString(), currMsg.getMessage());
                                    userMsgList.add(userMsg);
                                    RUserSubscribe addMsg = new RUserSubscribe();
                                    addMsg.setUserId(userParam.getUserId());
                                    addMsg.setMessageId(currMsg.getId());
                                    addUserSubscribeList.add(addMsg);
                                }
                            }
                        }
                        if (CollectionUtil.isNotEmpty(addUserSubscribeList)) {
                            userSubscribeService.saveBatch(addUserSubscribeList);
                            rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, userMsgList);
                            rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG, dingMessageList);
                        }
                    }
                    log.info("{} 遥测参数判读入库耗时-->{}ms", paramDatasToSave.size(), timer2.intervalMs());
                });
            }

            return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
        });
        consumer.start();
    }

    private DingTalkMessage transToDingTalkMessage(BSatellite satellite, String message, String mobile) {
        DingTalkMessage msg = new DingTalkMessage(satellite.getId(), satellite.getCnName(), message,
                DingTalkLogEnum.PARAM_ERROR.getValue());
        List<String> smobileList = new ArrayList<>();
        smobileList.add(mobile);
        msg.setMobileList(smobileList);
        return msg;
    }
}