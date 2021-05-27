package com.ht.cloud.netty.client.instruction;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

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
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ServiceUtil;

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

    private volatile ConcurrentHashMap<Long, Boolean> validateAckMap = new ConcurrentHashMap<>();

    public BaseInstructionClient(BProviderTcp providerTcp) {
        super(providerTcp);
    }

    @Override
    public void connect() {
        setHandler(new BaseClientInitialize(this, null));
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
            sendData.setSatelliteId(satellite.getId());
            sendData.setTelemetryPlanId(currentPlan.getId());
            sendData.setSatelliteName(satellite.getCnName());
            sendData.setSendStatus(InstructionStatusEnum.PREJUDGE_GOING.getStatus());
            /* 通知指令微服务，开始执行指令队列 */
            ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_INSTRUCTION_STATUS_MSG, sendData);
            log.info("卫星ID {},圈次指令Id  {},已推送至MQ，等待前判", sendData.getSatelliteName(), sendData.getTelemetryPlanId());
            /*缓存当前指令的KEY*/
            String instructionKey =
                InstructionFactory.getKey(this.getProvider().getId(), this.getProviderTcp().getSatelliteId());
            String insRedKey =
                String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_INSTRUCTION_KEY, satellite.getId());
            ServiceUtil.util.redisService.set(insRedKey, instructionKey);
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
        sendData.setSatelliteName(satellite.getCnName());
        sendData.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
        /* 通知指令微服务，暂停执行指令队列*/
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_INSTRUCTION_STATUS_MSG, sendData);
        log.info("卫星ID {},圈次指令Id  {},已推送至MQ，等待暂停", sendData.getSatelliteName(), sendData.getTelemetryPlanId());

    }

    public boolean sendInstructions(InstructionDataMessage data, BSatellite satellite) {
        log.info("接收到需要发送指令:\r\n 卫星ID: {} 指令类型:{} 指令描述:{} 发送内容：{}", data.getSatelliteId(), data.getSendType(),
            data.getDescription(), data.getRawContent());
        validateAckMap.remove(satellite.getId());
        try {
            // 指令发送
            String sendData = new CRTInstructionData(data.getRawContent()).toString();
            log.info("待发送数指令内容：{}", sendData);
            /*格式包装*/
            sendData = this.getProviderFactory().generateTelemetryInstructionData(sendData);
            data.setRawContent(sendData);
            if (this.getProviderTcp().getIsServer()) {
                ByteBuf byteBuf = Unpooled.buffer();
                byteBuf.writeBytes(HexUtil.hexToBytes(sendData));
                String instructionKey =
                    InstructionFactory.getKey(getProvider().getId(), getProviderTcp().getSatelliteId());
                InstructionFactory.getServerInstance().get(instructionKey).writeAndFlush(byteBuf);
            } else {
                this.sendData(sendData);
            }
            /*3秒内没有拿到应答值，直接认为失败*/
            // for (int index = 0; index < 60; index++) {
            // ThreadUtil.safeSleep(50);
            // if(null != validateAckMap.get(satellite.getId())) {
            // break;
            // }
            // }
        } catch (Exception e) {
            log.error("指令发送失败！");
            log.error(e.getMessage(), e);
        }
        // boolean isSuccess = validateAckMap.get(satellite.getId());
        boolean isSuccess = true;
        // #####生成推送内容
        // data.setSatelliteName(this.getSatellite().getCnName());
        data.setSendStatus(
            isSuccess ? InstructionStatusEnum.SEND_SUCCESS.getStatus() : InstructionStatusEnum.SEND_ERROR.getStatus());
        // 推送至日志MQ
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.INFORMATION_TCP_INSTRUCTION_SEND, data,
            data.getTelemetryPlanInstructionId(), data.getSatelliteId());
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        return isSuccess;
    }

    public void stationAck(Long satelliteId, Boolean success) {
        log.info("{} ack ==> {}", satelliteId, success);
        validateAckMap.put(satelliteId, success);
    }

}
