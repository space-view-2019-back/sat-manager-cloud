package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.model.entity.BDataTransmissionTask;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-20
 */
public interface BDataTransmissionTaskMapper extends BaseMapper<BDataTransmissionTask> {

    List<BDataTransmissionTask> queryPassedTask(long satelliteId, Long stationId, LocalDateTime scheduledStartTime, LocalDateTime scheduledEndTime);

    List<BDataTransmissionTask> queryRemainedTask(long satelliteId, Long stationId, LocalDateTime scheduledStartTime, LocalDateTime scheduledEndTime);
}
