package com.ht.cloud.service.impl;

import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.param.ProtocolParam;
import com.ht.cloud.dao.mapper.TDBParamDataMapper;
import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.enums.TimeTypeEnum;
import com.ht.cloud.factory.CPUBoundThreadPoolSingleton;
import com.ht.cloud.service.ITDBPackageDataService;
import com.ht.cloud.service.ITDBParamDataService;
import com.ht.cloud.utils.ArrayUtil;
import com.ht.cloud.utils.CollectionUtil;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.ThreadUtil;
import com.ht.cloud.vo.ParamReportVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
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
    private ITDBPackageDataService tdBPackageDataService;

    @Override
    public List<ParamReportVO> runSql(String sql) {
        return paramDataMapper.runSql(sql);
    }

    @Override
    public List<BParamData> queryLatestFromPackage(Long satelliteId, Long[] paramIds) {
        /* 参数归类 */
        // 根据参数id获取BParam对象
        List<BParam> params = new ArrayList<>();
        if(ArrayUtil.isNotEmpty(paramIds)){
            for ( Long paramId : paramIds){
                BParam param = CacheService.getBParam(paramId);
                if(ObjectUtil.isNotNull(param)){
                    params.add(param);
                }else{
                    log.error("错误的参数ID {}",paramId);
                }
            }
        }else{
            return new ArrayList<>();
        }
        if(CollectionUtil.isEmpty(params)){
            return new ArrayList<>();
        }

        // 参数分包归类
        Map<Long, List<BParam>> pkgIdBParamsMap = params.stream()
                .collect(Collectors.groupingBy(BParam::getPkgId));
        // 获取pkgIds
        Long[] pkgIds = pkgIdBParamsMap.keySet().toArray(new Long[0]);

        /* 使用2N个线程进行查询最新遥测包查询 */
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

        List<BPackageData> result = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch countDownLatch = new CountDownLatch(pkgIds.length);
        for (Long pkgId : pkgIds) {
            threadPoolExecutor
                    .execute(() -> {
                        try {
                            result.add(tdBPackageDataService.queryLatest(pkgId));
                        } catch (Exception e) {
                            e.printStackTrace();
                        } finally {
                            countDownLatch.countDown();
                        }
                    });
        }
        ThreadUtil.safeAwait(countDownLatch);

        return produceByPackageDataList(params, pkgIdBParamsMap, result);
    }

    @Override
    public List<BParamData> queryFromPackage(Long satelliteId, Long[] paramIds,
                                             TimeTypeEnum timeType, DelayFlagEnum delayFlag,
                                             LocalDateTime startTime, LocalDateTime endTime) {
        TimeInterval timer = DateUtil.timer(true);
        /* 参数归类 */

        // 根据参数id获取BParam对象
        List<BParam> params = new ArrayList<>();
        if(ArrayUtil.isNotEmpty(paramIds)){
            for ( Long paramId : paramIds){
                BParam param = CacheService.getBParam(paramId);
                if(ObjectUtil.isNotNull(param)){
                    params.add(param);
                }else{
                    log.error("错误的参数ID {}",paramId);
                }
            }
        }else{
            return new ArrayList<>();
        }
        if(CollectionUtil.isEmpty(params)){
            return new ArrayList<>();
        }

        // 参数分包归类
        Map<Long, List<BParam>> pkgIdBParamsMap = params.stream()
                .collect(Collectors.groupingBy(BParam::getPkgId));
        // 获取pkgIds
        Long[] pkgIds = pkgIdBParamsMap.keySet().toArray(new Long[0]);

        /* 查询遥测包数据并归类 */
        List<BPackageData> packageDataList = this.tdBPackageDataService
                .fastQueryForUnpacking(pkgIds, timeType, delayFlag, startTime, endTime);

        return produceByPackageDataList(params, pkgIdBParamsMap, packageDataList);
    }

    /**
     * 根据遥测包数据解析出遥测参数
     */
    public List<BParamData> produceByPackageDataList(List<BParam> params,
                                                     Map<Long, List<BParam>> pkgIdBParamsMap,
                                                     List<BPackageData> packageDataList) {
        /* 遥测包数据解析 */
        TimeInterval timer = DateUtil.timer(true);
        timer.start("遥测包解析耗时");
        // 初始化相关对象
        List<BParamData> result = Collections.synchronizedList(new ArrayList<>());
        int packageDataNum = packageDataList.size();
        AtomicLong paramDataCounter = new AtomicLong();
        CountDownLatch latch = new CountDownLatch(packageDataNum);
        // 创建遥测参数解析对象
        Map<Long, ProtocolParam> idProtocolParamMap = params.stream()
                .collect(Collectors.toMap(BParam::getId, param -> ProtocolParam.make(CacheService.getSatellite(param.getSatelliteId()), param)));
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
                                BParamData paramData = idProtocolParamMap
                                        .get(param.getId())
                                        .unpack(packageData.getTaskId(), DelayFlagEnum.getEnum(packageData.getDelayFlag()),
                                                ProtocolParam.extractUnmaskedRawValueHex(param, data),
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
