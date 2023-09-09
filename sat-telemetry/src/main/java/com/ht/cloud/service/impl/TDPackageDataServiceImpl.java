package com.ht.cloud.service.impl;

import cn.hutool.core.date.TimeInterval;
import com.ht.cloud.dao.mapper.TDBPackageDataMapper;
import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.enums.TelemetryTypeEnum;
import com.ht.cloud.enums.TimeTypeEnum;
import com.ht.cloud.factory.TDQueryThreadPoolSingleton;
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
    private TDBPackageDataMapper packageDataMapper;

    /**
     * 查询遥测包数据
     *
     * @param packageIds 查询的遥测包id
     * @param timeType   查询时间类型
     * @param delayFlag  查询延遥类型
     * @param startTime  查询开始时间
     * @param endTime    查询结束时间
     */
    @Override
    public List<BPackageData> query(Long[] packageIds,
                                    TimeTypeEnum timeType, DelayFlagEnum delayFlag, Boolean includeCanData,
                                    LocalDateTime startTime, LocalDateTime endTime) {
        TimeInterval timer = DateUtil.timer(true);
        timer.start("遥测包查询耗时");

        if (includeCanData == null) {
            includeCanData = true;
        }

        /* 查询时间按天拆分 */
        List<LocalDateTime[]> timeSplitList = DateUtil.splitByDay(startTime, endTime, 1);
        int splitSize = timeSplitList.size();

        /* 开始分页查询 */
        List<BPackageData> result = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch countDownLatch = new CountDownLatch(splitSize);
        for (LocalDateTime[] timeCondition : timeSplitList) {
            Boolean finalIncludeCanData = includeCanData;
            TDQueryThreadPoolSingleton
                    .getInstance()
                    .execute(() -> {
                        try {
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
                            result.addAll(packageDataMapper.query(packageIds, TelemetryTypeEnum.getPackageQueryType(delayFlag, finalIncludeCanData)
                                    , DateUtil.getUnixTime(timeCondition[0]), DateUtil.getUnixTime(timeCondition[1])
                                    , insertStartUnixTime, insertEndUnixTime));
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
