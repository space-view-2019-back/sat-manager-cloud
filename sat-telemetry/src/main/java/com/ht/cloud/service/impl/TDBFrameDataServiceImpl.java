package com.ht.cloud.service.impl;

import com.ht.cloud.dao.mapper.TDBFrameDataMapper;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.enums.TimeTypeEnum;
import com.ht.cloud.service.ITDBFrameDataService;
import com.ht.cloud.utils.DateUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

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
                                  TimeTypeEnum timeType,
                                  LocalDateTime startTime, LocalDateTime endTime) {
        if (timeType == TimeTypeEnum.SATELLITE_TIME) {
            return frameDataMapper.queryBySatelliteTime(satelliteId,
                    DateUtil.getUnixTime(startTime), DateUtil.getUnixTime(endTime));
        } else if (timeType == TimeTypeEnum.INSERT_TIME) {
            LocalDateTime insertStartTime = startTime;
            LocalDateTime insertEndTime = endTime;
            /* 先根据星时查询（插入时间外扩3天），再根据插入时间查 */
            startTime = insertStartTime.minusDays(3);
            endTime = insertEndTime.plusDays(3);
            return frameDataMapper.queryByInsertTime(satelliteId, taskId
                    , DateUtil.getUnixTime(startTime), DateUtil.getUnixTime(endTime)
                    , DateUtil.getUnixTime(insertStartTime), DateUtil.getUnixTime(insertEndTime));
        }
        return null;
    }

    @Override
    public BFrameData queryLast(Long satelliteId) {
        return frameDataMapper.queryLast(satelliteId);
    }
}
