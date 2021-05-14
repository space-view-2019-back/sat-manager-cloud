package com.ht.cloud.netty.handler.receive;

import java.time.LocalDateTime;
import java.util.List;

import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.bo.TelemetryInfo;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SatInfoGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.netty.handler.BaseClientHandler;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.MarkdownUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ServiceUtil;

import io.netty.channel.ChannelHandlerContext;
import io.netty.util.ReferenceCountUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: SatManager
 * @description: 京师一号遥测接收解析客户端
 * @author: JiachengLai
 * @create: 2020-01-14
 **/
@Slf4j
public class BaseReceiveClientHandler extends BaseClientHandler {

	private boolean isReceiving = false;// 遥测参数接收是否开始
	private BTelemetryPlan currentPlan;
	// 遥测接收日志
	private TelemetryInfo tcpTelemetryReceive;

	public BaseReceiveClientHandler(BaseClient client, BaseInstructionClient instructionClient) {
		super(client, instructionClient);
		tcpTelemetryReceive = new TelemetryInfo(client.getSatellite().getCnName());
	}

	@Override
	protected void channelRead0(ChannelHandlerContext ctx, String msg) {
		log.info("===>>>  开始解析  {}",client.getSatellite().getCnName());
		log.info(msg);
		/* 钉钉提示遥测参数接收开始 */
		if (!this.isReceiving) {
			this.onReceiveBegin();
		}
		//重置计数
		String redCountKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_COUNT,
				client.getSatellite().getEnName());
		ServiceUtil.util.redisService.del(redCountKey);
		
		// 异步推送至MQ进行遥测数据解析,默认三秒超时
		TcpDataMessage tcpData = new TcpDataMessage(client.getSatellite().getId(),
				SatInfoGlobalConstant.SPLIT_1ACFFC1D.concat(msg));
		ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_TCP_DATA_MSG, tcpData);
		ReferenceCountUtil.release(msg);
		
		log.info("<<===>>>  解析结束  {}",client.getSatellite().getCnName());
	}

	@Override
	protected void onReaderIdle(ChannelHandlerContext ctx) {
		++this.timeCount;
		/* 若一定时间未收到消息，发送遥测参数接收结束 */
		if (this.isReceiving) {
			this.onReceiveFinish();
		}
		/* 一定时间内没收到消息 直接断线重连 */
		if (this.timeCount == 3) {
			// 从redis 里获取对于的值
			String checkKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_LOG, this.handlerDesc);
			ServiceUtil.util.redisService.set(checkKey, true);
			this.client.reconnect();
			this.timeCount = 0;
		}
		//查询缓存未连接时间
		String redDateKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_TIME,
				client.getSatellite().getEnName());
		Object dataInfo = ServiceUtil.util.redisService.get(redDateKey);
		if (null != dataInfo) {
			String redKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_COUNT,
					client.getSatellite().getEnName());
			Long checkCount = ServiceUtil.util.redisService.incr(redKey, 1);
			log.info("{} 日志计时 {} /60,开始时间为 {}",client.getSatellite().getCnName(),checkCount,dataInfo);
			if (checkCount >= 60) {
				LocalDateTime startTime = DateUtil.parseLocalDateTime(dataInfo.toString());
				/* 减去十分钟才是真正的卫星出境时间 */
				LocalDateTime endTime = DateUtil.nowWithoutMillisecond().minusMinutes(10);
				log.info("{} !!！开始时间：{},结束时间:{}", client.getSatellite().getCnName(),dataInfo, DateUtil.formatByDefault(endTime));
				ServiceUtil.util.redisService.del(redKey);
				ServiceUtil.util.redisService.del(redDateKey);
				
				/* 通知健康判读微服务，生成对应的观测日志 */
				if(needSendReceiveLog()) {
					ServiceUtil.util.satHealthMonitorFeignService.observeLogGenerate(client.getSatellite().getId(),client.getSatellite().getCnName(), startTime, endTime);
				}
				//超过十分钟，认为已经出境，需要中断指令发送
				InstructionDataMessage sendData = new InstructionDataMessage();
				sendData.setSatelliteId(client.getSatellite().getId());
				sendData.setTelemetryPlanId(currentPlan.getId());
				sendData.setSatelliteName(client.getSatellite().getCnName());
				sendData.setSendStatus(InstructionStatusEnum.STOP_SEND.getStatus());
				/* CALL 指令 MQ##### */
				ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_INSTRUCTION_STATUS_MSG,sendData);
				log.info("卫星ID {},圈次指令Id{},已推送至MQ，等待中止操作",sendData.getSatelliteName(),sendData.getTelemetryPlanId());
			}
		}
	}

	@Override
	protected void onAllIdle(ChannelHandlerContext ctx) {
	}

	private void onReceiveBegin() {
		this.isReceiving = true;
		LocalDateTime now = DateUtil.nowWithoutMillisecond();
		tcpTelemetryReceive.setStartTime(now);
		/* 发送遥测参数接收开始消息到钉钉 */
		String warningMsg = MarkdownUtil.generateBoldContent("遥测参数接收开始");
		BSatellite satelliteInfo = ServiceUtil.util.satelliteService.getEntityByCache(client.getSatellite().getId());
		DingTalkMessage msg = new DingTalkMessage(client.getSatellite().getId(), satelliteInfo.getCnName(), warningMsg,
				DingTalkLogEnum.EXIT_ENTRY.getValue());
		ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG, msg);
		log.info("{} 发送遥测参数接收开始消息到钉钉",client.getSatellite().getCnName());
		
		/* 唤醒指令发送程序 */
		if (null != instructionClient) {
			instructionClient.getInstructions();
		}
		/* 找到本圈次 */
		if (this.currentPlan == null) {
			List<BTelemetryPlan> plans = ServiceUtil.util.telemetryPlanService.lambdaQuery()
					.eq(BTelemetryPlan::getSatelliteId, client.getSatellite().getId())
					.between(BTelemetryPlan::getScheduledStartTime, now.minusMinutes(15), now.plusMinutes(15))
					.orderByAsc(BTelemetryPlan::getScheduledStartTime).list();
			if (plans.size() == 0) {
				// 该圈次不是计划中圈次
				BTelemetryPlan plan = new BTelemetryPlan();
				plan.setScheduledStartTime(now);
				plan.setScheduledEndTime(now.plusMinutes(30));
				plan.setActualStartTime(now);
				plan.setIsAutoAdd(true);
				plan.setSatelliteId(client.getSatellite().getId());
				plan.setStation("未知");
				// 从Redis 里面获取
				BSatellite satellite = ServiceUtil.util.satelliteService.getEntityByCache(client.getSatellite().getId());
				String enName = satellite.getEnName().toUpperCase();
				plan.setCode(enName + "_" + DateUtil.format(now, "yyMMddHHmm"));
				plan.setUpdateTime(now);
				plan.setIsAutoAdd(true);
				ServiceUtil.util.telemetryPlanService.save(plan);
				log.info("{} ,{}该圈次不是计划中圈次，已自动添加",client.getSatellite().getCnName(),plan.getId());
				this.currentPlan = plan;
			} else {
				// 该圈次是计划中圈次，记录遥测开始时间
				this.currentPlan = plans.get(0);
				ServiceUtil.util.telemetryPlanService.lambdaUpdate().eq(BTelemetryPlan::getId, this.currentPlan.getId())
						.set(currentPlan.getActualStartTime() == null, BTelemetryPlan::getActualStartTime, now)
						.set(BTelemetryPlan::getActualEndTime, null).set(BTelemetryPlan::getUpdateTime, now).update();
				log.info("{} ,{}是计划中圈次，记录遥测开始时间",client.getSatellite().getCnName(),currentPlan.getId());
			}
		}
		
		// 标记入境
		String redKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_TIME,
				client.getSatellite().getEnName());
		String redVal = DateUtil.formatByDefault(LocalDateTime.now());
		ServiceUtil.util.redisService.set(redKey, redVal);
				
		//标识当前卫星过境，保留对应的圈次信息到缓存,等待下一个圈次
		String redisKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_ID_TELEMETRY_PLAN, this.client.getSatellite().getId());
		ServiceUtil.util.redisService.set(redisKey, currentPlan.getId());
		
		/* 通知 user模块，卫星过境 */
		ServiceUtil.util.satUserFeignService.pushUserSatelliteMsg(this.client.getSatellite().getId(), 1);
	}

	private void onReceiveFinish() {
		this.isReceiving = false;
		/* 发送遥测参数接收结束消息到钉钉 */
		String warningMsg = MarkdownUtil.generateBoldContent("遥测参数接收结束");
		BSatellite satelliteInfo = ServiceUtil.util.satelliteService.getEntityByCache(client.getSatellite().getId());
		DingTalkMessage msg = new DingTalkMessage(client.getSatellite().getId(), satelliteInfo.getCnName(), warningMsg,
				DingTalkLogEnum.EXIT_ENTRY.getValue());
		ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG, msg);
		log.info("{} 发送遥测参数接收结束消息到钉钉",client.getSatellite().getCnName());
		
		/* 暂停指令发送程序 */
		if (null != instructionClient) {
			log.info("{} 遥测接收结束,CALL MQ暂停指令上注",client.getSatellite().getCnName());
			instructionClient.suspendSendInstructions(currentPlan);
		}
		/* 记录遥测结束时间 */
		LocalDateTime now = DateUtil.nowWithoutMillisecond();
		LocalDateTime actualEndTime = now.minusSeconds(SatInfoGlobalConstant.PLAN_END_JUDGEMENT_TIME);
		Boolean isAutoAdd = this.currentPlan.getIsAutoAdd();
		ServiceUtil.util.telemetryPlanService.lambdaUpdate().eq(BTelemetryPlan::getId, this.currentPlan.getId())
				.set(isAutoAdd, BTelemetryPlan::getScheduledEndTime, actualEndTime)
				.set(BTelemetryPlan::getActualEndTime, actualEndTime).set(BTelemetryPlan::getUpdateTime, now).update();
		tcpTelemetryReceive.setEndTime(now);

		// 推送至日志MQ,清除信息
		SServiceLog serviceLog = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.INFORMATION_TCP_TELEMETRY_RECEIVE,
				tcpTelemetryReceive, null,client.getSatellite().getId());
		ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, serviceLog);
		cleanTcpTelemetryReceive();
		
		this.currentPlan = null;
		/* 通知 user模块，卫星出境 */
		ServiceUtil.util.satUserFeignService.pushUserSatelliteMsg(this.client.getSatellite().getId(), 2);
	}

	private void cleanTcpTelemetryReceive() {
		this.tcpTelemetryReceive.setEndTime(null);
		this.tcpTelemetryReceive.setStartTime(null);
	}

	/**
	 * 是否需要发送观测日志
	 * @return
	 */
	private boolean needSendReceiveLog() {
		return "DES1".equals(client.getSatellite().getEnName());
	}
	
}