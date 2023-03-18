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
import com.ht.cloud.enums.NumberSystemEnum;
import com.ht.cloud.enums.SaveDataSource;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.stream.Collectors;

import static org.apache.commons.lang3.ArrayUtils.toArray;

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
    public List<BParamData> combineQuery(Long satelliteId, Long[] paramIds, Integer timeType, Integer delayFlag, LocalDateTime startTime, LocalDateTime endTime) {
        List<BParamData> paramDataList = new ArrayList<>();
        /* pg数据 */
        if (this.exist(satelliteId, paramIds, timeType, delayFlag, startTime, endTime)) {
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
    public List<BParamData> queryBySatelliteTime(Long satelliteId, Long[] paramIds, Integer delayFlag, LocalDateTime startTime, LocalDateTime endTime) {
        return this.lambdaQuery().eq(BParamData::getSatelliteId, satelliteId)
                .in(BParamData::getParamId, paramIds)
                .eq(delayFlag != 1, BParamData::getDelayFlag, delayFlag == 3)
                .between(BParamData::getSatelliteTime, startTime, endTime)
                .orderByAsc(BParamData::getSatelliteTime)
                .list();
    }

    @Override
    public List<BParamData> queryByInsertTime(Long satelliteId, Long[] paramIds, Integer delayFlag, LocalDateTime startTime, LocalDateTime endTime) {
        return this.lambdaQuery().eq(BParamData::getSatelliteId, satelliteId)
                .in(BParamData::getParamId, paramIds)
                .eq(delayFlag != 1, BParamData::getDelayFlag, delayFlag == 3)
                .between(BParamData::getInsertTime, startTime, endTime)
                .orderByAsc(BParamData::getSatelliteTime)
                .list();
    }

    @Override
    public Boolean exist(Long satelliteId, Long[] paramIds, Integer timeType, Integer delayFlag, LocalDateTime startTime, LocalDateTime endTime) {
        if (timeType != 1 && timeType != 2) {
            throw new RuntimeException("timeType只能为1（星上时间）或2（插入时间）!");
        }
        List<BParamData> dataList = null;
        LambdaQueryChainWrapper<BParamData> chainWrapper = this.lambdaQuery()
                .select(BParamData::getId)
                .eq(BParamData::getSatelliteId, satelliteId)
                .in(BParamData::getParamId, paramIds)
                .eq(delayFlag != 1, BParamData::getDelayFlag, delayFlag == 3)
                .last("limit 1");
        if (timeType == 1) {
            dataList = chainWrapper
                    .between(BParamData::getSatelliteTime, startTime, endTime)
                    .list();
        } else if (timeType == 2) {
            dataList = chainWrapper
                    .between(BParamData::getInsertTime, startTime, endTime)
                    .list();
        }
        return dataList.size() > 0;
    }

    @Override
    public List<BParamData> getParamDataFromPackage(Long satelliteId, Long[] paramIds, Integer timeType, Integer delayFlag, LocalDateTime startTime, LocalDateTime endTime) {
        if (timeType != 1 && timeType != 2) {
            throw new RuntimeException("timeType只能为1（星上时间）或2（插入时间）!");
        }
        List<BParam> paramList = paramService.lambdaQuery().in(BParam::getId,paramIds).eq(BParam::getSatelliteId,satelliteId).list();
        if(CollectionUtil.isEmpty(paramList)){
            return new ArrayList<>();
        }
        Set<Long> packageIdSet = paramList.stream().map(item->item.getPkgId()).collect(Collectors.toSet());
        Boolean queryDelayFlag= null;
        if(delayFlag != 1){
            queryDelayFlag = delayFlag == 3;
        }
        //先找到这个时间段的包
        List<BPackageData> packageDataList = packageDataService.getPackageList(satelliteId,packageIdSet,timeType,queryDelayFlag,startTime,endTime);
        if(CollectionUtil.isEmpty(packageDataList)){
            return new ArrayList<>();
        }
        Map<Long,List<BPackageData>> packageGroupMap =  packageDataList.stream().collect(Collectors.groupingBy(BPackageData::getPackageId));
        Map<BParam,List<BPackageData>> paramDataGroupMap = new HashMap<>();
        /* 追加到MaP里面 */
        paramList.forEach(bParam -> {
            paramDataGroupMap.put(bParam,packageGroupMap.get(bParam.getPkgId()));
        });
        BSatellite satellite = satelliteService.getById(satelliteId);
        return getParamData(packageDataList.size(), satellite,paramDataGroupMap);
    }

    private List<BParamData> getParamData(int size, BSatellite satellite, Map<BParam,List<BPackageData>> paramGroupMap) {
        TimeInterval timer = DateUtil.timer();
        Set<BParam> pramsList  = paramGroupMap.keySet();
        /* 遥测包各参数解析 */
        int bParamListLength = pramsList.size();
        // 提取一些参数解析公共配置
        TelemetryParseConfig parseConfig = new TelemetryParseConfig();
        List<BParamData> paramDataList = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch paramLatch = new CountDownLatch(bParamListLength);
        SaveDataSource saveDataSource = SaveDataSource.TD_ENGINE;
        LocalDateTime now = LocalDateTime.now();
        for (BParam bParam :pramsList){
            List<BPackageData> packageDataList = paramGroupMap.get(bParam);
            /* 可能没有对应的包数据 */
            if(CollectionUtil.isEmpty(packageDataList)){
                paramLatch.countDown();
                continue;
            }
            List<List<BPackageData>> splitList = CollectionUtil.split(packageDataList, 200);
            ProtocolParam.ParamDataConfig delayParamDataConfig = new ProtocolParam.ParamDataConfig(true, now, parseConfig, saveDataSource);
            ProtocolParam.ParamDataConfig normalParamDataConfig = new ProtocolParam.ParamDataConfig(false, now, parseConfig, saveDataSource);
            //每个参数起一个线程
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                 //每200个包再起一个线程
                int splitSize = splitList.size();
                CountDownLatch packageLatch = new CountDownLatch(splitSize);
                for (List<BPackageData> splitPackageDataList : splitList) {
                    CachedThreadPoolSingleton.getInstance().execute(() -> {
                        for(BPackageData packageData:splitPackageDataList){
                            try {
                                ProtocolParam protocolParam = ProtocolParam.make(satellite, bParam, packageData.getPackageData(), NumberSystemEnum.BIN, packageData.getDelayFlag()?delayParamDataConfig:normalParamDataConfig);
                                BParamData paramData = protocolParam.unpack();
                                if (ObjectUtil.isNotNull(paramData)) {
                                    paramDataList.add(paramData);
                                    paramData.setInsertTime(packageData.getInsertTime());
                                    paramData.setSatelliteTime(packageData.getSatelliteTime());
                                    paramData.setTaskId(packageData.getTaskId());
                                }
                            } catch (Exception e) {
                                log.error(String.format("%s包中参数%s解析异常", satellite.getCnName(), bParam.getParaCode()), e);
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
        log.error(" {} 耗时>>>> {} ",size,timer.intervalMs());
        return paramDataList;
    }
}
