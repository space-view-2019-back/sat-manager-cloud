package com.ht.cloud.service;

import com.ht.cloud.model.entity.BFrameData;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import com.ht.cloud.model.enums.TimeTypeEnum;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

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
                           TimeTypeEnum timeType, Boolean includeCanData,
                           LocalDateTime startTime, LocalDateTime endTime);

    List<BFrameData> queryByCost(Long satelliteId, Set<Long> taskIds, LocalDateTime startTime, LocalDateTime endTime);

    BFrameData queryLatestSatelliteTime(Long satelliteId, TelemetryTypeEnum[] typeEnums, LocalDateTime t0);
}
