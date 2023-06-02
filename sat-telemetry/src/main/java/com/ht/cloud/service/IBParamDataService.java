package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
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
 * @since 2021-04-28
 */
public interface IBParamDataService extends IService<BParamData> {
    /**
     * PG、TD联合查询（从td和pg中分别查询）
     *
     * @param satelliteId 星上id
     * @param paramIds    查询参数
     * @param timeType    时间类型，1-星上时间 2-插入时间
     * @param delayFlag   延时标志，1-全部类型 2-实时遥测参数 3-延时遥测参数
     * @param startTime   数据开始时间
     * @param endTime     数据结束时间
     */
    List<BParamData> combineQuery(Long satelliteId, Long[] paramIds,
                                  TimeTypeEnum timeType, DelayFlagEnum delayFlag,
                                  LocalDateTime startTime, LocalDateTime endTime);

    /**
     * PG中查询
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
     * PG根据星上时间查询
     *
     * @param satelliteId 星上id
     * @param paramIds    查询参数
     * @param delayFlag   延时标志
     * @param startTime   数据开始时间
     * @param endTime     数据结束时间
     */
    List<BParamData> queryBySatelliteTime(Long satelliteId, Long[] paramIds,
                                          DelayFlagEnum delayFlag,
                                          LocalDateTime startTime, LocalDateTime endTime);


    /**
     * PG根据插入时间查询
     *
     * @param satelliteId 星上id
     * @param paramIds    查询参数
     * @param delayFlag   延时标志，1-全部类型 2-实时遥测参数 3-延时遥测参数
     * @param startTime   数据开始时间
     * @param endTime     数据结束时间
     */
    List<BParamData> queryByInsertTime(Long satelliteId, Long[] paramIds,
                                       DelayFlagEnum delayFlag,
                                       LocalDateTime startTime, LocalDateTime endTime);

    /**
     * PG判断是否存在指定条件的数据
     *
     * @param satelliteId 星上id
     * @param paramIds    查询参数
     * @param timeType    时间类型，1-星上时间 2-插入时间
     * @param delayFlag   延时标志，1-全部类型 2-实时遥测参数 3-延时遥测参数
     * @param startTime   数据开始时间
     * @param endTime     数据结束时间
     */
    Boolean exist(Long satelliteId, Long[] paramIds,
                  TimeTypeEnum timeType, DelayFlagEnum delayFlag,
                  LocalDateTime startTime, LocalDateTime endTime);

    /**
     *
     */
    List<BParamData> getParamDataFromPackage(List<BParamData> paramDataList, Long satelliteId, Long[] paramIds,
                                             TimeTypeEnum timeType, DelayFlagEnum delayFlag,
                                             LocalDateTime startTime, LocalDateTime endTime);
}
