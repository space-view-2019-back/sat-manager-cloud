package com.ht.cloud.config.rocketmq;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyContext;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.alibaba.fastjson.JSON;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.service.ISDingTalkRobotService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class DingTalkMsgConsumer {

	@Autowired
	public ISDingTalkRobotService dingTalkRobotService;

	@Resource
	private DefaultMQProducer defaultMQProducer;

	@Autowired
	private RocketMQProperties rocketMQProperties;

	public void start() throws Exception {
		DefaultMQPushConsumer consumer = new DefaultMQPushConsumer(RocketMQGlobalConstant.CONSUMER_DING_TALK_MSG_GROUP);
		consumer.setNamesrvAddr(rocketMQProperties.getNameServer());

		// 消费者去broker拉取消息时，一次拉取多少条
		consumer.setPullBatchSize(1024);
		// 消费线程数最大值
		consumer.setConsumeThreadMax(40);
		// 单队列并行消费允许的最大跨度取值范围
		consumer.setConsumeConcurrentlyMaxSpan(5000);
		// 是拉消息本地队列缓存消息最大数
		consumer.setPullThresholdForQueue(2500);

		consumer.subscribe(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG, "*");

		consumer.setMessageListener(new MessageListenerConcurrently() {
			@Override
			public ConsumeConcurrentlyStatus consumeMessage(List<MessageExt> msgs, ConsumeConcurrentlyContext context) {
				for (Message msg : msgs) {
					// 返回失败消息会自行重发
					if (null == msg) {
						log.info("返回失败消息自行重发");
						return ConsumeConcurrentlyStatus.RECONSUME_LATER;
					}
					String msgBody = new String(msg.getBody());
					List<DingTalkMessage> messageList = new ArrayList<>();
					//截取第一个字符串，判读是否为数组
					if(StrUtil.isLeftBracket(msgBody.substring(0, 1))) {
						messageList = JacksonUtil.parseObject(msgBody, new TypeReference<List<DingTalkMessage>>() {});
					}else {
						DingTalkMessage message = JacksonUtil.parseObject(msgBody, DingTalkMessage.class);
						messageList.add(message);
					}
					for (int index = 0,msgLength = messageList.size(); index <msgLength ; index++) {
						DingTalkMessage message = messageList.get(index);
						// 检查实体格式
						if (ObjectUtils.isEmpty(message.getSatelliteId()) || StringUtils.isEmpty(message.getTitle())
								|| StringUtils.isEmpty(message.getContent())
								|| ObjectUtils.isEmpty(DingTalkLogEnum.getEntityByCode(message.getType()))) {
							log.error("message 格式错误，请检查" + JSON.toJSONString(message));
							return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
						}
						boolean isSendSuccess = dingTalkRobotService.sendDingTalkMessage(message);
						// 如果没有发送成功,放至延时队列
						if (!isSendSuccess) {
							log.info("{}:未发送成功，延时10S再次尝试卫星ID{}==级别{}", DateUtil.formatByDefault(LocalDateTime.now()),
									message.getSatelliteId(), message.getLevel());
							Message sendMsg = new Message(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG,
									JacksonUtil.toJsonString(message).getBytes());
							// 设置延时等级3,这个消息将在10s之后发送(现在只支持固定的几个时间,详看delayTimeLevel)
							sendMsg.setDelayTimeLevel(3);
							try {
								defaultMQProducer.send(sendMsg);
							} catch (Exception e) {
								log.error(e.getMessage());
							}
						}
					}
				}
				return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
			}
		});
		consumer.start();
		log.info("DingTalkMsgConsumer  start");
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
