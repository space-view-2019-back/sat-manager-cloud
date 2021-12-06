package com.ht.cloud.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.dao.mapper.BTelemetryPlanMapper;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.utils.ServiceUtil;

import lombok.extern.slf4j.Slf4j;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-09-28
 */
@Slf4j
@Service
public class BTelemetryPlanServiceImpl extends ServiceImpl<BTelemetryPlanMapper, BTelemetryPlan>
    implements IBTelemetryPlanService {

    @Autowired
    private BTelemetryPlanMapper telemetryPlanMapper;

    @Override
    public void receiveFinish(BTelemetryPlan plan) {
        telemetryPlanMapper.receiveFinish(plan);
    }

	@Override
	public List<BTelemetryPlan> queryStartTimeIsNullTelemetryPlan(Integer beforMinutes,Integer afterMinutes) {
		LocalDateTime endTime = LocalDateTime.now().plusMinutes(afterMinutes);
		LocalDateTime startTime = LocalDateTime.now().minusMinutes(beforMinutes);
		return	telemetryPlanMapper.queryStartTimeIsNullTelemetryPlan(startTime,endTime);
	}
	
	/**
     * 卫星假出境，暂停指令发送
     * 
     * @param planId
     *            当前圈次ID
     */
	@Override
    public void suspendSendInstructions(Long planId,Long providerId, BSatellite satellite) {
        // 获取当前圈次
        InstructionDataMessage sendData = new InstructionDataMessage();
        sendData.setSatelliteId(satellite.getId());
        sendData.setTelemetryPlanId(planId);
        sendData.setProviderId(providerId);
        sendData.setQueueDesc("卫星未接收到测控中心的数据，指令队列暂停..");
        sendData.setSatelliteName(satellite.getCnName());
        sendData.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
        /* 通知指令微服务，暂停执行指令队列*/
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_INSTRUCTION_STATUS_MSG, sendData);
        log.info("卫星ID {},圈次指令Id  {},已推送至MQ，等待暂停", sendData.getSatelliteName(), sendData.getTelemetryPlanId());
    }
	

}
