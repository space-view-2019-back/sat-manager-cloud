package com.ht.cloud.service.impl;

import com.ht.cloud.dao.mapper.TDBFrameDataMapper;
import com.ht.cloud.model.entity.BFrameData;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import com.ht.cloud.model.enums.TimeTypeEnum;
import com.ht.cloud.service.ITDBFrameDataService;
import com.ht.cloud.utils.DateUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-28
 */
@Service
public class TDBFrameDataServiceImpl implements ITDBFrameDataService {
    @Autowired
    private TDBFrameDataMapper frameDataMapper;

    @Override
    public List<BFrameData> query(Long satelliteId, Long taskId,
                                  TimeTypeEnum timeType, Boolean includeCanData,
                                  LocalDateTime startTime, LocalDateTime endTime) {
        LocalDateTime startSatelliteTime;
        LocalDateTime endSatelliteTime;
        LocalDateTime startInsertTime;
        LocalDateTime endInsertTime;
        TelemetryTypeEnum[] typeEnums = includeCanData ? new TelemetryTypeEnum[]{TelemetryTypeEnum.CAN_MIXED, TelemetryTypeEnum.MIXED} : new TelemetryTypeEnum[]{TelemetryTypeEnum.MIXED};
        if (timeType == TimeTypeEnum.SATELLITE_TIME) {
            startSatelliteTime = startTime;
            endSatelliteTime = endTime;
            return frameDataMapper.query(
                    satelliteId, taskId, typeEnums,
                    DateUtil.getUnixTime(startSatelliteTime), DateUtil.getUnixTime(endSatelliteTime),
                    null, null);
        } else if (timeType == TimeTypeEnum.INSERT_TIME) {
            startInsertTime = startTime;
            endInsertTime = endTime;
            /* 先根据星时查询（插入时间外扩3天），再根据插入时间查 */
            startSatelliteTime = startTime.minusDays(3);
            endSatelliteTime = endTime.plusDays(3);
            return frameDataMapper.query(
                    satelliteId, taskId, typeEnums,
                    DateUtil.getUnixTime(startSatelliteTime), DateUtil.getUnixTime(endSatelliteTime),
                    DateUtil.getUnixTime(startInsertTime), DateUtil.getUnixTime(endInsertTime));
        }
        return null;
    }

    @Override
    public List<BFrameData> queryByCost(Long satelliteId, Set<Long> taskIds, LocalDateTime startTime, LocalDateTime endTime) {
        return frameDataMapper.queryByCost(satelliteId, taskIds, TelemetryTypeEnum.MIXED, DateUtil.getUnixTime(startTime), DateUtil.getUnixTime(endTime));
    }


    @Override
    public BFrameData queryLatestSatelliteTime(Long satelliteId, TelemetryTypeEnum[] typeEnums, LocalDateTime t0) {
        return frameDataMapper.queryLatest(satelliteId, typeEnums, DateUtil.getUnixTime(t0));
    }

}
