package com.ht.cloud.config.rocketmq;

import java.util.List;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;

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

import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.netty.client.factory.InstructionFactory;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.service.ISDingTalkRobotService;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class InstructionMsgConsumer {

	@Autowired
	public ISDingTalkRobotService dingTalkRobotService;

	@Resource
	private DefaultMQProducer defaultMQProducer;

	@Autowired
	private RocketMQProperties rocketMQProperties;

	public void start() throws Exception {
		DefaultMQPushConsumer consumer = new DefaultMQPushConsumer(
				RocketMQGlobalConstant.CONSUMER_INSTRUCTION_DATA_GROUP);
		consumer.setNamesrvAddr(rocketMQProperties.getNameServer());

		// 消费者去broker拉取消息时，一次拉取多少条
		consumer.setPullBatchSize(1024);
		// 消费线程数最大值
		consumer.setConsumeThreadMax(40);
		// 单队列并行消费允许的最大跨度取值范围
		consumer.setConsumeConcurrentlyMaxSpan(5000);
		// 是拉消息本地队列缓存消息最大数
		consumer.setPullThresholdForQueue(2500);

		consumer.subscribe(RocketMQGlobalConstant.TOPIC_INSTRUCTION_DATA_MSG, "*");

		consumer.setMessageListener(new MessageListenerConcurrently() {
			@Override
			public ConsumeConcurrentlyStatus consumeMessage(List<MessageExt> msgs, ConsumeConcurrentlyContext context) {
				for (Message msg : msgs) {
					// 返回失败消息会自行重发

					if (null == msg) {
						log.info("返回失败消息自行重发");
						return ConsumeConcurrentlyStatus.RECONSUME_LATER;
					}
					BaseInstructionClient clientInfo = InstructionFactory.getInstance().get(1L);
					// 当前服务没有对应卫星指令发送服务，返回给MQ，让MQ再次匹配节点
					if (null == clientInfo) {
						return ConsumeConcurrentlyStatus.RECONSUME_LATER;
					}
					String bodyInfo = new String(msg.getBody());
					log.info("bodyInfo==>>>{}", bodyInfo);
					InstructionDataMessage data = JacksonUtil.parseObject(bodyInfo, InstructionDataMessage.class);
					clientInfo.sendInstructions(data);
				}
				return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
			}
		});
		consumer.start();
		log.info("InstructionMsgConsumer  start");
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
