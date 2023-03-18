package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dao.mapper.TDBParamDataMapper;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ITDBParamDataService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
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
    private IRedisService redisService;

    @Override
    public List<BParamData> query(Long satelliteId, Long[] paramIds, Integer timeType, Integer delayFlag, LocalDateTime startTime, LocalDateTime endTime) {
        Boolean isDelay = null;
        if (delayFlag == 2) {
            isDelay = false;
        } else if (delayFlag == 3) {
            isDelay = true;
        }
        List<BParamData>  retList = new ArrayList<>();
        if (timeType == 1) {
            retList = paramDataMapper.queryBySatelliteTime(satelliteId, paramIds, isDelay
                    , DateUtil.formatByDefault(startTime), DateUtil.formatByDefault(endTime));
        } else if (timeType == 2) {
            LocalDateTime insertStartTime = startTime;
            LocalDateTime insertEndTime = endTime;
            /* 先根据星时查询（插入时间外扩3天），再根据插入时间查 */
            startTime = insertStartTime.minusDays(3);
            endTime = insertEndTime.plusDays(3);
            retList = paramDataMapper.queryByInsertTime(satelliteId, paramIds, isDelay
                    , DateUtil.formatByDefault(startTime), DateUtil.formatByDefault(endTime)
                    , DateUtil.formatByDefault(insertStartTime), DateUtil.formatByDefault(insertEndTime));
        }
        if(CollectionUtil.isEmpty(retList)){
            /* 没有数据直接去查包解析，有数据时间塞到TD里面  */
            /* 后期可以指定策略，匹配到需要解析时间段的包  */
            List<BParamData> tdPkgParamData = paramDataService.getParamDataFromPackage(satelliteId, paramIds, timeType, delayFlag, startTime, endTime);
            if(CollectionUtil.isNotEmpty(tdPkgParamData)){
                log.info("推送包解析数据入库 {} # {}", LocalDateTimeUtil.formatNormal(startTime), LocalDateTimeUtil.formatNormal(endTime));
                CachedThreadPoolSingleton.getInstance().execute(()->{
                    List<String> jsonList = tdPkgParamData.stream().map(item-> JacksonUtil.toJsonString(item)).collect(Collectors.toList());
                    redisService.lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PARAMDATA, jsonList.toArray() );
                });
            }
            return tdPkgParamData;
        }
        return retList;
    }

    @Override
    public BParamData getLast(Long satelliteId, Long paramId) {
        return paramDataMapper.getLast(satelliteId, paramId);
    }
}
