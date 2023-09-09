package com.ht.cloud.service;

import com.ht.cloud.entity.BParamData;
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
 * @since 2022-01-13
 */
public interface IBParamDataService {
    /**
     * 将遥测包解析成为遥测参数
     */
    List<BParamData> queryFromPackage(Long[] paramIds,
                                      TimeTypeEnum timeType, DelayFlagEnum delayFlag, Boolean includeCanData,
                                      LocalDateTime startTime, LocalDateTime endTime);
}
