package com.ht.cloud.rocketmq;

import cn.hutool.core.collection.CollectionUtil;
import com.alibaba.nacos.api.config.filter.IFilterConfig;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.ThreadUtil;
import com.ht.cloud.vo.HealthCheckResult;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.omg.CORBA.PRIVATE_MEMBER;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.script.ScriptException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;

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
    RocketMQProperties properties;

    @Autowired
    IBParamRuleService paramRuleService;

    @Autowired
    IBParamDataService paramDataService;

    @Autowired
    IRUserParamService userParamService;

    @Autowired
    IRUserMessageService userMessageService;

    @Autowired
    IRUserSubscribeService userSubscribeService;

    @Autowired
    RocketMQService rocketMQService;

    @Autowired
    ISUserService userService;

    @Autowired
    IRedisService redisService;

    Map<String,Long> timesMap = new HashMap<>();

    ConcurrentHashMap<Long,BSatellite> satelliteMap = new ConcurrentHashMap<>();

    /**
     * recketMq健康判读消费类
     *
     * @throws Exception
     */
    @PostConstruct
    public void consume() throws Exception {
        DefaultMQPushConsumer consumer = new DefaultMQPushConsumer(RocketMQGlobalConstant.CONSUMER_PARAM_DATA_HEALTH_MSG_GROUP);
        consumer.setNamesrvAddr(properties.getNameServer());
        consumer.setPullBatchSize(1024); // consumer去broker中拉取的消费条数，[1,1024]
        consumer.setConsumeMessageBatchMaxSize(1024); // 批量消费消息最大条数，[1,1024],默认1
        consumer.setConsumeThreadMin(1); // 最大消费线程数
        consumer.setConsumeThreadMax(2); // 最小消费线程数
        consumer.setConsumeConcurrentlyMaxSpan(5000); // 单队列并行消费允许的最大跨度
        consumer.setPullThresholdForTopic(3000); // 拉消息本地队列缓存消息最大数
        consumer.subscribe(RocketMQGlobalConstant.TOPIC_PARAM_DATA_HEALTH_MSG, "*");
        consumer.setMessageListener((MessageListenerConcurrently) (list, consumeConcurrentlyContext) -> {
            Long startTime = System.currentTimeMillis();
            timesMap.put(Thread.currentThread().getName(),startTime);

            for (MessageExt messageExt : list) {
                if (messageExt == null) {
                    return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
                }


                try {
                    //从mq中获取paramData
                    List<BParamData> paramDataList = JacksonUtil.parseObject(new String(messageExt.getBody()), new TypeReference<List<BParamData>>() {
                    });

                    List<Message> messageList = new ArrayList<>();
                    List<BParamData> addParamDataList = new ArrayList<>();
                    List<RUserMessage> addUserMessageList = new ArrayList<>();


                    Map<String, String> paramDataMap = new HashMap<>();

                    for (BParamData paramData : paramDataList) {
                        /*获取到参数后先入Redis再入库*/
                        /* 如果为延时类型,直接入库 */
                        if (paramData.getDelayFlag()) {
                            addParamDataList.add(paramData);
                            paramDataMap.put(paramData.getParamId().toString(),JacksonUtil.toJsonString(paramData));
                            continue;
                        }

                        /* 如果为非延时类型,则判读 */
                        Long paraId = paramData.getParamId();
                        //参数对应的卫星
                        BSatellite satellite = getsatelliteInfo(paramData.getSatelliteId());
                        Object paramRulesJson = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID, paraId.toString());

                        if (paramRulesJson != null) {
                            List<BParamRule> paramRules = JacksonUtil.parseObject(paramRulesJson.toString(), new TypeReference<List<BParamRule>>() {
                            });
                            // 获取对应的参数信息
                            BParam bParam = JacksonUtil.parseObject(redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID,
                                    paramData.getParamId().toString()).toString(), BParam.class);
                            // ---   接收到消息后进行健康状态判读
                           HealthCheckResult checkResult = paramRuleService.healthCheck(satellite, bParam, paramData, paramRules);


                            //add to list
                            addParamDataList.add(checkResult.getParamData());
                            paramDataMap.put(checkResult.getParamData().getParamId().toString(),JacksonUtil.toJsonString(checkResult.getParamData()));

                            // 推送WebSocket
                            WebSocketMessage paramWebsocketMsg = new WebSocketMessage(WebSocketPushEnum.PARAM, paramData.getParamId().toString(), JacksonUtil.toJsonString(paramData));
                            messageList.add(new Message(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, JacksonUtil.toJsonString(paramWebsocketMsg).getBytes()));

                            if (ObjectUtils.isEmpty(checkResult.getParamValidateEnum())) {
                                continue;
                            }

                            //生成用户订阅的消息,放入message表
                            RUserMessage userMessage = new RUserMessage();
                            userMessage.setMessage(checkResult.getMessage());
                            userMessage.setTitle(checkResult.getParamValidateEnum().getDesc());
                            userMessage.setParamId(checkResult.getParamData().getParamId());
                            userMessage.setSatellite(satellite);
                            //!!!!!!
                            userMessage.setType(2);
                            addUserMessageList.add(userMessage);

                            /*记录日志*/
                            SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.PARAM_CHECK_ERROR, checkResult, paramData.getParamId(), paramData.getSatelliteId());
                            messageList.add(new Message(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, JacksonUtil.toJsonString(log).getBytes()));
                        } else {
                            //发送参数
                            WebSocketMessage paramWebsocketMsg = new WebSocketMessage(WebSocketPushEnum.PARAM, paramData.getParamId().toString(), JacksonUtil.toJsonString(paramData));
                            messageList.add(new Message(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, JacksonUtil.toJsonString(paramWebsocketMsg).getBytes()));
                        }
                    }

                   CachedThreadPoolSingleton.getInstance().execute(() -> {
                       //批量入库
                       paramDataService.saveBatch(addParamDataList);
                       userMessageService.saveBatch(addUserMessageList);

                       if (ObjectUtils.isNotEmpty(addUserMessageList)) {

                           for (int index = 0; index < addUserMessageList.size(); index++) {
                               RUserMessage currMsg = addUserMessageList.get(index);

                               List<RUserSubscribe> addUserSubscribeList = new ArrayList<>();
                               /* 推送钉钉消息*/
                               //查询参数订阅者,如果参数有用户订阅,通过webSocket将信息推送给用户
                               List<RUserParam> userParams = userParamService.lambdaQuery().eq(RUserParam::getParamId, currMsg.getParamId()).list();

                               //拿到list,取出userId
                               if (CollectionUtil.isNotEmpty(userParams)) {
                                   for (RUserParam userParam : userParams) {
                                       //生成钉钉消息对象
                                       messageList.add(new Message(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG, JacksonUtil.toJsonString(transToDingTalkMessage(currMsg.getSatellite(), currMsg.getMessage(), "11111111")).getBytes()));
                                       /* 生成用户推送消息*/
                                       WebSocketMessage websocketMsg = new WebSocketMessage(WebSocketPushEnum.USER, userParam.getUserId().toString(), currMsg.getMessage());
                                       messageList.add(new Message(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, JacksonUtil.toJsonString(websocketMsg).getBytes()));
                                       RUserSubscribe addMsg = new RUserSubscribe();
                                       addMsg.setUserId(userParam.getUserId());
                                       addMsg.setMessageId(currMsg.getId());
                                       addUserSubscribeList.add(addMsg);
                                   }
                                   userSubscribeService.saveBatch(addUserSubscribeList);
                               }
                           }
                       }
                       //批量插入MQ
                       rocketMQService.batchSend(messageList);
                       redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramDataMap);
                    });
                   // log.info( "@@@@@@@@@@@@@@@     "+(System.currentTimeMillis()-startTime)+" ms");
                    if ((System.currentTimeMillis()- timesMap.get(Thread.currentThread().getName()) > 200)){
                        log.info( "{}   @@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@ {}",paramDataList.size(), (System.currentTimeMillis()- timesMap.get(Thread.currentThread().getName())));
                    }


                } catch (Exception e) {
                    e.printStackTrace();
                    log.error("", e);
                }

            }

            return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
        });
        consumer.start();
    }

    private DingTalkMessage transToDingTalkMessage(BSatellite satellite, String message, String mobile) {
        DingTalkMessage msg = new DingTalkMessage(satellite.getId(), satellite.getCnName(), message, 0);
        List<String> smobileList = new ArrayList<>();
        smobileList.add(mobile);
        msg.setMobileList(smobileList);
        return msg;
    }

    private BSatellite getsatelliteInfo(Long satelliteId){
        BSatellite satellite = satelliteMap.get(satelliteId);
        if(ObjectUtils.isEmpty(satellite)){
                      BSatellite satelliteVal = JacksonUtil.parseObject(redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_BSATELLITE,
                              satelliteId.toString()).toString(), BSatellite.class);
            satelliteMap.put(satelliteId,satelliteVal);
            return  satelliteVal;
        }
        return satellite;
    }
}