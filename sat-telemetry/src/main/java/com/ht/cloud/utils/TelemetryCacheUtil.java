package com.ht.cloud.utils;

import cn.hutool.core.util.ObjectUtil;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.ht.cloud.bo.ParamProcessCache;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.exception.ParamDataNullException;
import com.ht.cloud.service.ICustomRedisService;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * @program: sat-manager-cloud-custom-package
 * @description: 缓存遥测解析微服务常用数据
 * @author: JiachengLai
 * @create: 2022-07-20
 **/
@Slf4j
public class TelemetryCacheUtil extends CacheUtil {
    /**
     * 遥测参数数据缓存（用于组装自定义遥测参数）
     * key - satelliteId_paramId
     * value - BParamData
     */
    private static Map<String, BParamData> paramIdParamDataMap = new ConcurrentHashMap<>();

    /**
     * 遥测参数解析映射存储
     * key-参数id
     * value-CaffeineCache<rawValue,ParamProcessCache>
     * 单星内存占用约50MB
     */
    private static Cache<Long, Cache<String, ParamProcessCache>> paramIdCaffeineCacheMap = Caffeine.newBuilder().build();

    /**
     * 遥测帧数据缓存
     * key-satelliteId
     * value-CaffeineCache<frame,flag>
     */
    private static Cache<Long, Cache<String, Integer>> satelliteIdFrameCacheMap = Caffeine.newBuilder().build();

    /**
     * paramIdParamDataMap数据超时时间，单位秒
     */
    private static final Integer PARAMID_PARAMDATA_MAP_EXPIRE_TIME = 120;

    /**
     * 缓存卫星遥测参数数据
     *
     * @param satelliteId 卫星id
     * @param paramId     参数id
     * @param paramData   待缓存的遥测参数
     */
    public static void cacheParamData(Long satelliteId, Long paramId, BParamData paramData) {
        if (paramData.getDelayFlag()) {
            log.error("禁止缓存卫星延遥数据！");
            return;
        }
        paramIdParamDataMap.put(satelliteId + "_" + paramId, paramData);
    }

    /**
     * 判断遥测帧是否重复
     */
    public static Boolean isFrameExist(Long satelliteId, String frame) {
        Cache<String, Integer> frameCacheMap = satelliteIdFrameCacheMap.getIfPresent(satelliteId);
        if (ObjectUtil.isNull(frameCacheMap)) {
            return false;
        }
        return ObjectUtil.isNotNull(frameCacheMap.getIfPresent(frame));
    }

    public static void recordFrame(Long satelliteId, String frame) {
        Cache<String, Integer> frameCacheMap = satelliteIdFrameCacheMap.getIfPresent(satelliteId);
        /* 先判断对应卫星是否存在帧缓存Map */
        if (ObjectUtil.isNull(frameCacheMap)) {
            frameCacheMap = Caffeine
                    .newBuilder()
                    .maximumSize(256)
                    .build();
            satelliteIdFrameCacheMap.put(satelliteId, frameCacheMap);
        }
        /* 将源码值与工程值映射关系置入缓存 */
        frameCacheMap.put(frame, 1);
    }

    /**
     * 获取参数解析缓存
     *
     * @param paramId  参数id
     * @param rawValue 源码值
     */
    public static ParamProcessCache getParamProcessCache(Long paramId, String rawValue) {
        Cache<String, ParamProcessCache> rawValueParamProcessCacheMap = paramIdCaffeineCacheMap.getIfPresent(paramId);
        if (ObjectUtil.isNull(rawValueParamProcessCacheMap)) {
            return null;
        }
        return rawValueParamProcessCacheMap.getIfPresent(rawValue);
    }

    /**
     * 缓存参数解析映射
     */
    public static void putParamProcessCache(Long paramId, String rawValue, Double paramValue, String paramValueDetail) {
        Cache<String, ParamProcessCache> rawValueParamProcessCacheMap = paramIdCaffeineCacheMap.getIfPresent(paramId);
        /* 先判断对应参数是否存在缓存 */
        if (ObjectUtil.isNull(rawValueParamProcessCacheMap)) {
            rawValueParamProcessCacheMap = Caffeine
                    .newBuilder()
                    .maximumSize(256)
                    .build();
            paramIdCaffeineCacheMap.put(paramId, rawValueParamProcessCacheMap);
        }
        /* 将源码值与工程值映射关系置入缓存 */
        rawValueParamProcessCacheMap.put(rawValue, new ParamProcessCache(paramValue, paramValueDetail));
    }

    /**
     * 获取卫星遥测参数数据
     *
     * @param satelliteId   卫星id
     * @param paramId       参数id
     * @param satelliteTime 当前帧星时
     */
    public static BParamData getParamData(Long satelliteId, Long paramId, LocalDateTime satelliteTime) {
        BParamData paramData = paramIdParamDataMap.get(satelliteId + "_" + paramId);
        if (ObjectUtil.isNull(paramData)) {
            return null;
        }
        LocalDateTime dataSatelliteTime = paramData.getSatelliteTime();
        if (Duration.between(dataSatelliteTime, satelliteTime).getSeconds() > PARAMID_PARAMDATA_MAP_EXPIRE_TIME) {
            /* 缓存的数据太旧了则舍弃 */
            return null;
        }
        return paramData;
    }

    /**
     * 获取卫星遥测参数数据
     *
     * @param satelliteId 卫星id
     * @param paramId     参数id
     */
    public static BParamData getParamData(Long satelliteId, Long paramId) {
        LocalDateTime satelliteTime = ServiceUtil.getCustomRedisService().getSatelliteTime(satelliteId);
        if (ObjectUtil.isNull(satelliteTime)) {
            log.error("获取[{}_{}]遥测参数数据失败！原因：卫星实遥星时为空！", satelliteId, paramId);
            return null;
        }
        return getParamData(satelliteId, paramId, satelliteTime);
    }

    /**
     * 获取卫星遥测参数数据
     *
     * @param satelliteId 卫星id
     * @param paramCode   参数代号
     */
    public static BParamData getParamData(Long satelliteId, String paramCode) {
        ICustomRedisService customRedisService = BaseServiceUtil.getCustomRedisService();
        BParam param = customRedisService.getBParam(satelliteId, paramCode);
        if (ObjectUtil.isNull(param)) {
            log.error("获取[{}_{}]遥测参数数据失败！原因：值为空！", satelliteId, paramCode);
            return null;
        }
        return getParamData(satelliteId, param.getId());
    }

    /**
     * 获取卫星遥测参数工程值
     *
     * @param satelliteId 卫星id
     * @param paramCode   参数代号
     */
    public static Double getParamValue(Long satelliteId, String paramCode) {
        BParamData paramData = getParamData(satelliteId, paramCode);
        if (ObjectUtil.isNull(paramData)) {
            return null;
        }
        return paramData.getParamValue();
    }

    /**
     * 获取卫星遥测参数工程值（严格模式）
     *
     * @param satelliteId 卫星id
     * @param paramCode   参数代号
     */
    public static Double getParamValueStrictly(Long satelliteId, String paramCode) throws ParamDataNullException {
        Double paramValue = getParamValue(satelliteId, paramCode);
        if (ObjectUtil.isNull(paramValue)) {
            throw new ParamDataNullException(satelliteId, paramCode);
        }
        return paramValue;
    }

    /**
     * 获取卫星星时
     *
     * @param satelliteId 卫星id
     */
    public static LocalDateTime getSatelliteTime(Long satelliteId) {
        ICustomRedisService customRedisService = BaseServiceUtil.getCustomRedisService();
        return customRedisService.getSatelliteTime(satelliteId);
    }

}
