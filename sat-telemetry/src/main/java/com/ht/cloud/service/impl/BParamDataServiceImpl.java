package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BParamDataMapper;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.ITDBParamDataService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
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
public class BParamDataServiceImpl extends ServiceImpl<BParamDataMapper, BParamData> implements IBParamDataService {
    @Autowired
    private ITDBParamDataService tdParamDataService;

    @Override
    public List<BParamData> combineQuery(Long satelliteId, Long[] paramIds, Integer timeType, Integer delayFlag, LocalDateTime startTime, LocalDateTime endTime) {
        List<BParamData> paramDataList = new ArrayList<>();
        /* pg数据 */
        if (this.count(satelliteId, paramIds, timeType, delayFlag, startTime, endTime) > 0) {
            List<BParamData> pgData = this.query(satelliteId, paramIds, timeType, delayFlag, startTime, endTime);
            paramDataList.addAll(pgData);
        }
        /* td数据 */
        List<BParamData> tdData = tdParamDataService.query(satelliteId, paramIds, timeType, delayFlag, startTime, endTime);
        paramDataList.addAll(tdData);
        return paramDataList;
    }

    @Override
    public List<BParamData> query(Long satelliteId, Long[] paramIds, Integer timeType, Integer delayFlag, LocalDateTime startTime, LocalDateTime endTime) {
        if (timeType == 1) {
            return this.queryBySatelliteTime(satelliteId, paramIds, delayFlag, startTime, endTime);
        } else if (timeType == 2) {
            return this.queryByInsertTime(satelliteId, paramIds, delayFlag, startTime, endTime);
        }
        throw new RuntimeException("timeType只能为1（星上时间）或2（插入时间）!");
    }

    @Override
    public Integer count(Long satelliteId, Long[] paramIds, Integer timeType, Integer delayFlag, LocalDateTime startTime, LocalDateTime endTime) {
        if (timeType == 1) {
            return this.countBySatelliteTime(satelliteId, paramIds, delayFlag, startTime, endTime);
        } else if (timeType == 2) {
            return this.countByInsertTime(satelliteId, paramIds, delayFlag, startTime, endTime);
        }
        throw new RuntimeException("timeType只能为1（星上时间）或2（插入时间）!");
    }

    /**
     * 根据星时查询
     */
    @Override
    public List<BParamData> queryBySatelliteTime(Long satelliteId, Long[] paramIds, Integer delayFlag, LocalDateTime startTime, LocalDateTime endTime) {
        return this.lambdaQuery().eq(BParamData::getSatelliteId, satelliteId)
                .in(BParamData::getParamId, paramIds)
                .eq(delayFlag != 1, BParamData::getDelayFlag, delayFlag == 3)
                .between(BParamData::getSatelliteTime, startTime, endTime)
                .orderByAsc(BParamData::getSatelliteTime)
                .list();
    }

    /**
     * 根据插入时间查询
     */
    @Override
    public List<BParamData> queryByInsertTime(Long satelliteId, Long[] paramIds, Integer delayFlag, LocalDateTime startTime, LocalDateTime endTime) {
        return this.lambdaQuery().eq(BParamData::getSatelliteId, satelliteId)
                .in(BParamData::getParamId, paramIds)
                .eq(delayFlag != 1, BParamData::getDelayFlag, delayFlag == 3)
                .between(BParamData::getInsertTime, startTime, endTime)
                .orderByAsc(BParamData::getSatelliteTime)
                .list();
    }

    /**
     * 根据星时查询
     */
    @Override
    public Integer countBySatelliteTime(Long satelliteId, Long[] paramIds, Integer delayFlag, LocalDateTime startTime, LocalDateTime endTime) {
        return this.lambdaQuery()
                .eq(BParamData::getSatelliteId, satelliteId)
                .in(BParamData::getParamId, paramIds)
                .eq(delayFlag != 1, BParamData::getDelayFlag, delayFlag == 3)
                .between(BParamData::getSatelliteTime, startTime, endTime)
                .count();
    }

    /**
     * 根据插入时间查询
     */
    @Override
    public Integer countByInsertTime(Long satelliteId, Long[] paramIds, Integer delayFlag, LocalDateTime startTime, LocalDateTime endTime) {
        return this.lambdaQuery()
                .eq(BParamData::getSatelliteId, satelliteId)
                .in(BParamData::getParamId, paramIds)
                .eq(delayFlag != 1, BParamData::getDelayFlag, delayFlag == 3)
                .between(BParamData::getInsertTime, startTime, endTime)
                .count();
    }
}
