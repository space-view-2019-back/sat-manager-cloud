package com.ht.cloud.rocketMq;


import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.service.IBInstructionRuleService;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import javax.annotation.PostConstruct;

/**
 * @program: sat-satellite
 * @description: Telemetry指令健康判读实现类
 * @author: JiachengLai
 * @create: 2021-03-31
 **/

@Slf4j
@Component
public class TelemetryMsgConsumer {
    @Autowired
    private RocketMQProperties properties;

    @Autowired
    private IBInstructionRuleService instructionRuleService;

    @PostConstruct
    public void consume() throws Exception {
        DefaultMQPushConsumer consumer = new DefaultMQPushConsumer(RocketMQGlobalConstant.CONSUMER_INSTRUCTION_PREJUDGE_DATA_MSG);
        consumer.setNamesrvAddr(properties.getNameServer());
        consumer.setPullBatchSize(1024); // consumer去broker中拉取的消费条数，[1,1024]
        consumer.setConsumeMessageBatchMaxSize(1); // 批量消费消息最大条数，[1,1024],默认1
        consumer.setConsumeThreadMin(20); // 最大消费线程数
        consumer.setConsumeThreadMax(64); // 最小消费线程数
        consumer.setConsumeConcurrentlyMaxSpan(5000); // 单队列并行消费允许的最大跨度
        consumer.setPullThresholdForTopic(3000); // 拉消息本地队列缓存消息最大数
        consumer.subscribe(RocketMQGlobalConstant.TOPIC_INSTRUCTION_PREJUDGE_DATA_MSG, "*");//自动上注指令直接来自Mq,获取到指令id
        consumer.setMessageListener((MessageListenerConcurrently) (list, consumeConcurrentlyContext) -> {
            for (MessageExt messageExt : list) {
                if (messageExt == null) {
                    return ConsumeConcurrentlyStatus.RECONSUME_LATER;
                }
                BTelemetryPlan telemetryPlan = JacksonUtil.parseObject(new String(messageExt.getBody()), BTelemetryPlan.class);
                try {
                    instructionRuleService.startPreJudge(telemetryPlan);
                } catch (Exception e) {
                    log.info("指令健康状态判读失败", e);
                }
            }
            return null;
        });
        consumer.start();   //这个start就是触发条件
        //就是这里,这里有两个触发条件,一个是做前判,一个做后判,但是前判后判的逻辑都在同一个方法里面,那该怎么设计这个方法比较好
        DefaultMQPushConsumer consumer1 = new DefaultMQPushConsumer(RocketMQGlobalConstant.CONSUMER_INSTRUCTION_BACKPREJUDGE_DATA_MSG);
        consumer1.setNamesrvAddr(properties.getNameServer());
        consumer1.setPullBatchSize(1024); // consumer去broker中拉取的消费条数，[1,1024]
        consumer1.setConsumeMessageBatchMaxSize(1); // 批量消费消息最大条数，[1,1024],默认1
        consumer1.setConsumeThreadMin(20); // 最大消费线程数
        consumer1.setConsumeThreadMax(64); // 最小消费线程数
        consumer1.setConsumeConcurrentlyMaxSpan(5000); // 单队列并行消费允许的最大跨度
        consumer1.setPullThresholdForTopic(3000); // 拉消息本地队列缓存消息最大数
        consumer1.subscribe(RocketMQGlobalConstant.TOPIC_INSTRUCTION_BACKJUDGE_DATA_MSG, "*");//自动上注指令直接来自Mq,获取到指令id
        consumer1.setMessageListener((MessageListenerConcurrently) (list, consumeConcurrentlyContext) -> {
            for (MessageExt messageExt : list) {
                if (messageExt == null) {
                    return ConsumeConcurrentlyStatus.RECONSUME_LATER;
                }
                BTelemetryPlan telemetryPlan = JacksonUtil.parseObject(new String(messageExt.getBody()), BTelemetryPlan.class);
                try {
                   instructionRuleService.startBackJudge(telemetryPlan);
                } catch (Exception e) {
                    log.info("指令健康状态判读失败", e);
                }
            }
            return null;
        });
        consumer1.start();
    }
}