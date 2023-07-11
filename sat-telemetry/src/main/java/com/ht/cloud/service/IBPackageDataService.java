package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.enums.TimeTypeEnum;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author wang
 * @since 2023-03-17
 */
public interface IBPackageDataService extends IService<BPackageData> {

    List<BPackageData> getPackageList(Long satelliteId, Set<Long> packageIdSet,
                                      TimeTypeEnum timeType, DelayFlagEnum queryDelayFlag,
                                      LocalDateTime startTime, LocalDateTime endTime);

    Map<Long, Long> getPackageListLength(Long satelliteId, Set<Long> packageIdSet,
                                         TimeTypeEnum timeType, DelayFlagEnum queryDelayFlag,
                                         LocalDateTime startTime, LocalDateTime endTime);
}
