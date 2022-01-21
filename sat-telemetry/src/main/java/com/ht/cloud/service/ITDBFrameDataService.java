package com.ht.cloud.service;

import com.ht.cloud.entity.BFrameData;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-01-13
 */
public interface ITDBFrameDataService {

    void save(BFrameData frameData);

    List<BFrameData> query(Long satelliteId, Integer timeType, LocalDateTime startTime, LocalDateTime endTime);
}
