package com.ht.cloud.service;

import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.enums.TimeTypeEnum;

import java.time.LocalDateTime;
import java.util.List;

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
     * @param packageIds     查询的遥测包id
     * @param timeType       查询时间类型
     * @param delayFlag      查询延遥类型
     * @param includeCanData 是否查询CAN数据
     * @param startTime      查询开始时间
     * @param endTime        查询结束时间
     */
    List<BPackageData> query(Long[] packageIds,
                             TimeTypeEnum timeType, DelayFlagEnum delayFlag, Boolean includeCanData,
                             LocalDateTime startTime, LocalDateTime endTime);
}
