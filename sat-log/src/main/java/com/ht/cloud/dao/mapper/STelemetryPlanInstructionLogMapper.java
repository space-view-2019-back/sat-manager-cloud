package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.bo.TelemetryInstructionBO;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author lijinghua
 * @since 2021-05-25
 */
public interface STelemetryPlanInstructionLogMapper extends BaseMapper<STelemetryPlanInstructionLog> {

    List<TelemetryInstructionBO> queryTelInsLog(Number type, LocalDateTime startTime, LocalDateTime endTime, Long instructionId,Long satelliteId);
}
