package com.ht.cloud.service.impl;

import cn.hutool.core.date.TimeInterval;
import com.ht.cloud.dao.mapper.TDBPackageDataMapper;
import com.ht.cloud.factory.VirtualThreadExecutorSingleton;
import com.ht.cloud.model.entity.BPackageData;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import com.ht.cloud.model.enums.TimeTypeEnum;
import com.ht.cloud.service.IBPackageDataService;
import com.ht.cloud.service.ITDBPackageDataService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.concurrent.CountDownLatch;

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
public class TDPackageDataServiceImpl implements ITDBPackageDataService {
    @Autowired
    private TDBPackageDataMapper tdPackageDataMapper;

    @Autowired
    private IBPackageDataService pgPackageDataService;

    /**
     * 查询遥测包数据
     *
     * @param packageIds                 查询的遥测包id
     * @param timeType                   查询时间类型
     * @param dataTypes                  查询数据类型
     * @param showErrorSatelliteTimeData 是否显示星时错误数据
     * @param startTime                  查询开始时间
     * @param endTime                    查询结束时间
     */
    @Override
    public Set<BPackageData> query(Long[] packageIds,
                                   TimeTypeEnum timeType, TelemetryTypeEnum[] dataTypes, Boolean showErrorSatelliteTimeData,
                                   LocalDateTime startTime, LocalDateTime endTime) {
        TimeInterval timer = DateUtil.timer(true);
        timer.start("遥测包查询耗时");

        /* 查询时间按天拆分 */
        List<LocalDateTime[]> timeSplitList = DateUtil.splitByDay(startTime, endTime, 1);
        int splitSize = timeSplitList.size();

        /* 开始分页查询 */
        // 创建一个比较器，首先根据packageId排序，然后根据satelliteTime排序
        Comparator<BPackageData> comparator = Comparator
                .comparing(BPackageData::getPackageId)
                .thenComparing(BPackageData::getSatelliteTime);
        // 使用ConcurrentSkipListSet并传入比较器
        Set<BPackageData> result = new ConcurrentSkipListSet<>(comparator);
        CountDownLatch countDownLatch = new CountDownLatch(splitSize);
        for (LocalDateTime[] timeCondition : timeSplitList) {
            VirtualThreadExecutorSingleton
                    .getInstance()
                    .execute(() -> {
                        try {
                            /* 从PostgreSQL中查询星时错误数据 */
                            if (showErrorSatelliteTimeData) {
                                result.addAll(pgPackageDataService.query(packageIds, timeType, dataTypes, startTime, endTime));
                            }

                            /* 从TDengine中查询数据 */
                            LocalDateTime insertStartTime;
                            LocalDateTime insertEndTime;
                            Long insertStartUnixTime = null;
                            Long insertEndUnixTime = null;
                            if (timeType == TimeTypeEnum.INSERT_TIME) {
                                /* 根据插入时间查询 */
                                insertStartTime = timeCondition[0];
                                insertEndTime = timeCondition[1];
                                insertStartUnixTime = DateUtil.getUnixTime(insertStartTime);
                                insertEndUnixTime = DateUtil.getUnixTime(insertEndTime);
                                // 先根据星时查询（插入时间外扩1天），再根据插入时间查
                                timeCondition[0] = insertStartTime.minusDays(1);
                                timeCondition[1] = insertEndTime.plusDays(1);
                            }
                            result.addAll(tdPackageDataMapper.query(packageIds, dataTypes,
                                    DateUtil.getUnixTime(timeCondition[0]), DateUtil.getUnixTime(timeCondition[1]),
                                    insertStartUnixTime, insertEndUnixTime));
                        } catch (Exception e) {
                            e.printStackTrace();
                        } finally {
                            countDownLatch.countDown();
                        }
                    });
        }

        ThreadUtil.safeAwait(countDownLatch);
        log.info("遥测包查询耗时{}ms，查询数量{}条", DateUtil.nano2ms(timer.interval("遥测包查询耗时")), result.size());
        return result;
    }
}
