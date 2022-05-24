package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.RTelemetryPlanInstruction;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-26
 */
public interface IRTelemetryPlanInstructionService extends IService<RTelemetryPlanInstruction> {

    void updateTelemetryPlanInstruction(Integer sort, Integer size, Long telemetryPlanId);

    void updateSendFlag(Long telemetryPlanId);

    void updateUploadInstructionSort(Long satelliteId,int sort,int size);

}
