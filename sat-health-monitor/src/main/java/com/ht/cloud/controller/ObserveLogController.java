package com.ht.cloud.controller;

import java.time.LocalDateTime;

import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.utils.ReceiveMessageUtil;
import com.ht.cloud.utils.ServiceUtil;

import lombok.extern.slf4j.Slf4j;

/**
 * @author WangHuan
 * @date 2021年5月7日
 */
@Slf4j
@RestController
@RequestMapping("/observeLog")
public class ObserveLogController {

	/**
	 * 根据卫星生成对应的观测消息.目前只支持鸿雁
	 * @param satelliteId   卫星id
	 * @param satelliteName 卫星名称
	 * @param startTime     入境时间
	 * @param endTime       出境时间
	 */
	@PostMapping("/generate")
	public void observeLogGenerate(@RequestParam("satelliteId") Long satelliteId,@RequestParam("satelliteName") String satelliteName, 
			@RequestParam("startTime") LocalDateTime startTime,@RequestParam("endTime") LocalDateTime endTime) {
		
		if(!"DES1".equals(satelliteName)) {
			log.error("目前只支持鸿雁发送观测日志！！！！！！");
			return;
		}
		DingTalkMessage msg = ReceiveMessageUtil.sendDes1Record(satelliteId,satelliteName, startTime, endTime);
		ServiceUtil.util.rocketMQTemplate.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG, msg,new SendCallback() {
			@Override
			public void onSuccess(SendResult sendResult) {
			}
			@Override
			public void onException(Throwable e) {
			}
		});
		
	}
}
