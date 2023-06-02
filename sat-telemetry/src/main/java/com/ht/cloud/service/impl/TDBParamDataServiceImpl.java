package com.ht.cloud.service.impl;

import cn.hutool.core.date.TimeInterval;
import com.ht.cloud.bo.param.ProtocolParam;
import com.ht.cloud.dao.mapper.TDBParamDataMapper;
import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.enums.TimeTypeEnum;
import com.ht.cloud.factory.CPUBoundThreadPoolSingleton;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.ITDBPackageDataService;
import com.ht.cloud.service.ITDBParamDataService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.ThreadUtil;
import com.ht.cloud.vo.ParamReportVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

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
public class TDBParamDataServiceImpl implements ITDBParamDataService {
    @Autowired
    private TDBParamDataMapper paramDataMapper;

    @Autowired
    private IBParamDataService paramDataService;

    @Autowired
    private ITDBPackageDataService tdBPackageDataService;

    @Override
    public List<BParamData> query(Long satelliteId, Long[] paramIds,
                                  TimeTypeEnum timeType, DelayFlagEnum delayFlag,
                                  LocalDateTime startTime, LocalDateTime endTime) {
        Boolean isDelay = delayFlag.isDelayed();
        List<BParamData> paramDataList = new ArrayList<>();
        if (timeType == TimeTypeEnum.SATELLITE_TIME) {
            paramDataList = paramDataMapper.queryBySatelliteTime(satelliteId, paramIds, isDelay
                    , DateUtil.getUnixTime(startTime), DateUtil.getUnixTime(endTime));
        } else if (timeType == TimeTypeEnum.INSERT_TIME) {
            LocalDateTime insertStartTime = startTime;
            LocalDateTime insertEndTime = endTime;
            /* 先根据星时查询（插入时间外扩3天），再根据插入时间查 */
            startTime = insertStartTime.minusDays(3);
            endTime = insertEndTime.plusDays(3);
            paramDataList = paramDataMapper.queryByInsertTime(satelliteId, paramIds, isDelay
                    , DateUtil.getUnixTime(startTime), DateUtil.getUnixTime(endTime)
                    , DateUtil.getUnixTime(insertStartTime), DateUtil.getUnixTime(insertEndTime));
        }
        return paramDataService.getParamDataFromPackage(paramDataList, satelliteId, paramIds, timeType, delayFlag, startTime, endTime);
    }

    @Override
    public BParamData getLast(Long satelliteId, Long paramId) {
        return paramDataMapper.getLast(satelliteId, paramId);
    }

    @Override
    public List<ParamReportVO> runSql(String sql) {
        return paramDataMapper.runSql(sql);
    }

    @Override
    public List<BParamData> queryFromPackage(Long satelliteId, Long[] paramIds,
                                             TimeTypeEnum timeType, DelayFlagEnum delayFlag,
                                             LocalDateTime startTime, LocalDateTime endTime, Integer hourInterval) {
        TimeInterval timer = DateUtil.timer(true);
        /* 参数归类 */
        // 根据参数id获取BParam对象
        List<BParam> params = Arrays.stream(paramIds)
                .map(CacheService::getBParam)
                .collect(Collectors.toList());
        // 参数分包归类
        Map<Long, List<BParam>> pkgIdBParamsMap = params.stream()
                .collect(Collectors.groupingBy(BParam::getPkgId));
        // 获取pkgIds
        Long[] pkgIds = pkgIdBParamsMap.keySet().toArray(new Long[0]);

        /* 查询遥测包数据并归类 */
        timer.start("遥测包查询耗时");
        List<BPackageData> packageDataList = this.tdBPackageDataService
                .fastQuery(satelliteId, pkgIds, timeType, delayFlag, startTime, endTime, hourInterval);
        log.info(String.format("遥测包查询耗时:%s ms", DateUtil.nano2ms(timer.interval("遥测包查询耗时"))));

        /* 遥测包数据解析 */
        timer.start("遥测包解析耗时");
        // 初始化相关对象
        BSatellite satellite = CacheService.getSatellite(satelliteId);
        List<BParamData> result = Collections.synchronizedList(new ArrayList<>());
        int packageDataNum = packageDataList.size();
        AtomicLong paramDataCounter = new AtomicLong();
        CountDownLatch latch = new CountDownLatch(packageDataNum);
        // 创建遥测参数解析对象
        Map<Long, ProtocolParam> idProtocolParamMap = params.stream()
                .collect(Collectors.toMap(BParam::getId, param -> ProtocolParam.make(satellite, param)));
        // 遥测包数据解析
        packageDataList.forEach(packageData -> {
            CPUBoundThreadPoolSingleton.getInstance().execute(() -> {
                // 获取遥测包对象
                String data = packageData.getPackageData();
                // 获取本次解析遥测参数
                pkgIdBParamsMap
                        .get(packageData.getPackageId())
                        .forEach(param -> {
                            try {
                                ProtocolParam protocolParam = idProtocolParamMap.get(param.getId());
                                String rawValue = ProtocolParam.extractRawValue(satellite, param, ProtocolParam.DataTypeEnum.PACKAGE_DATA, data);
                                BParamData paramData = protocolParam.unpack(
                                        packageData.getTaskId(), packageData.getDelayFlag(), rawValue,
                                        packageData.getSatelliteTime(), packageData.getInsertTime(),
                                        null);
                                if (paramData != null) {
                                    result.add(paramData);
                                    paramDataCounter.incrementAndGet();
                                }
                            } catch (Exception e) {
                                e.printStackTrace();
                            }
                        });
                // 解析完毕减少计数
                latch.countDown();
            });
        });
        ThreadUtil.safeAwait(latch);
        log.info(String.format("遥测包解析耗时:%s ms", DateUtil.nano2ms(timer.interval("遥测包解析耗时"))));

        Double costMs = DateUtil.nano2ms(timer.interval());
        long paramDataCount = paramDataCounter.get();
        double speedPerSec = paramDataCount / costMs * 1000;
        double hoursPerSec = speedPerSec / 3600;
        log.info("解析遥测包数据{}个，解析遥测参数{}个，耗时{}ms，解析速度{}参/秒，平均可每秒解析单参{}小时数据",
                packageDataNum, paramDataCount, costMs, speedPerSec, hoursPerSec);
        return result;
    }
}
