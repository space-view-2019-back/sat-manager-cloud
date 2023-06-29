package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BParamDataMapper;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.enums.TimeTypeEnum;
import com.ht.cloud.service.IBParamDataService;
import lombok.extern.slf4j.Slf4j;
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
@Slf4j
@Service
public class BParamDataServiceImpl extends ServiceImpl<BParamDataMapper, BParamData> implements IBParamDataService {
    @Override
    public List<BParamData> query(Long satelliteId, Long[] paramIds,
                                  TimeTypeEnum timeType, DelayFlagEnum delayFlag,
                                  LocalDateTime startTime, LocalDateTime endTime) {
        if (timeType == TimeTypeEnum.SATELLITE_TIME) {
            return this.queryBySatelliteTime(satelliteId, paramIds, delayFlag, startTime, endTime);
        } else if (timeType == TimeTypeEnum.INSERT_TIME) {
            return this.queryByInsertTime(satelliteId, paramIds, delayFlag, startTime, endTime);
        }
        throw new RuntimeException("timeType只能为1（星上时间）或2（插入时间）!");
    }

    @Override
    public List<BParamData> queryBySatelliteTime(Long satelliteId, Long[] paramIds,
                                                 DelayFlagEnum delayFlag,
                                                 LocalDateTime startTime, LocalDateTime endTime) {
        return this.lambdaQuery().eq(BParamData::getSatelliteId, satelliteId)
                .in(BParamData::getParamId, paramIds)
                .eq(delayFlag != DelayFlagEnum.NORMAL, BParamData::getDelayFlag, delayFlag.isDelayed())
                .between(BParamData::getSatelliteTime, startTime, endTime)
                .orderByAsc(BParamData::getSatelliteTime)
                .list();
    }

    @Override
    public List<BParamData> queryByInsertTime(Long satelliteId, Long[] paramIds,
                                              DelayFlagEnum delayFlag,
                                              LocalDateTime startTime, LocalDateTime endTime) {
        return this.lambdaQuery().eq(BParamData::getSatelliteId, satelliteId)
                .in(BParamData::getParamId, paramIds)
                .eq(delayFlag != DelayFlagEnum.NORMAL, BParamData::getDelayFlag, delayFlag.isDelayed())
                .between(BParamData::getInsertTime, startTime, endTime)
                .orderByAsc(BParamData::getSatelliteTime)
                .list();
    }

    @Override
    public Boolean exist(Long satelliteId, Long[] paramIds,
                         TimeTypeEnum timeType, DelayFlagEnum delayFlag,
                         LocalDateTime startTime, LocalDateTime endTime) {
        if (timeType != TimeTypeEnum.SATELLITE_TIME && timeType != TimeTypeEnum.INSERT_TIME) {
            throw new RuntimeException("timeType只能为1（星上时间）或2（插入时间）!");
        }
        List<BParamData> dataList;
        LambdaQueryChainWrapper<BParamData> chainWrapper = this.lambdaQuery()
                .select(BParamData::getId)
                .eq(BParamData::getSatelliteId, satelliteId)
                .in(BParamData::getParamId, paramIds)
                .eq(delayFlag != DelayFlagEnum.NORMAL, BParamData::getDelayFlag, delayFlag.isDelayed())
                .last("limit 1");
        if (timeType == TimeTypeEnum.SATELLITE_TIME) {
            dataList = chainWrapper
                    .between(BParamData::getSatelliteTime, startTime, endTime)
                    .list();
        } else {
            dataList = chainWrapper
                    .between(BParamData::getInsertTime, startTime, endTime)
                    .list();
        }
        return dataList.size() > 0;
    }
}
