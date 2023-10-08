package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.entity.BDataTransmissionTask;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-20
 */
public interface IBDataTransmissionTaskService extends IService<BDataTransmissionTask> {

    List<BDataTransmissionTask> queryPassedTask(long satelliteId, Long stationId, LocalDateTime scheduledStartTime, LocalDateTime scheduledEndTime);

    List<BDataTransmissionTask> queryRemainedTask(long satelliteId, Long stationId, LocalDateTime scheduledStartTime, LocalDateTime scheduledEndTime);
}
