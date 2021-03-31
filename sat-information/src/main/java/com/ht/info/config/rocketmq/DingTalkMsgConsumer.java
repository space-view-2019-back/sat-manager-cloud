package com.ht.info.config.rocketmq;

import java.time.LocalDateTime;

import javax.annotation.Resource;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.alibaba.fastjson.JSON;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.info.service.ISDingTalkRobotService;

import lombok.extern.slf4j.Slf4j;

@Component
@RocketMQMessageListener(topic =RocketMQGlobalConstant.TOPIC_DING_TALK_MSG,consumerGroup = RocketMQGlobalConstant.CONSUMER_DING_TALK_MSG_GROUP)
@Slf4j
public class DingTalkMsgConsumer implements RocketMQListener<DingTalkMessage> {

	@Autowired
    public ISDingTalkRobotService dingTalkRobotService;
	
	@Resource
	private DefaultMQProducer defaultMQProducer;
	
	@Override
	public void onMessage(DingTalkMessage message) {
		//检查实体格式
		if(ObjectUtils.isEmpty(message.getSatelliteId())
				|| StringUtils.isEmpty(message.getTitle())
				|| StringUtils.isEmpty(message.getContent())
				|| ObjectUtils.isEmpty(DingTalkLogEnum.getEntityByCode(message.getType()))) {
			log.error("message 格式错误，请检查"+JSON.toJSONString(message));
			return ;
		}
		boolean isSendSuccess = dingTalkRobotService.sendDingTalkMessage(message);
		//如果没有发送成功,放至延时队列
		if(!isSendSuccess) {
			log.info(DateUtil.formatByDefault(LocalDateTime.now())+" :未匹配到机器人，延时10S再次尝试");
			Message sendMsg = new Message("topic_ding_talk_msg",JacksonUtil.toJsonString(message).getBytes());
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


