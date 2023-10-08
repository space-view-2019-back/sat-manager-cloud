package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BDataTransmissionTaskMapper;
import com.ht.cloud.model.entity.BDataTransmissionTask;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-20
 */
@Service
public class BDataTransmissionTaskServiceImpl extends ServiceImpl<BDataTransmissionTaskMapper, BDataTransmissionTask> implements IBDataTransmissionTaskService {
    @Autowired
    private BDataTransmissionTaskMapper taskMapper;

    @Override
    public List<BDataTransmissionTask> queryPassedTask(long satelliteId, Long stationId, LocalDateTime scheduledStartTime, LocalDateTime scheduledEndTime) {
        return taskMapper.queryPassedTask(satelliteId, stationId, scheduledStartTime, scheduledEndTime);
    }

    @Override
    public List<BDataTransmissionTask> queryRemainedTask(long satelliteId, Long stationId, LocalDateTime scheduledStartTime, LocalDateTime scheduledEndTime) {
        return taskMapper.queryRemainedTask(satelliteId, stationId, scheduledStartTime, scheduledEndTime);
    }
}
