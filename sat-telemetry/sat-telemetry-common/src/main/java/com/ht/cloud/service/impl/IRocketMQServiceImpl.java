package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.core.incrementer.DefaultIdentifierGenerator;
import com.ht.cloud.service.IRocketMQService;
import com.ht.cloud.utils.JacksonUtil;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.SendStatus;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2022-06-19
 **/
@Slf4j
@Service
public class IRocketMQServiceImpl implements IRocketMQService {

    @Autowired
    public RocketMQTemplate rocketMQTemplate;

    @Autowired
    public RocketMQTemplate rocketMQOrderlyTemplate;

    private final DefaultIdentifierGenerator orderlyIdGenerator = new DefaultIdentifierGenerator();

    @PostConstruct
    public void init() {
        rocketMQOrderlyTemplate.setMessageQueueSelector((mqs, msg, arg) -> mqs.get(0));
    }

    @Override
    public void syncSendOrderly(String destination, Object message) {
        rocketMQOrderlyTemplate.syncSendOrderly(
                destination,
                JacksonUtil.toJsonString(message),
                orderlyIdGenerator.nextId(this).toString());
    }

    @Override
    public void syncBatchSendOrderly(String destination, List<Message<String>> messages) {
        try {
            rocketMQOrderlyTemplate.syncSendOrderly(destination, messages, orderlyIdGenerator.nextId(this).toString());
        } catch (Exception e) {
            String caused = e.getCause().getMessage();
            if (caused.contains("timeout")) {
                this.syncBatchSendOrderly(destination, messages);
                return;
            }
            e.printStackTrace();
        }
    }

    @Override
    public void asyncSend(String destination, Object message) {
        rocketMQTemplate.asyncSend(destination, JacksonUtil.toJsonString(message), new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                // 发送失败
                if (!SendStatus.SEND_OK.equals(sendResult.getSendStatus())) {
                    log.error(destination + "发送失败..." + sendResult.getMsgId());
                }
            }

            @Override
            public void onException(Throwable e) {
                log.error(e.getMessage(), e);
            }
        });

    }

    @Override
    public void asyncSendOrderly(String destination, Object message) {
        rocketMQTemplate.asyncSendOrderly(destination, JacksonUtil.toJsonString(message), orderlyIdGenerator.nextId(this).toString(), new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                // 发送失败
                if (!SendStatus.SEND_OK.equals(sendResult.getSendStatus())) {
                    log.error(destination + "发送失败..." + sendResult.getMsgId());
                }
            }

            @Override
            public void onException(Throwable e) {
                log.error(e.getMessage(), e);
            }
        });
    }
}
