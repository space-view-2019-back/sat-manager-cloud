package com.ht.cloud.service;


import org.springframework.messaging.Message;

import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2022-06-19
 **/
public interface IRocketMQService {
    void syncSendOrderly(String destination, Object message);

    void syncBatchSendOrderly(String destination, List<Message<String>> messages);

    void asyncSend(String destination, Object message);

    void asyncSendOrderly(String destination, Object message);
}
