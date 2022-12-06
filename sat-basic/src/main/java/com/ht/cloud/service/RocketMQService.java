package com.ht.cloud.service;

public interface RocketMQService {

    void asyncSend(String destination, Object message);

    void asyncSendOrderly(String destination, Object message);
}
