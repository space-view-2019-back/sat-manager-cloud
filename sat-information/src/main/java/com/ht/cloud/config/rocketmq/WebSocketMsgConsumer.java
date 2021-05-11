package com.ht.cloud.config.rocketmq;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.PostConstruct;

import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyContext;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.common.protocol.heartbeat.MessageModel;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.websocket.push.InfoWebSocket;

import lombok.extern.slf4j.Slf4j;
import net.logstash.logback.encoder.org.apache.commons.lang3.ObjectUtils;

@Slf4j
@Component
public class WebSocketMsgConsumer {

	@Autowired
	private RocketMQProperties rocketMQProperties;

	public void start() throws Exception {
		DefaultMQPushConsumer consumer = new DefaultMQPushConsumer(
				RocketMQGlobalConstant.CONSUMER_WEBSOCKET_PUSH_MSG_GROUP);
		consumer.setNamesrvAddr(rocketMQProperties.getNameServer());
		// 消费者去broker拉取消息时，一次拉取多少条
		consumer.setPullBatchSize(1024);
		// 消费线程数最大值
		consumer.setConsumeThreadMax(40);
		// 单队列并行消费允许的最大跨度取值范围
		consumer.setConsumeConcurrentlyMaxSpan(5000);
		// 是拉消息本地队列缓存消息最大数
		consumer.setPullThresholdForQueue(2500);
		// 广播模式,避免不同服务器上的用户丢失消息
		consumer.setMessageModel(MessageModel.BROADCASTING);

		consumer.subscribe(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, "*");
		consumer.setMessageListener(new MessageListenerConcurrently() {
			@Override
			public ConsumeConcurrentlyStatus consumeMessage(List<MessageExt> msgs, ConsumeConcurrentlyContext context) {
				for (Message msg : msgs) {
					// 返回失败消息会自行重发
					if (null == msg) {
						log.info("返回失败消息自行重发");
						return ConsumeConcurrentlyStatus.RECONSUME_LATER;
					}
					String msgInfo = new String(msg.getBody());
					log.info("<<<===== {} ===>>>", msgInfo);
					String msgBody = new String(msg.getBody());
					List<WebSocketMessage> messageList = new ArrayList<>();
					//截取第一个字符串，判读是否为数组
					if(StrUtil.isLeftBracket(msgBody.substring(0, 1))) {
						messageList = JacksonUtil.parseObject(msgBody, new TypeReference<List<WebSocketMessage>>() {});
					}else {
						WebSocketMessage message = JacksonUtil.parseObject(msgBody, WebSocketMessage.class);
						messageList.add(message);
					}
					for (int index = 0,msgLength = messageList.size(); index <msgLength ; index++) {
						WebSocketMessage message = messageList.get(index);
						if(ObjectUtils.isNotEmpty(WebSocketPushEnum.getEnum(message.getType()))) {
							InfoWebSocket.onMessage(message);
						}
					}
				}
				return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
			}
		});
		consumer.start();
		log.info("WebSocketMsgConsumer  start");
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
