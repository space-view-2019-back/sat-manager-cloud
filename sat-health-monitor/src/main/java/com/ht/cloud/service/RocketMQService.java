package com.ht.cloud.service;

import org.apache.rocketmq.common.message.Message;

import java.util.List;

public interface RocketMQService {

	void asyncSend(String destination, Object message);

	void batchSend(List<Message> messageList);

}
