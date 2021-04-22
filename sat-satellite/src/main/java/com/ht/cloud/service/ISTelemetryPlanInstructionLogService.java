package com.ht.cloud.service;

import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author LJH
 * @since 2021-04-19
 */
public interface ISTelemetryPlanInstructionLogService extends IService<STelemetryPlanInstructionLog> {

    void saveIntoPartition(STelemetryPlanInstructionLog instructionLog);

    void createSatelliteIdListPartitionTable(Integer satelliteId);

}
