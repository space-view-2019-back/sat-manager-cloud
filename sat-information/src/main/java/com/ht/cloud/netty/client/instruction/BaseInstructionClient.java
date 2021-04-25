package com.ht.cloud.netty.client.instruction;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;

import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SatGlobalConstant;
import com.ht.cloud.entity.BInstructionFormat;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.netty.client.BaseClientInitialize;
import com.ht.cloud.utils.ClassUtils;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.vo.InstructionDataMessageVo;
import com.ht.cloud.vo.instruction.station.CRTInstructionData;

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
		log.info("{} 开始获取圈次指令"+getSatellite().getCnName());
		/* 查看本次参数接收有无对应圈次 */
		LocalDateTime now = LocalDateTime.now();
		List<BTelemetryPlan> planList = ServiceUtil.util.telemetryPlanService.lambdaQuery()
				.select(BTelemetryPlan::getSatelliteId)
				.between(BTelemetryPlan::getScheduledStartTime, now.minusMinutes(15), now.plusMinutes(15))
				.eq(BTelemetryPlan::getSatelliteId, getSatellite().getId())
				.orderByAsc(BTelemetryPlan::getScheduledStartTime).list();
		if (!planList.isEmpty()) {
			// 获取当前圈次
			BTelemetryPlan currentPlan = planList.get(0);
			/* CALL 指令前判 MQ##### */
			ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_INSTRUCTION_PREJUDGE_DATA_MSG,
					currentPlan);
			log.info("圈次指令Id{}, {},已推送至MQ，等待前判"+currentPlan.getId(),currentPlan.getDescription());
		}
	}

	public void sendInstructions(InstructionDataMessage data) {
		log.info("接收到需要发送指令:\r\n 卫星ID: {} 指令类型:{} 指令描述:{} 发送内容：{}", data.getSatelliteId(), data.getType(),
				data.getDescription(), data.getRawContent());
		// 从 redis 获取指令模板
		BInstructionFormat format = ServiceUtil.util.instructionFormatService.getEntityByCache(getSatellite().getId());
		boolean isSuccess = true;
		String sendContent = null;
		try {
			CRTInstructionData crt = new CRTInstructionData();
			Object obj = ClassUtils.newInstructionInstance(format.getFrameType(), format.getFrameConfig(),
					data.getRawContent());
			ClassUtils.invoke(crt, "instructionData", obj);
			// 指令发送
			sendContent = crt.toString();
			this.sendData(sendContent);
		} catch (Exception e) {
			isSuccess = false;
			log.error("指令发送失败！");
			log.error(e.getMessage(), e);
		}

		InstructionDataMessageVo msg = new InstructionDataMessageVo(this.getSatellite().getCnName());
		BeanUtils.copyProperties(data, msg);
		msg.setSendContent(sendContent);
		msg.setUpdateTime(LocalDateTime.now());
		msg.setStatusDesc("指令发送成功！");
		msg.setStatus(isSuccess ? InstructionStatusEnum.SEND_SUCCESS.getStatus()
				: InstructionStatusEnum.SEND_ERROR.getStatus());
		log.info("指令发送成功！发送内容{}",sendContent);

		/* 从缓存获取实遥星时 */
		Object currentSatelliteTime = ServiceUtil.util.redisService.hGet(
				String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, getSatellite().getId()),
				"satelliteTime");
		if (ObjectUtils.isNotEmpty(currentSatelliteTime)) {
			/* 获取指令原始状态 */
			RTelemetryPlanInstruction oldInstruction = ServiceUtil.util.planInstructionService.getById(msg.getId());
			Integer oldStatus = ObjectUtils.isEmpty(oldInstruction.getStatus()) ? 0 : oldInstruction.getStatus();
			String oldStatusDesc = StringUtils.isEmpty(oldInstruction.getStatusDesc()) ? StringUtils.EMPTY
					: oldInstruction.getStatusDesc();
			if (!msg.getStatus().equals(oldStatus)) {
				/* 插入指令变更日志 */
				STelemetryPlanInstructionLog instructionLog = new STelemetryPlanInstructionLog();
				instructionLog.setOldValue(oldStatus);
				instructionLog.setOldDesc(oldStatusDesc);
				instructionLog.setNewValue(msg.getStatus());
				instructionLog.setNewDesc(msg.getStatusDesc());
				instructionLog.setSatelliteTime(
						DateUtil.toLocalDateTime(currentSatelliteTime.toString(), "yyyy-MM-dd HH:mm:ss"));
				instructionLog.setInsertTime(LocalDateTime.now());
				instructionLog.setInstructionId(msg.getId());
				instructionLog.setSatelliteId(getSatellite().getId());
				ServiceUtil.util.instructionLogService.saveIntoPartition(instructionLog);
			}
		}

		ServiceUtil.util.planInstructionService.lambdaUpdate().eq(RTelemetryPlanInstruction::getId, msg.getId())
				.set(RTelemetryPlanInstruction::getContent, msg.getSendContent())
				.set(RTelemetryPlanInstruction::getStatus, (msg.getStatus()))
				.set(RTelemetryPlanInstruction::getUpdateTime, msg.getUpdateTime())
				.set(RTelemetryPlanInstruction::getStatusDesc, msg.getStatusDesc()).update();

		// 发送指令到地面站,推送至前台
		WebSocketMessage socketMsg = new WebSocketMessage(SatGlobalConstant.WEBSOCKET_INSTRUCTION_INFO_PUSH,
				JacksonUtil.toJsonString(data));
		ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, socketMsg);

		// 推送至日志MQ
		SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.INFORMATION_TCP_INSTRUCTION_SEND, msg,
				msg.getId());
		ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
		/* CALL 指令后判 MQ##### */
		InstructionDataMessage msgMq = new InstructionDataMessage();
		msgMq.setId(data.getId());
		ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_INSTRUCTION_BACKJUDGE_DATA_MSG, msgMq);
	}

}
