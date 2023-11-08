package com.ht.cloud.service;

import com.ht.cloud.model.entity.BPackageData;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import com.ht.cloud.model.enums.TimeTypeEnum;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2023-06-01
 */
public interface ITDBPackageDataService {
    /**
     * 查询遥测包数据
     *
     * @param packageIds                 查询的遥测包id
     * @param timeType                   查询时间类型
     * @param dataTypes                  数据类型
     * @param showErrorSatelliteTimeData 是否显示星时错误数据
     * @param startTime                  查询开始时间
     * @param endTime                    查询结束时间
     */
    Set<BPackageData> query(Long[] packageIds,
                            TimeTypeEnum timeType, TelemetryTypeEnum[] dataTypes, Boolean showErrorSatelliteTimeData,
                            LocalDateTime startTime, LocalDateTime endTime);
}
