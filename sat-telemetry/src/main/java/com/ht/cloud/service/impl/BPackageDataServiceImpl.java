package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BPackageDataMapper;
import com.ht.cloud.dto.CountPackageData;
import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.enums.TimeTypeEnum;
import com.ht.cloud.service.IBPackageDataService;
import com.ht.cloud.utils.DateUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author wang
 * @since 2023-03-17
 */
@Service
public class BPackageDataServiceImpl extends ServiceImpl<BPackageDataMapper, BPackageData> implements IBPackageDataService {

    @Autowired
    private BPackageDataMapper packageDataMapper;

    @Override
    public List<BPackageData> getPackageList(Long satelliteId, Set<Long> packageIdSet,
                                             TimeTypeEnum timeType, DelayFlagEnum queryDelayFlag,
                                             LocalDateTime startTime, LocalDateTime endTime) {
        Long insertTimeStart = null, insertTimeEnd = null;
        if (timeType == TimeTypeEnum.INSERT_TIME) {
            insertTimeStart = DateUtil.getUnixTime(startTime.minusDays(3));
            insertTimeEnd = DateUtil.getUnixTime(endTime.minusDays(3));
        }
        return packageDataMapper.getPackageList(satelliteId, packageIdSet, queryDelayFlag.isDelayed(),
                DateUtil.getUnixTime(startTime), DateUtil.getUnixTime(endTime),
                insertTimeStart, insertTimeEnd);
    }

    @Override
    public Map<Long, Long> getPackageListLength(Long satelliteId, Set<Long> packageIdSet,
                                                TimeTypeEnum timeType, DelayFlagEnum queryDelayFlag,
                                                LocalDateTime startTime, LocalDateTime endTime) {
        Long insertTimeStart = null, insertTimeEnd = null;
        if (timeType == TimeTypeEnum.INSERT_TIME) {
            insertTimeStart = DateUtil.getUnixTime(startTime.minusDays(3));
            insertTimeEnd = DateUtil.getUnixTime(endTime.minusDays(3));
        }
        List<CountPackageData> packageData = packageDataMapper.getPackageListLength(satelliteId, packageIdSet, queryDelayFlag.isDelayed(),
                DateUtil.getUnixTime(startTime), DateUtil.getUnixTime(endTime),
                insertTimeStart, insertTimeEnd);
        return packageData.stream().collect(Collectors.toMap(CountPackageData::getPackageId, CountPackageData::getCt));
    }

}
