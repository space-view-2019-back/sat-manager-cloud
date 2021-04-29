package com.ht.cloud.config.rocketmq;

import java.util.List;

import javax.annotation.PostConstruct;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyContext;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.sender.InstructionSendCenter;
import com.ht.cloud.sender.InstructionSendThread;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class InstructionMessageConsumer {

	@Autowired
	private RocketMQProperties rocketMQProperties;
	
	@Autowired
	private IRedisService redisService;

	public void start() throws Exception {
		DefaultMQPushConsumer consumer = new DefaultMQPushConsumer(RocketMQGlobalConstant.CONSUMER_INSTRUCTION_PREJUDGE_DATA_MSG);
		consumer.setNamesrvAddr(rocketMQProperties.getNameServer());

		// 消费者去broker拉取消息时，一次拉取多少条
		consumer.setPullBatchSize(1024);
		// 消费线程数最大值
		consumer.setConsumeThreadMax(40);
		// 单队列并行消费允许的最大跨度取值范围
		consumer.setConsumeConcurrentlyMaxSpan(5000);
		// 是拉消息本地队列缓存消息最大数
		consumer.setPullThresholdForQueue(2500);
		consumer.subscribe(RocketMQGlobalConstant.TOPIC_INSTRUCTION_PREJUDGE_DATA_MSG, "*");

		consumer.setMessageListener(new MessageListenerConcurrently() {
			@Override
			public ConsumeConcurrentlyStatus consumeMessage(List<MessageExt> msgs, ConsumeConcurrentlyContext context) {
				for (Message msg : msgs) {
					// 返回失败消息会自行重发
					if (ObjectUtils.isNotEmpty(msg)) {
						String data =new String(msg.getBody());
						log.info("接收到数据==>> "+data);
						InstructionDataMessage message = JacksonUtil.parseObject(data, InstructionDataMessage.class);
						//获取对应线程
						InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(message.getSatelliteId());
						//需要开始指令前判
						if(InstructionStatusEnum.PREJUDGE_GOING.getStatus().equals(message.getSendStatus())) {
							//标识当前卫星过境，保留对应的圈次信息到缓存,等待下一个圈次
							String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INSTRUCTION_SATELLITE_ID, message.getSatelliteId());
							redisService.set(redisKey, message.getTelemetryPlanId(), 60*60);
							thread = new InstructionSendThread(message);
							//放入map ,线程启动
							InstructionSendCenter.satIdSendThreadMap.put(message.getSatelliteId(), thread);
							thread.start();
							break;
						}
						//如果是中止指令
						if(InstructionStatusEnum.STOP_SEND.getStatus().equals(message.getSendStatus())
								&& ObjectUtils.isNotEmpty(thread)) {
							log.info("尝试停止{}",thread.getName());
							//是否已经停止
							if(thread.isStop()) {
								log.info("{} 已经停止，无须再次停止！！",thread.getName());
							}else {
								thread.stopThread();
								log.info("{}已停止",thread.getName());
							}
							break;
						}
					}
				}
				return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
			}
		});
		consumer.start();
		log.info("InstructionMessageConsumer  start");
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
