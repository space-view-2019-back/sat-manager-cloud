package com.ht.cloud.config.rocketmq;

import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.enums.InstructionStatusEnum;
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
                        // 获取对应线程
                        InstructionSendThread thread =
                                InstructionSendCenter.satIdSendThreadMap.get(message.getTelemetryPlanId());
                        InstructionStatusEnum instructionStatus =
                                InstructionStatusEnum.getEnum(message.getSendStatus());
                        switch (instructionStatus) {
                            case PREJUDGE_GOING:
                                /*如果队列是发送暂停状态，继续发送*/
                                if (ObjectUtils.isNotEmpty(thread)) {
                                    if (!thread.getAutoStart()) {
                                        try {
                                            thread.autoStart(message);
                                        } catch (Exception e) {
                                            log.error(e.getMessage(), e);
                                        }
                                    } else if (thread.isSuspend() && !thread.isStop()) {
                                        try {
                                            thread.resumeThread(message.getQueueDesc(), false);
                                        } catch (Exception e) {
                                            log.error(e.getMessage(), e);
                                        }
                                    }
                                } else if (ObjectUtils.isEmpty(thread)) {
                                    thread = new InstructionSendThread(message);
                                    // 放入map ,线程启动
                                    InstructionSendCenter.satIdSendThreadMap.put(message.getTelemetryPlanId(), thread);
                                    try {
                                        thread.init(true);
                                    } catch (Exception e) {
                                        log.error(e.getMessage(), e);
                                    }
                                }
                                break;
                            case HANDLE_WAITING:
                                // 如果是暂停指令
                                if (ObjectUtils.isNotEmpty(thread)) {
                                    log.info("尝试暂停{}", thread.getName());
                                    // 是否已经停止
                                    if (thread.isSuspend() || thread.isStop()) {
                                        log.info("{} 暂停失败，当前线程 暂停{} ,中止{}", thread.getName(), thread.isSuspend(),
                                                thread.isStop());
                                    } else {
                                        try {
                                            thread.suspendThread(message.getQueueDesc());
                                        } catch (Exception e) {
                                            log.error(e.getMessage(), e);
                                        }
                                        log.info("{}已暂停", thread.getName());
                                    }
                                    continue;
                                }
                                break;
                            case STOP_SEND:
                                // 如果是中止指令
                                if (ObjectUtils.isNotEmpty(thread)) {
                                    log.info("尝试停止{}", thread.getName());
                                    // 是否已经停止
                                    if (thread.isStop()) {
                                        log.info("{} 已经停止，无须再次停止！！", thread.getName());
                                    } else {
                                        try {
                                            thread.stopThread(message.getQueueDesc());
                                        } catch (Exception e) {
                                            log.error(e.getMessage(), e);
                                        }
                                        log.info("{}已停止", thread.getName());
                                    }
                                    InstructionSendCenter.satIdSendThreadMap.remove(message.getTelemetryPlanId());
                                    continue;
                                }
                            default:
                                break;
                        }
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
