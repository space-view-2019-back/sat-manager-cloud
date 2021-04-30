package com.ht.cloud.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-09-16
 */
public interface ISTelemetryPlanInstructionLogService extends IService<STelemetryPlanInstructionLog> {
    List<STelemetryPlanInstructionLog> listWithInstruction(@Param(Constants.WRAPPER) Wrapper<STelemetryPlanInstructionLog> wrapper);

    boolean saveIntoPartition(STelemetryPlanInstructionLog entity);

    void createSatelliteIdListPartitionTable(Integer satelliteId);

    void createInsertTimeRangePartitionTable(Long satelliteId, LocalDateTime startTime);
}
