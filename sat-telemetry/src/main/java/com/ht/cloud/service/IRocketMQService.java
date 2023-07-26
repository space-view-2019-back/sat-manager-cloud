package com.ht.cloud.service;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2022-06-19
 **/
public interface IRocketMQService {
    void syncSendOrderly(String destination, Object message);

    void asyncSend(String destination, Object message);

    void asyncSendOrderly(String destination, Object message);
}
