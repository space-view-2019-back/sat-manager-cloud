package com.ht.info.netty.handler.receive;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.SendStatus;

import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.bo.WarningInfo;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.info.constant.SatInfoGlobalConstant;
import com.ht.info.netty.client.BaseClient;
import com.ht.info.netty.client.instruction.BaseInstructionClient;
import com.ht.info.netty.handler.BaseClientHandler;
import com.ht.info.utils.MarkdownUtil;
import com.ht.info.utils.ReceiveMessageUtil;
import com.ht.info.utils.ServiceUtil;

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

    public BaseReceiveClientHandler(BaseClient client,BaseInstructionClient instructionClient) {
        super(client, instructionClient);
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, String msg) {
        log.info(this.handlerDesc + "===>>>  开始解析  ");
        log.info(msg);
        /* 钉钉提示遥测参数接收开始 */
        if (!this.isReceiving) {
            this.onReceiveBegin();
        }
        
        //鸿雁卫星需要标记
        if(needSendReceiveMsg()) {
        	String redKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_TIME, client.getSatellite().getEnName());
        	String redVal = DateUtil.formatByDefault(LocalDateTime.now());
        	ServiceUtil.util.redisService.set(redKey, redVal);
        	//防止重复统计
        	String redCountKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_COUNT, client.getSatellite().getEnName());
        	ServiceUtil.util.redisService.del(redCountKey);
        }
        //####异步推送至MQ进行遥测数据解析,默认三秒超时
        TcpDataMessage tcpData = new TcpDataMessage(client.getSatellite().getId(), SatInfoGlobalConstant.SPLIT_1ACFFC1D.concat(msg));
        ServiceUtil.util.rocketMQTemplate.asyncSend(RocketMQGlobalConstant.TOPIC_TCP_DATA_MSG, tcpData,new SendCallback() {
			@Override
			public void onSuccess(SendResult sendResult) {
				//发送失败
				if(!SendStatus.SEND_OK.equals(sendResult.getSendStatus())) {
					log.error(RocketMQGlobalConstant.TOPIC_TCP_DATA_MSG+"发送失败..."+sendResult.getMsgId());
				}
			}
			@Override
			public void onException(Throwable e) {
				log.error(e.getMessage(),e);
			}
		} );
        
        ReferenceCountUtil.release(msg);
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
            //从redis 里获取对于的值
        	String checkKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_LOG, this.handlerDesc);
        	ServiceUtil.util.redisService.set(checkKey,true);
            this.client.reconnect();
            this.timeCount = 0;
        }
        
        String redDateKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_TIME, client.getSatellite().getEnName());
        Object dataInfo = ServiceUtil.util.redisService.get(redDateKey);
        //可能鸿雁卫星遥测结束,需要发送钉钉群消息
        if(null != dataInfo && needSendReceiveMsg()) {
        	String redKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_COUNT, client.getSatellite().getEnName());
        	Long checkCount = ServiceUtil.util.redisService.incr(redKey, 1);
        	log.info("鸿雁一号日志计时" + checkCount + "/30,开始时间为" + dataInfo);
        	if(checkCount >= 30) {
        		LocalDateTime startTime = DateUtil.parseLocalDateTime(dataInfo.toString());
        		/* 减去十分钟才是真正的 */
        		LocalDateTime endTime = DateUtil.nowWithoutMillisecond().minusMinutes(10);
                log.info("鸿雁一号已发送日志！开始时间：" + dataInfo + ",结束时间:" + DateUtil.formatByDefault(endTime));
                DingTalkMessage msg = ReceiveMessageUtil.sendDes1Record(client.getSatellite(), startTime, endTime);
                ServiceUtil.util.rocketMQTemplate.sendOneWay(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG, msg);
                ServiceUtil.util.redisService.del(String.format(redKey));
        		ServiceUtil.util.redisService.del(redDateKey);
        	}
        }
    }


    @Override
    protected void onAllIdle(ChannelHandlerContext ctx) {
    }

    private void onReceiveBegin() {
        this.isReceiving = true;
        LocalDateTime now = DateUtil.nowWithoutMillisecond();
        /* 发送遥测参数接收开始消息到钉钉 */
        String warningMsg = MarkdownUtil.generateBoldContent("遥测参数接收开始");
        BSatellite satelliteInfo = ServiceUtil.util.satelliteService.getEntityByCache(client.getSatellite().getId());
        DingTalkMessage msg = new DingTalkMessage(client.getSatellite().getId(), satelliteInfo.getCnName(), warningMsg, DingTalkLogEnum.EXIT_ENTRY.getValue());
        ServiceUtil.util.rocketMQTemplate.sendOneWay(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG, msg);
        
        
        /* 发送遥测参数接受开始消息到卫星轨道展示页面 */
        WarningInfo warningInfo = new WarningInfo(this.handlerDesc, warningMsg, new Date());
        WebSocketMessage msgInfo = new WebSocketMessage("trackDisplayPage", JacksonUtil.toJsonString(warningInfo));
        try {
        	 ServiceUtil.util.rocketMQTemplate.sendOneWay(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG,msgInfo);
		} catch (Exception e) {
			log.error(e.getMessage());
			log.info("发送遥测参数接受开始消息到卫星轨道展示页面 推送失败");
		}
        
        /* 清空历史错误记录数据 */
        // DataCacheUtil.satelliteIdBParamValueErrorMap.put(satelliteId, new HashMap<>());
       
        /* 唤醒指令发送程序 */
        if(null != instructionClient) {
        	instructionClient.getInstructions();
        }
        
        /* 找到本圈次 */
        if (this.currentPlan == null) {
            List<BTelemetryPlan> plans = ServiceUtil.util.telemetryPlanService.lambdaQuery()
                    .eq(BTelemetryPlan::getSatelliteId,client.getSatellite().getId())
                    .between(BTelemetryPlan::getScheduledStartTime, now.minusMinutes(15), now.plusMinutes(15))
                    .orderByAsc(BTelemetryPlan::getScheduledStartTime)
                    .list();
            if (plans.size() == 0) {
                // 该圈次不是计划中圈次
                BTelemetryPlan plan = new BTelemetryPlan();
                plan.setScheduledStartTime(now);
                plan.setScheduledEndTime(now.plusMinutes(30));
                plan.setActualStartTime(now);
                plan.setIsAutoAdd(true);
                plan.setSatelliteId(client.getSatellite().getId());
                plan.setStation("未知");
                
                //从Redis 里面获取
                BSatellite satellite = ServiceUtil.util.satelliteService.getEntityByCache(client.getSatellite().getId());
                
                String enName = satellite.getEnName().toUpperCase();
                plan.setCode(enName + "_" + DateUtil.format(now, "yyMMddHHmm"));
                plan.setUpdateTime(now);
                plan.setIsAutoAdd(true);
                ServiceUtil.util.telemetryPlanService.save(plan);
                this.currentPlan = plan;
            } else {
                // 该圈次是计划中圈次，记录遥测开始时间
                this.currentPlan = plans.get(0);
                ServiceUtil.util.telemetryPlanService.lambdaUpdate()
                        .eq(BTelemetryPlan::getId, this.currentPlan.getId())
                        .set(currentPlan.getActualStartTime() == null, BTelemetryPlan::getActualStartTime, now)
                        .set(BTelemetryPlan::getActualEndTime, null)
                        .set(BTelemetryPlan::getUpdateTime, now)
                        .update();
            }
        }
    }

    private void onReceiveFinish() {
        this.isReceiving = false;
        /* 发送遥测参数接收结束消息到钉钉 */
        String warningMsg = MarkdownUtil.generateBoldContent("遥测参数接收结束");
        BSatellite satelliteInfo = ServiceUtil.util.satelliteService.getEntityByCache(client.getSatellite().getId());
        DingTalkMessage msg = new DingTalkMessage(client.getSatellite().getId(), satelliteInfo.getCnName(), warningMsg, DingTalkLogEnum.EXIT_ENTRY.getValue());
        ServiceUtil.util.rocketMQTemplate.sendOneWay(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG, msg);
       
        /* 发送遥测参数接受开始消息到卫星轨道展示页面 */
        WarningInfo warningInfo = new WarningInfo(this.handlerDesc, warningMsg, new Date());
        WebSocketMessage msgInfo = new WebSocketMessage("trackDisplayPage", JacksonUtil.toJsonString(warningInfo));
        try {
        	 ServiceUtil.util.rocketMQTemplate.sendOneWay(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG,msgInfo);
		} catch (Exception e) {
			log.error(e.getMessage());
			log.info("发送遥测参数接受开始消息到卫星轨道展示页面 推送失败");
		}
        
        /* 停止指令发送程序 */
        if(null != instructionClient) {
        	instructionClient.interruptSendError("遥测接收结束,指令上注程序停止");
        }
        /* 记录遥测结束时间 */
        LocalDateTime now = DateUtil.nowWithoutMillisecond();
        LocalDateTime actualEndTime = now.minusSeconds(SatInfoGlobalConstant.PLAN_END_JUDGEMENT_TIME);
        Boolean isAutoAdd = this.currentPlan.getIsAutoAdd();
        ServiceUtil.util.telemetryPlanService.lambdaUpdate()
                .eq(BTelemetryPlan::getId, this.currentPlan.getId())
                .set(isAutoAdd, BTelemetryPlan::getScheduledEndTime, actualEndTime)
                .set(BTelemetryPlan::getActualEndTime, actualEndTime)
                .set(BTelemetryPlan::getUpdateTime, now)
                .update();
        this.currentPlan = null;
    }
    
    private boolean needSendReceiveMsg() {
    	return "DES1".equals(client.getSatellite().getEnName());
    }
}