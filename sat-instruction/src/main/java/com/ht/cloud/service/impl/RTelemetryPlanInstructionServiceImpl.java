package com.ht.cloud.service.impl;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.RTelemetryPlanInstructionMapper;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.TaskTypeEnum;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-26
 */
@Service
@Slf4j
public class RTelemetryPlanInstructionServiceImpl extends ServiceImpl<RTelemetryPlanInstructionMapper, RTelemetryPlanInstruction> implements IRTelemetryPlanInstructionService {

    @Autowired
    private RTelemetryPlanInstructionMapper telemetryPlanInstructionMapper;

    @Override
    public void updateTelemetryPlanInstruction(Integer sort, Integer size, Long telemetryPlanId) {
        telemetryPlanInstructionMapper.updateTelemetryPlanInstruction(sort, size, telemetryPlanId);
    }

    @Override
    public void updateSendFlag(Long telemetryPlanId) {
        List<RTelemetryPlanInstruction> insList =
            lambdaQuery().eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlanId).ne(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.TELEMETRY_PLAN.getType()).list();
        if (CollectionUtil.isEmpty(insList)) {
            log.info("{} 无指令上注，无需改变任务上注状态", telemetryPlanId);
            return;
        }
        //可能存在多任务ID，多指令的情况，所以需要根据任务ID分组
        Map<Long, List<RTelemetryPlanInstruction>> insGroupMap =
            insList.stream().collect(Collectors.groupingBy(RTelemetryPlanInstruction::getTaskId));
        for (Long taskId : insGroupMap.keySet()) {
            List<RTelemetryPlanInstruction> groupInsList = insGroupMap.get(taskId);
            /*成功上注*/
            int sendFlag = 1;
            TaskTypeEnum taskEnum = TaskTypeEnum.getEnumByType(groupInsList.get(0).getTaskType());
            if(ObjectUtil.isEmpty(taskEnum)) {
                continue;
            }
            for (RTelemetryPlanInstruction rIns : groupInsList) {
                if (!InstructionStatusEnum.HANDLE_SUCCESS.getStatus().equals(rIns.getSendStatus())) {
                    /* 只要含有不成功的，都认为失败 */
                    sendFlag = 2;
                    break;
                }
            }
            switch (taskEnum) {
                case DATA_TRANSMISSION_TASK:
                    telemetryPlanInstructionMapper.updateDataSendFlag(taskId, sendFlag);
                    break;
                case IMAGING_TASK:
                    telemetryPlanInstructionMapper.updateImageSendFlag(taskId,sendFlag);
                    break;
                default:
                    log.info("{}#{} 无需改变任务上注状态。。", taskId, taskEnum.getDesc());
                    break;
            }
            
        }
    }

    @Override
    public void updateUploadInstructionSort(Long satelliteId,int sort,int size) {
        telemetryPlanInstructionMapper.updateUploadInstructionSort(satelliteId,sort,size);
    }

}
