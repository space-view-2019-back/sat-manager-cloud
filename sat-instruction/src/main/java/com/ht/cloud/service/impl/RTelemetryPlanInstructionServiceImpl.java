package com.ht.cloud.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.RTelemetryPlanInstructionMapper;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-26
 */
@Service
public class RTelemetryPlanInstructionServiceImpl extends ServiceImpl<RTelemetryPlanInstructionMapper, RTelemetryPlanInstruction> implements IRTelemetryPlanInstructionService {
    
    @Autowired
    private RTelemetryPlanInstructionMapper telemetryPlanInstructionMapper;

    @Override
    public void updateTelemetryPlanInstruction(Integer sort, Integer size, Long telemetryPlanId) {
        telemetryPlanInstructionMapper.updateTelemetryPlanInstruction(sort, size, telemetryPlanId);
    }

}
