package com.ht.cloud.config.rocketmq;

import cn.hutool.core.collection.CollectionUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.service.IServiceLogService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.LinkedList;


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

        consumer.setMessageListener((MessageListenerConcurrently) (msgs, context) -> {
            for (Message msg : msgs) {
                // 空消息不做处理
                if (null == msg) {
                    return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
                }
                String msgBody = new String(msg.getBody());
                log.info("ServiceLogMsgConsumer 接收到日志{}", msgBody);
                LinkedList<SServiceLog> messageList = new LinkedList<>();
                //截取第一个字符串，判读是否为数组
                if(StrUtil.isLeftBracket(msgBody.substring(0, 1))) {
                    messageList = JacksonUtil.parseObject(msgBody, new TypeReference<LinkedList<SServiceLog>>() {});
                }else {
                    SServiceLog message = JacksonUtil.parseObject(msgBody, SServiceLog.class);
                    messageList.add(message);
                }
                LinkedList<SServiceLog> saveLogs = new LinkedList<>();
                for (int index = 0,msgLength = messageList.size(); index <msgLength ; index++) {
                    SServiceLog message = messageList.get(index);
                    //检查实体格式
                    if (!ServiceLogUtil.checkSuccess(ServiceLogTypeEnum.getEtyByType(message.getType()), message.getContent(), message.getTypeInfo())
                            ||  !ServiceLogUtil.isJsonFormat(message.getContent())) {
                        log.error("message 格式错误，请检查{}", msgBody);
                        continue;
                    }
                    saveLogs.add(message);
                }
                if(CollectionUtil.isNotEmpty(saveLogs)) {
                    serviceLogService.saveBatch(saveLogs);
                }
            }
            return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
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

    public static void main(String[] args) {
        LinkedList<SServiceLog> messageList = new LinkedList<>();

        SServiceLog lgo1 = new SServiceLog();
        lgo1.setContent("11111111");


        SServiceLog lgo2 = new SServiceLog();
        lgo2.setContent("22222222");

        SServiceLog lgo3 = new SServiceLog();
        lgo3.setContent("333");

        messageList.add(lgo2);
        messageList.add(lgo3);
        messageList.add(lgo1);


        for (int index = 0,msgLength = messageList.size(); index <msgLength ; index++) {
            SServiceLog message = messageList.get(msgLength);
            //检查实体格式
            if ("333".equals(message.getContent())) {
                messageList.remove(index);
                msgLength = messageList.size();
                continue;
            }
        }
        System.out.println(messageList);
    }
}


