package com.ht.cloud.netty.client.instruction;

import java.time.LocalDateTime;
import java.util.List;

import com.ht.cloud.bo.CRTInstructionData;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.netty.client.BaseClientInitialize;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ServiceUtil;

import lombok.extern.slf4j.Slf4j;

/**
 * @program: SatManager
 * @description:
 * @author: JiachengLai
 * @create: 2020-01-14
 **/

@Slf4j
public class BaseInstructionClient extends BaseClient {

	public BaseInstructionClient(String host, int port, BSatellite satellite, String clientDesc) {
		super(host, port, satellite, clientDesc);
	}

	public void connect() {
		setHandler(new BaseClientInitialize(this, null));
		super.connect();
	}

	/**
	 * 获取本圈次指令
	 */
	public void getInstructions() {
		log.info("{} 开始获取圈次指令",getSatellite().getCnName());
		/* 查看本次参数接收有无对应圈次 */
		LocalDateTime now = LocalDateTime.now();
		List<BTelemetryPlan> planList = ServiceUtil.util.telemetryPlanService.lambdaQuery()
				.select(BTelemetryPlan::getId)
				.between(BTelemetryPlan::getScheduledStartTime, now.minusMinutes(15), now.plusMinutes(15))
				.eq(BTelemetryPlan::getSatelliteId, getSatellite().getId())
				.orderByAsc(BTelemetryPlan::getScheduledStartTime).list();
		if (!planList.isEmpty()) {
			// 获取当前圈次
			BTelemetryPlan currentPlan = planList.get(0);
			InstructionDataMessage sendData = new InstructionDataMessage();
			sendData.setSatelliteId(getSatellite().getId());
			sendData.setTelemetryPlanId(currentPlan.getId());
			sendData.setSatelliteName(getSatellite().getCnName());
			sendData.setSendStatus(InstructionStatusEnum.PREJUDGE_GOING.getStatus());
			/* CALL 指令前判 MQ##### */
			ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_INSTRUCTION_STATUS_MSG,
					sendData);
			log.info("卫星ID {},圈次指令Id{},已推送至MQ，等待前判",sendData.getSatelliteName(),sendData.getTelemetryPlanId());
		}
	}
	
	/**
	 * 卫星假出境，暂停指令发送
	 * @param currentPlan
	 */
	public void suspendSendInstructions(BTelemetryPlan currentPlan) {
		// 获取当前圈次
		InstructionDataMessage sendData = new InstructionDataMessage();
		sendData.setSatelliteId(getSatellite().getId());
		sendData.setTelemetryPlanId(currentPlan.getId());
		sendData.setSatelliteName(getSatellite().getCnName());
		sendData.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
		/* CALL 指令暂停指令发送 MQ##### */
		ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_INSTRUCTION_STATUS_MSG,
				sendData);
		log.info("卫星ID {},圈次指令Id{},已推送至MQ，等待前判",sendData.getSatelliteName(),sendData.getTelemetryPlanId());
	
	}

	public boolean sendInstructions(InstructionDataMessage data) {
		log.info("接收到需要发送指令:\r\n 卫星ID: {} 指令类型:{} 指令描述:{} 发送内容：{}", data.getSatelliteId(), data.getSendType(),
				data.getDescription(), data.getRawContent());
		boolean isSuccess = true;
		try {
			// 指令发送
			String sendData = new CRTInstructionData( data.getRawContent()).toString();
			log.info("待发送数指令内容：{}",sendData);
			this.sendData(sendData);
			data.setRawContent(sendData);
			log.info("已成功");
		} catch (Exception e) {
			isSuccess = false;
			log.error("指令发送失败！");
			log.error(e.getMessage(), e);
		}
		//生成推送内容
		data.setSatelliteName(this.getSatellite().getCnName());
		data.setSendStatus(isSuccess ? InstructionStatusEnum.SEND_SUCCESS.getStatus()
				: InstructionStatusEnum.SEND_ERROR.getStatus());
		// 推送至日志MQ
		SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.INFORMATION_TCP_INSTRUCTION_SEND, data,
				data.getTelemetryPlanInstructionId(),getSatellite().getId());
		ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
		return isSuccess;
	}

}
