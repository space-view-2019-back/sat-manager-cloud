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
     * 遥测数据查询
     *
     * @param satelliteId 星上id
     * @param paramIds    查询参数
     * @param timeType    时间类型，1-星上时间 2-插入时间
     * @param delayFlag   延时标志，1-全部类型 2-实时遥测参数 3-延时遥测参数
     * @param startTime   数据开始时间
     * @param endTime     数据结束时间
     */
    List<BParamData> query(Long satelliteId, Long[] paramIds,
                           TimeTypeEnum timeType, DelayFlagEnum delayFlag,
                           LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 获取某参数的最新值
     *
     * @param satelliteId 卫星id
     * @param paramId     参数id
     */
    BParamData getLast(Long satelliteId, Long paramId);

    /**
     * 执行SQL
     */
    List<ParamReportVO> runSql(String sql);

    /**
     * 将遥测包解析成为遥测参数
     */
    List<BParamData> queryFromPackage(Long satelliteId, Long[] paramIds,
                                      TimeTypeEnum timeType, DelayFlagEnum delayFlag,
                                      LocalDateTime startTime, LocalDateTime endTime, Integer hourInterval);
}
