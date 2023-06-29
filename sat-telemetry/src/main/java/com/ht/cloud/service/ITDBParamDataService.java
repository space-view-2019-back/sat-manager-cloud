package com.ht.cloud.service;

import com.ht.cloud.entity.BParamData;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.enums.TimeTypeEnum;
import com.ht.cloud.vo.ParamReportVO;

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
public interface ITDBParamDataService {

    /**
     * 执行SQL
     */
    List<ParamReportVO> runSql(String sql);

    /**
     * 将最新遥测包解析为遥测参数
     */
    List<BParamData> queryLatestFromPackage(Long satelliteId, Long[] paramIds);

    /**
     * 将遥测包解析成为遥测参数
     */
    List<BParamData> queryFromPackage(Long satelliteId, Long[] paramIds,
                                      TimeTypeEnum timeType, DelayFlagEnum delayFlag,
                                      LocalDateTime startTime, LocalDateTime endTime, Integer hourInterval);
}
