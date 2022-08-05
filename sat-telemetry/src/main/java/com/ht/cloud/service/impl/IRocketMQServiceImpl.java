package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.core.incrementer.DefaultIdentifierGenerator;
import com.ht.cloud.service.IRocketMQService;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;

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
}
