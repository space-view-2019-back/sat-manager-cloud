package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.dao.mapper.TDBParamDataMapper;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.service.ITDBParamDataService;
import com.ht.cloud.utils.DateUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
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
public class TDBParamDataServiceImpl implements ITDBParamDataService {
    @Autowired
    private TDBParamDataMapper paramDataMapper;

    @Override
    public List<BParamData> query(Long satelliteId, Long[] paramIds, Integer timeType, Integer delayFlag, LocalDateTime startTime, LocalDateTime endTime) {
        Boolean isDelay = null;
        if (delayFlag == 2) {
            isDelay = true;
        } else if (delayFlag == 3) {
            isDelay = false;
        }

        if (timeType == 1) {
            return paramDataMapper.queryBySatelliteTime(satelliteId, paramIds, isDelay
                    , DateUtil.formatByDefault(startTime), DateUtil.formatByDefault(endTime));
        } else if (timeType == 2) {
            LocalDateTime insertStartTime = startTime;
            LocalDateTime insertEndTime = endTime;
            /* 先根据星时查询（插入时间外扩3天），再根据插入时间查 */
            startTime = insertStartTime.minusDays(3);
            endTime = insertEndTime.plusDays(3);
            return paramDataMapper.queryByInsertTime(satelliteId, paramIds, isDelay
                    , DateUtil.formatByDefault(startTime), DateUtil.formatByDefault(endTime)
                    , DateUtil.formatByDefault(insertStartTime), DateUtil.formatByDefault(insertEndTime));
        }
        return null;
    }

    @Override
    public BParamData getLast(Long satelliteId, Long paramId) {
        Timestamp ts = paramDataMapper.getLast(satelliteId, paramId);
        if (ObjectUtil.isNull(ts)) {
            return null;
        }
        LocalDateTime time = DateUtil.toLocalDateTime(ts);
        List<BParamData> dataList = this.query(satelliteId, new Long[]{paramId}, 1, 1, time, time.plusSeconds(1));
        if (CollectionUtil.isEmpty(dataList)) {
            return null;
        }
        return dataList.get(0);
    }
}
