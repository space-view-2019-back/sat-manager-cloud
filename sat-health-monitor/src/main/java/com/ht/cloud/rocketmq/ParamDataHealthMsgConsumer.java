package com.ht.cloud.rocketmq;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.IBParamRuleService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.omg.CORBA.PRIVATE_MEMBER;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.script.ScriptException;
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
    IRedisService redisService;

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
        consumer.setConsumeMessageBatchMaxSize(1); // 批量消费消息最大条数，[1,1024],默认1
        consumer.setConsumeThreadMin(20); // 最大消费线程数
        consumer.setConsumeThreadMax(64); // 最小消费线程数
        consumer.setConsumeConcurrentlyMaxSpan(5000); // 单队列并行消费允许的最大跨度
        consumer.setPullThresholdForTopic(3000); // 拉消息本地队列缓存消息最大数
        consumer.subscribe(RocketMQGlobalConstant.TOPIC_PARAM_DATA_HEALTH_MSG, "*");
        consumer.setMessageListener((MessageListenerConcurrently) (list, consumeConcurrentlyContext) -> {
            for (MessageExt messageExt : list) {
                if (messageExt == null) {
                    return ConsumeConcurrentlyStatus.RECONSUME_LATER;
                }
                //从mq中获取paramData
                BParamData paramData = JacksonUtil.parseObject(new String(messageExt.getBody()), BParamData.class);
                //如果为延时类型,直接入库
                if (paramData.getDelayFlag()) {
                    paramDataService.save(paramData);
                } else {
                    //如果诶非延时类型,则判读
                    Long paraId = paramData.getParamId();
                    //参数对应的卫星
                    BSatellite satellite = JacksonUtil.parseObject(redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE_ID, paramData.getSatelliteId().toString()).toString(), BSatellite.class);
                    Object paraDataJson = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID, paraId.toString());
                    BParamRule paramRule = JacksonUtil.parseObject(paraDataJson.toString(), BParamRule.class);
                    // 获取对应的参数信息
                    Object paraDataJson1 = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID, paramData.getParamId().toString());
                    BParam bParam = JacksonUtil.parseObject(paraDataJson1.toString(), BParam.class);
                    // 接收到消息后进行健康状态判读
                    if (null != paramRule) {
                        try {
                            paramRuleService.healthCheck(bParam,satellite, paramData, paramRule);
                        } catch (ScriptException e) {
                            log.info("判读错误", e);
                        }
                    } else {
                        log.info("该参数无判读规则");
                    }
                }
            }
            return null;
        });
        consumer.start();
    }
}