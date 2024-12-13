package com.ht.cloud.service;

import com.ht.cloud.model.entity.BParamData;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import com.ht.cloud.model.enums.TimeTypeEnum;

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
public interface IBParamDataService {
    /**
     * 将遥测包解析成为遥测参数
     */
    List<BParamData> queryFromPackage(Long[] paramIds,
                                      TimeTypeEnum timeType, TelemetryTypeEnum[] dataTypes, Boolean showErrorSatelliteTimeData,
                                      LocalDateTime startTime, LocalDateTime endTime);
}
