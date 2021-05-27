package com.ht.cloud.service;

public interface RocketMQService {

    /**
     * 异步推送消息到MQ消息队列
     * 
     * @param destination
     *            渠道
     * @param message
     *            消息对象
     */
    void asyncSend(String destination, Object message);

}
