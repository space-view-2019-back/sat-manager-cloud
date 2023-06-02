package com.ht.cloud.service;

import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.enums.TimeTypeEnum;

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

    /**
     * 查询遥测帧数据
     */
    List<BFrameData> query(Long satelliteId, Long taskId,
                           TimeTypeEnum timeType,
                           LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 查询最新的遥测帧数据
     */
    BFrameData queryLast(Long satelliteId);

}
