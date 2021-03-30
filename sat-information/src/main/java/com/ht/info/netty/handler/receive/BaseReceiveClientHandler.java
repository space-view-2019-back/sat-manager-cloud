package com.ht.info.netty.handler.receive;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

import org.apache.rocketmq.common.message.Message;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketmqGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.DingTalkMessage;
import com.ht.cloud.vo.WarningInfo;
import com.ht.cloud.vo.WebSocketMessage;
import com.ht.info.constant.SatInfoGlobalConstant;
import com.ht.info.netty.client.BaseClient;
import com.ht.info.netty.client.instruction.BaseInstructionClient;
import com.ht.info.netty.handler.BaseClientHandler;
import com.ht.info.utils.MarkdownUtil;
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
        client.sendData("0x00050101");
        //#### call 微服务 进行遥测数据解析
        //service.call(msg);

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
    }


    @Override
    protected void onAllIdle(ChannelHandlerContext ctx) {
    }

    private void onReceiveBegin() {
        this.isReceiving = true;
        LocalDateTime now = DateUtil.nowWithoutMillisecond();
        /* 发送遥测参数接收开始消息到钉钉 */
        String warningMsg = MarkdownUtil.generateBoldContent("遥测参数接收开始");
        BSatellite satelliteInfo = ServiceUtil.util.satelliteService.getEntityByCache(client.getSatelliteId());
        DingTalkMessage msg = new DingTalkMessage(client.getSatelliteId(), satelliteInfo.getCnName(), warningMsg, DingTalkLogEnum.EXIT_ENTRY.getValue());
        ServiceUtil.util.dingTalkRobotService.sendDingTalkMessage(msg);
        
        /* 发送遥测参数接受开始消息到卫星轨道展示页面 */
        WarningInfo warningInfo = new WarningInfo(this.handlerDesc, warningMsg, new Date());
        WebSocketMessage msgInfo = new WebSocketMessage("trackDisplayPage", JacksonUtil.toJsonString(warningInfo));
        Message sendMsg = new Message(RocketmqGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG,JacksonUtil.toJsonString(msgInfo).getBytes());
        try {
        	 ServiceUtil.util.defaultMQProducer.send(sendMsg);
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
                    .eq(BTelemetryPlan::getSatelliteId,client.getSatelliteId())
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
                plan.setSatelliteId(client.getSatelliteId());
                plan.setStation("未知");
                
                //从Redis 里面获取
                BSatellite satellite = ServiceUtil.util.satelliteService.getEntityByCache(client.getSatelliteId());
                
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
        BSatellite satelliteInfo = ServiceUtil.util.satelliteService.getEntityByCache(client.getSatelliteId());
        DingTalkMessage msg = new DingTalkMessage(client.getSatelliteId(), satelliteInfo.getCnName(), warningMsg, DingTalkLogEnum.EXIT_ENTRY.getValue());
        ServiceUtil.util.dingTalkRobotService.sendDingTalkMessage(msg);
       
        /* 发送遥测参数接受开始消息到卫星轨道展示页面 */
        WarningInfo warningInfo = new WarningInfo(this.handlerDesc, warningMsg, new Date());
        WebSocketMessage msgInfo = new WebSocketMessage("trackDisplayPage", JacksonUtil.toJsonString(warningInfo));
        Message sendMsg = new Message(RocketmqGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG,JacksonUtil.toJsonString(msgInfo).getBytes());
        try {
        	 ServiceUtil.util.defaultMQProducer.send(sendMsg);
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
}