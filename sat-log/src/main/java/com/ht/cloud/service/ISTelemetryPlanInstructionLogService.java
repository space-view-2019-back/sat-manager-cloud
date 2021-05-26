package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.bo.TelemetryInstructionBO;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author lijinghua
 * @since 2021-05-25
 */
public interface ISTelemetryPlanInstructionLogService extends IService<STelemetryPlanInstructionLog> {

    List<TelemetryInstructionBO> queryTelInsLog(Number type, LocalDateTime startTime, LocalDateTime endTime, Long instructionId,Long satelliteId);
}
