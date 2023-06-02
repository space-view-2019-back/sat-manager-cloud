package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.param.ProtocolParam;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dao.mapper.BParamDataMapper;
import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.enums.SaveDataSource;
import com.ht.cloud.enums.TimeTypeEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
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
public class BParamDataServiceImpl extends ServiceImpl<BParamDataMapper, BParamData> implements IBParamDataService {
    @Autowired
    private ITDBParamDataService tdParamDataService;

    @Autowired
    private IBPackageDataService packageDataService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IBParamService paramService;

    @Autowired
    private IRedisService redisService;

    @Override
    public List<BParamData> combineQuery(Long satelliteId, Long[] paramIds,
                                         TimeTypeEnum timeType, DelayFlagEnum delayFlag,
                                         LocalDateTime startTime, LocalDateTime endTime) {
        List<BParamData> paramDataList = new ArrayList<>();
        /* pg数据 */
        //        if (this.exist(satelliteId, paramIds, timeType, delayFlag, startTime, endTime)) {
        //            List<BParamData> pgData = this.query(satelliteId, paramIds, timeType, delayFlag, startTime, endTime);
        //            paramDataList.addAll(pgData);
        //        }
        /* td数据 */
        List<BParamData> tdData = tdParamDataService.query(satelliteId, paramIds, timeType, delayFlag, startTime, endTime);
        paramDataList.addAll(tdData);
        return paramDataList;
    }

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
                .eq(delayFlag != DelayFlagEnum.ALL, BParamData::getDelayFlag, delayFlag.isDelayed())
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
                .eq(delayFlag != DelayFlagEnum.ALL, BParamData::getDelayFlag, delayFlag.isDelayed())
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
                .eq(delayFlag != DelayFlagEnum.ALL, BParamData::getDelayFlag, delayFlag.isDelayed())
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

    @Override
    public List<BParamData> getParamDataFromPackage(List<BParamData> paramDataList, Long satelliteId, Long[] paramIds,
                                                    TimeTypeEnum timeType, DelayFlagEnum delayFlag,
                                                    LocalDateTime startTime, LocalDateTime endTime) {
        Map<Long, BParam> paramMap = paramService.lambdaQuery().in(BParam::getId, paramIds).eq(BParam::getSatelliteId, satelliteId).list().stream().collect(Collectors.toMap(BParam::getId, e -> e));
        if (CollectionUtil.isEmpty(paramMap)) {
            return paramDataList;
        }
        List<BParam> paramList = paramMap.values().stream().collect(Collectors.toList());
        Map<Long, Long> paramPkgIdMap = paramList.stream().collect(Collectors.toMap(BParam::getId, BParam::getPkgId));
        Set<Long> packageIdSet = paramPkgIdMap.values().stream().collect(Collectors.toSet());

        if (CollectionUtil.isNotEmpty(paramDataList)) {
            //校验是否数据齐全
            Map<Long, Long> packageCount = packageDataService.getPackageListLength(satelliteId, packageIdSet, timeType, delayFlag, startTime, endTime);
            Map<Long, AtomicLong> checkFrameCountSize = new HashMap<>();
            paramDataList.stream().forEach(item -> {
                AtomicLong paramCount = checkFrameCountSize.getOrDefault(item.getParamId(), new AtomicLong(0));
                paramCount.getAndIncrement();
                checkFrameCountSize.put(item.getParamId(), paramCount);
            });
            checkFrameCountSize.forEach((paramId, paramSize) -> {
                Long pkgSize = packageCount.get(paramPkgIdMap.get(paramId));
                log.info("{} 参数目 {}, {}包数目{} ", paramId, paramSize, paramPkgIdMap.get(paramId), pkgSize);
                /*  数量一致，不需要特殊处理 */
                if (ObjectUtil.isNotNull(pkgSize) && Math.abs(paramSize.get() - pkgSize.longValue()) < 10) {
                    paramPkgIdMap.remove(paramId);
                }
            });
        } else {
            paramDataList = new ArrayList<>();
        }
        /* 数量足够，和包数目一致，不需要再解析一遍 */
        if (CollectionUtil.isEmpty(paramPkgIdMap)) {
            return paramDataList;
        }
        packageIdSet = paramPkgIdMap.values().stream().collect(Collectors.toSet());
        log.info("待解析包{}", packageIdSet);
        List<BPackageData> packageDataList = packageDataService.getPackageList(satelliteId, packageIdSet, timeType, delayFlag, startTime, endTime);
        if (CollectionUtil.isEmpty(packageDataList)) {
            return paramDataList;
        }
        Map<Long, List<BPackageData>> packageGroupMap = packageDataList.stream().collect(Collectors.groupingBy(BPackageData::getPackageId));
        Map<BParam, List<BPackageData>> paramDataGroupMap = new HashMap<>();
        /* 追加到MaP里面 */
        paramList.stream().filter(item -> paramPkgIdMap.containsKey(item.getId())).forEach(bParam -> {
            paramDataGroupMap.put(bParam, packageGroupMap.get(bParam.getPkgId()));
        });
        BSatellite satellite = satelliteService.getById(satelliteId);
        paramDataList.addAll(getParamData(packageDataList.size(), satellite, paramDataGroupMap, startTime, endTime));
        return paramDataList;
    }


    private List<BParamData> getParamData(int size, BSatellite satellite,
                                          Map<BParam, List<BPackageData>> paramGroupMap,
                                          LocalDateTime startTime, LocalDateTime endTime) {
        TimeInterval timer = DateUtil.timer();
        Set<BParam> params = paramGroupMap.keySet();
        /* 遥测包各参数解析 */
        int bParamListLength = params.size();
        // 提取一些参数解析公共配置
        List<BParamData> paramDataList = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch paramLatch = new CountDownLatch(bParamListLength);
        SaveDataSource saveDataSource = SaveDataSource.TD_ENGINE;
        LocalDateTime now = LocalDateTime.now();
        for (BParam param : params) {
            List<BPackageData> packageDataList = paramGroupMap.get(param);
            /* 可能没有对应的包数据 */
            if (CollectionUtil.isEmpty(packageDataList)) {
                paramLatch.countDown();
                continue;
            }
            List<List<BPackageData>> splitList = CollectionUtil.split(packageDataList, 200);
            ProtocolParam.ParamDataConfig delayParamDataConfig = new ProtocolParam.ParamDataConfig(null, true, now, now, saveDataSource);
            ProtocolParam.ParamDataConfig normalParamDataConfig = new ProtocolParam.ParamDataConfig(null, false, now, now, saveDataSource);
            //每个参数起一个线程
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                //每200个包再起一个线程
                int splitSize = splitList.size();
                CountDownLatch packageLatch = new CountDownLatch(splitSize);
                for (List<BPackageData> splitPackageDataList : splitList) {
                    CachedThreadPoolSingleton.getInstance().execute(() -> {
                        for (BPackageData packageData : splitPackageDataList) {
                            try {
                                ProtocolParam protocolParam = ProtocolParam.make(satellite, param, ProtocolParam.DataTypeEnum.PACKAGE_DATA, packageData.getPackageData(), packageData.getDelayFlag() ? delayParamDataConfig : normalParamDataConfig);
                                BParamData paramData = protocolParam.unpack();
                                if (ObjectUtil.isNotNull(paramData)) {
                                    paramDataList.add(paramData);
                                    paramData.setInsertTime(packageData.getInsertTime());
                                    paramData.setSatelliteTime(packageData.getSatelliteTime());
                                    paramData.setTaskId(packageData.getTaskId());
                                }
                            } catch (Exception e) {
                                log.error(String.format("%s包中参数%s解析异常", satellite.getCnName(), param.getParaCode()), e);
                            }
                        }
                        packageLatch.countDown();
                    });
                }
                try {
                    packageLatch.await();
                } catch (Exception e) {

                }
                paramLatch.countDown();
            });
        }
        try {
            paramLatch.await();
        } catch (Exception e) {

        }
        log.info("推送{}包解析数据入库 {} # {},解析耗时{}", size, LocalDateTimeUtil.formatNormal(startTime), LocalDateTimeUtil.formatNormal(endTime), timer.intervalMs());
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            List<String> jsonList = paramDataList.stream().map(item -> JacksonUtil.toJsonString(item)).collect(Collectors.toList());
            redisService.lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PARAMDATA, jsonList.toArray());
        });
        return paramDataList;
    }
}
