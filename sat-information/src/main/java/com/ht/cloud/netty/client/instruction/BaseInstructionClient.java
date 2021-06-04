package com.ht.cloud.netty.client.instruction;

import java.time.LocalDateTime;
import java.util.List;

import com.ht.cloud.bo.CRTInstructionData;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.factory.netty.InstructionFactory;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.netty.client.BaseClientInitialize;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.ThreadUtil;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: SatManager
 * @description:
 * @author: JiachengLai
 * @create: 2020-01-14
 **/

@Slf4j
public class BaseInstructionClient extends BaseClient {

    private String ACK_REDIS_KE;
    
    public BaseInstructionClient(BProviderTcp providerTcp) {
        super(providerTcp);
        ACK_REDIS_KE = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_PROVIDER_ACK_SATELLITE, providerTcp.getProviderId(),providerTcp.getSatelliteId());
    }

    @Override
    public void connect() {
        setHandler(new BaseClientInitialize(this));
        super.connect();
    }

    /**
     * 获取本圈次指令
     */
    public void getInstructions(BSatellite satellite) {
        log.info("{} 开始获取圈次指令", satellite.getCnName());
        /* 查看本次参数接收有无对应圈次 */
        LocalDateTime now = LocalDateTime.now();
        List<BTelemetryPlan> planList =
            ServiceUtil.util.telemetryPlanService.lambdaQuery().select(BTelemetryPlan::getId)
                .between(BTelemetryPlan::getScheduledStartTime, now.minusMinutes(15), now.plusMinutes(15))
                .eq(BTelemetryPlan::getSatelliteId, satellite.getId()).orderByAsc(BTelemetryPlan::getScheduledStartTime)
                .list();
        if (!planList.isEmpty()) {
            // 获取当前圈次
            BTelemetryPlan currentPlan = planList.get(0);
            InstructionDataMessage sendData = new InstructionDataMessage();
            sendData.setProviderId(this.getProvider().getId());
            sendData.setSatelliteId(satellite.getId());
            sendData.setTelemetryPlanId(currentPlan.getId());
            sendData.setSatelliteName(satellite.getCnName());
            sendData.setDescription(DateUtil.currentSeconds()+"  PREJUDGE_GOING");
            sendData.setSendStatus(InstructionStatusEnum.PREJUDGE_GOING.getStatus());
            /* 通知指令微服务，开始执行指令队列 */
            ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_INSTRUCTION_STATUS_MSG, sendData);
            log.info("卫星ID {},Provider ID{}圈次指令Id  {},已推送至MQ，等待前判", sendData.getSatelliteName(),getProvider().getId(), sendData.getTelemetryPlanId());
        }
    }

    /**
     * 卫星假出境，暂停指令发送
     * 
     * @param planId
     *            当前圈次ID
     */
    public void suspendSendInstructions(BSatellite satellite, Long planId) {
        // 获取当前圈次
        InstructionDataMessage sendData = new InstructionDataMessage();
        sendData.setSatelliteId(satellite.getId());
        sendData.setTelemetryPlanId(planId);
        sendData.setQueueDesc("卫星未接收到测控中心的数据，指令队列暂停..");
        sendData.setSatelliteName(satellite.getCnName());
        sendData.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
        /* 通知指令微服务，暂停执行指令队列*/
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_INSTRUCTION_STATUS_MSG, sendData);
        log.info("卫星ID {},圈次指令Id  {},已推送至MQ，等待暂停", sendData.getSatelliteName(), sendData.getTelemetryPlanId());
    }
    
    public boolean sendInstructions(InstructionDataMessage data, BSatellite satellite) {
        log.info("接收到需要发送指令:\r\n 卫星ID: {} 指令类型:{} 指令描述:{} 发送内容：{}", data.getSatelliteId(), data.getSendType(),
            data.getDescription(), data.getRawContent());
        ServiceUtil.util.redisService.del(ACK_REDIS_KE);
        Object ackObj =  null;
        try {
            // 指令发送
            String sendData = new CRTInstructionData(data.getRawContent()).toString();
//            log.info("待发送数指令内容：{}", sendData);
            /*格式包装*/
            sendData = this.getProviderFactory().generateTelemetryInstructionData(sendData);
            data.setRawContent(sendData);
            if (this.getProviderTcp().getIsServer()) {
                ByteBuf byteBuf = Unpooled.buffer();
                byteBuf.writeBytes(HexUtil.hexToBytes(sendData));
                InstructionFactory.getServer(getProvider().getId(), getProviderTcp().getSatelliteId()).writeAndFlush(byteBuf);
            } else {
                this.sendData(sendData);
            }
            /*3秒内没有拿到应答值，直接认为失败*/
            for (int index = 0; index < 60; index++) {
                ThreadUtil.safeSleep(50);
                ackObj = ServiceUtil.util.redisService.get(ACK_REDIS_KE);
                if (null != ackObj) {
                    break;
                }
            }
            log.error("指令校验失败====》》》》》！");
        } catch (Exception e) {
            log.error("指令发送失败！");
            log.error(e.getMessage(), e);
        }
        boolean isSuccess = false;
        if(null != ackObj) {
            isSuccess =   Boolean.valueOf(ackObj.toString());
        }
        data.setSendStatus(
            isSuccess ? InstructionStatusEnum.SEND_SUCCESS.getStatus() : InstructionStatusEnum.SEND_ERROR.getStatus());
        // 推送至日志MQ
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.INFORMATION_TCP_INSTRUCTION_SEND, data,
            data.getTelemetryPlanInstructionId(), data.getSatelliteId());
        log.setTelemetryPlanId(data.getTelemetryPlanId());
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        return isSuccess;
    }

    public void stationAck(Boolean success) {
        log.info("{} ==> {}", ACK_REDIS_KE, success);
        ServiceUtil.util.redisService.set(ACK_REDIS_KE,success.toString());
    }

    
}
