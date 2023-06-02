package com.ht.cloud.service.impl;

import cn.hutool.core.date.TimeInterval;
import com.ht.cloud.dao.mapper.TDBPackageDataMapper;
import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.enums.TimeTypeEnum;
import com.ht.cloud.service.ITDBPackageDataService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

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
public class TDBPackageDataServiceImpl implements ITDBPackageDataService {
    @Autowired
    private TDBPackageDataMapper packageDataMapper;

    /**
     * 查询遥测包数据
     *
     * @param satelliteId 卫星id
     * @param packageIds  查询的遥测包id
     * @param timeType    查询时间类型
     * @param delayFlag   查询延遥类型
     * @param startTime   查询开始时间
     * @param endTime     查询结束时间
     */
    @Override
    public List<BPackageData> query(Long satelliteId, Long[] packageIds,
                                    TimeTypeEnum timeType, DelayFlagEnum delayFlag,
                                    LocalDateTime startTime, LocalDateTime endTime) {
        /* 根据星时查询 */
        if (timeType == TimeTypeEnum.SATELLITE_TIME) {
            return packageDataMapper.queryBySatelliteTime(satelliteId, packageIds, delayFlag.isDelayed()
                    , DateUtil.getUnixTime(startTime), DateUtil.getUnixTime(endTime));
        }
        /* 根据插入时间查询 */
        LocalDateTime insertStartTime = startTime;
        LocalDateTime insertEndTime = endTime;
        // 先根据星时查询（插入时间外扩3天），再根据插入时间查
        startTime = insertStartTime.minusDays(3);
        endTime = insertEndTime.plusDays(3);
        return packageDataMapper.queryByInsertTime(satelliteId, packageIds, delayFlag.isDelayed()
                , DateUtil.getUnixTime(startTime), DateUtil.getUnixTime(endTime)
                , DateUtil.getUnixTime(insertStartTime), DateUtil.getUnixTime(insertEndTime));
    }

    @Override
    public List<BPackageData> fastQuery(Long satelliteId, Long[] packageIds,
                                        TimeTypeEnum timeType, DelayFlagEnum delayFlag,
                                        LocalDateTime startTime, LocalDateTime endTime, Integer hourInterval) {
        TimeInterval timer = DateUtil.timer(true);
        timer.start("遥测包查询耗时");
        /* 查询时间按天拆分 */
        List<LocalDateTime[]> timeSplitList = DateUtil.splitByHour(startTime, endTime, hourInterval);
        int splitSize = timeSplitList.size();

        /* 使用2N个线程进行查询 */
        // 获取逻辑核心数
        final int cpuCoreNum = Runtime.getRuntime().availableProcessors();
        final int poolSize = cpuCoreNum << 1;
        // 构建线程池
        ThreadPoolExecutor threadPoolExecutor = new ThreadPoolExecutor(
                poolSize,
                poolSize,
                0L,
                TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>());

        /* 开始分页查询 */
        List<BPackageData> result = Collections.synchronizedList(new ArrayList<>());
        // poolSize次查询数据均为0则视为查询完毕
        CountDownLatch countDownLatch = new CountDownLatch(splitSize);
        timeSplitList.forEach(timeCondition -> {
            threadPoolExecutor
                    .execute(() -> {
                        try {
                            log.info("开始查询..当前limit{}，offset{}", timeCondition[0], timeCondition[1]);
                            List<BPackageData> packageDataList = this.query(satelliteId, packageIds,
                                    timeType, delayFlag, timeCondition[0], timeCondition[1]);
                            log.info("查询完毕！当前limit{}，offset{},条数{}", timeCondition[0], timeCondition[1], packageDataList.size());
                            result.addAll(packageDataList);
                        } catch (Exception e) {
                            e.printStackTrace();
                        } finally {
                            countDownLatch.countDown();
                        }
                    });
        });

        ThreadUtil.safeAwait(countDownLatch);
        log.info("遥测包查询耗时{}ms，查询数量{}条", DateUtil.nano2ms(timer.interval("遥测包查询耗时")), result.size());
        return result;
    }
}
