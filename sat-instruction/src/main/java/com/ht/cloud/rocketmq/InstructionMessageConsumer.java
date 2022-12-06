package com.ht.cloud.rocketmq;

import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.QueueStatusEnum;
import com.ht.cloud.sender.InstructionSendCenter;
import com.ht.cloud.sender.InstructionSendThread;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyContext;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.List;

@Slf4j
@Component
public class InstructionMessageConsumer {

    @Autowired
    private RocketMQProperties rocketMQProperties;

    public void start() throws Exception {
        DefaultMQPushConsumer consumer =
                new DefaultMQPushConsumer(RocketMQGlobalConstant.CONSUMER_INSTRUCTION_STATUS_MSG_GROUP);
        consumer.setNamesrvAddr(rocketMQProperties.getNameServer());

        // 消费者去broker拉取消息时，一次拉取多少条
        consumer.setPullBatchSize(1024);
        // 消费线程数最大值
        consumer.setConsumeThreadMax(40);
        // 单队列并行消费允许的最大跨度取值范围
        consumer.setConsumeConcurrentlyMaxSpan(5000);
        // 是拉消息本地队列缓存消息最大数
        consumer.setPullThresholdForQueue(2500);
        consumer.subscribe(RocketMQGlobalConstant.TOPIC_INSTRUCTION_STATUS_MSG, "*");

        consumer.setMessageListener(new MessageListenerConcurrently() {
            @Override
            public ConsumeConcurrentlyStatus consumeMessage(List<MessageExt> msgs, ConsumeConcurrentlyContext context) {
                for (Message msg : msgs) {
                    // 返回失败消息会自行重发
                    if (ObjectUtils.isNotEmpty(msg)) {
                        String data = new String(msg.getBody());
                        log.info("接收到数据==>> " + data);
                        InstructionDataMessage message = JacksonUtil.parseObject(data, InstructionDataMessage.class);
                        InstructionSendCenter.checkThread(message);
                    }
                }
                return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
            }
        });
        consumer.start();
        log.info("InstructionMessageConsumer  start");
    }

    @PostConstruct
    public void init() throws Exception {
        try {
            start();
        } catch (Exception e) {
            log.info(e.getMessage(), e);
        }
    }

}
