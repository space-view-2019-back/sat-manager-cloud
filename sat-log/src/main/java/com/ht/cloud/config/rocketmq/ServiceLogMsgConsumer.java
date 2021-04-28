package com.ht.cloud.config.rocketmq;

import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.service.IServiceLogService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import lombok.extern.slf4j.Slf4j;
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
public class ServiceLogMsgConsumer {

    @Autowired
    public IServiceLogService serviceLogService;

    @Autowired
    private RocketMQProperties rocketMQProperties;

    /**
     * @throws Exception
     */
    public void start() throws Exception {
        DefaultMQPushConsumer consumer = new DefaultMQPushConsumer(RocketMQGlobalConstant.CONSUMER_SERVICE_LOG_MSG_GROUP);
        consumer.setNamesrvAddr(rocketMQProperties.getNameServer());

        //消费者去broker拉取消息时，一次拉取多少条
        consumer.setPullBatchSize(1024);
        //消费线程数最大值
        consumer.setConsumeThreadMax(40);
        //单队列并行消费允许的最大跨度取值范围
        consumer.setConsumeConcurrentlyMaxSpan(5000);
        //是拉消息本地队列缓存消息最大数
        consumer.setPullThresholdForQueue(2500);

        consumer.subscribe(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, "*");

        consumer.setMessageListener(new MessageListenerConcurrently() {
            @Override
            public ConsumeConcurrentlyStatus consumeMessage(List<MessageExt> msgs,
                                                            ConsumeConcurrentlyContext context) {
                for (Message msg : msgs) {
                    // 返回失败消息会自行重发
                    if (null == msg) {
                        log.info("返回失败消息自行重发");
                        return ConsumeConcurrentlyStatus.RECONSUME_LATER;
                    }
                    String msgStr = new String(msg.getBody());
                    SServiceLog message = JacksonUtil.parseObject(msgStr, SServiceLog.class);
                    log.info("ServiceLogMsgConsumer 接收到日志{}", msgStr);
                    //检查实体格式
                    try {
                        if (ServiceLogUtil.checkSuccess(ServiceLogTypeEnum.getEtyByType(message.getType()), message.getContent(), message.getTypeInfo())
                                && ServiceLogUtil.isJsonFormat(message.getContent())) {
                            serviceLogService.save(message);
                        }
                    } catch (Exception e) {
                        log.error("message 格式错误，请检查{},{}", msgStr, e.getMessage());
                    }
                }
                return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
            }
        });
        consumer.start();
        log.info("ServiceLogMsgConsumer  start");
    }

    @PostConstruct
    public void init() {
        try {
            start();
        } catch (Exception e) {
            log.info(e.getMessage(), e);
        }
    }

}


