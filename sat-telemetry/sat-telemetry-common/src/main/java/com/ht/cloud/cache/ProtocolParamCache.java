package com.ht.cloud.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.ht.cloud.cache.wrapper.BytesWrapper;
import com.ht.cloud.telemetry.ParamProcessCache;
import lombok.Getter;

import java.util.concurrent.TimeUnit;

/**
 * @program: sat-manager-cloud-dev
 * @description: 存储和管理遥测参数解析的缓存类，通过 Caffeine 缓存提供高效的数据存取和过期管理
 * @author: Jason
 * @create: 2025-01-25
 **/
public class ProtocolParamCache {
    /**
     * 遥测参数解析映射存储
     * key-ParamProcessCacheKey
     * value-CaffeineCache<rawValue, ParamProcessCache>（存储源码值到解析结果的映射）
     */
    @Getter
    private static final Cache<Long, Cache<BytesWrapper, ParamProcessCache>> paramIdProcessCacheMap = Caffeine.newBuilder().build();

    /**
     * 缓存参数解析映射
     *
     * @param paramId          参数ID，用于作为缓存的主键
     * @param unmaskedRawValue 未处理的源码值（原始字节数组），用于与工程值进行映射
     * @param rawValue         源码值的字符串表示，通常用于显示或进一步解析
     * @param paramValue       工程值，经过处理后的具体值
     * @param paramValueDetail 工程值的详细描述，包括单位等附加信息
     *
     * 该方法会将指定的参数解析映射关系（源码值 -> 工程值及详细信息）存储到缓存中。
     * 如果参数ID的缓存不存在，则会新建一个缓存。缓存会根据访问时间自动过期，最多保存60个元素，并在60秒内未访问时过期。
     */
    public static void putParamProcessCache(Long paramId, byte[] unmaskedRawValue, String rawValue, Double paramValue, String paramValueDetail) {
        Cache<BytesWrapper, ParamProcessCache> rawValueToParamProcessCache = paramIdProcessCacheMap.getIfPresent(paramId);
        /* 先判断对应参数是否存在缓存 */
        if (rawValueToParamProcessCache == null) {
            rawValueToParamProcessCache = Caffeine
                    .newBuilder()
                    .maximumSize(60) // 最多存储最近一分钟的数据
                    .expireAfterAccess(60, TimeUnit.SECONDS) // 如果60s没有被访问直接过期，说明数据非热点
                    .build();
            paramIdProcessCacheMap.put(paramId, rawValueToParamProcessCache);
        }

        /* 将源码值与工程值映射关系置入缓存 */
        rawValueToParamProcessCache.put(new BytesWrapper(unmaskedRawValue), new ParamProcessCache(rawValue, paramValue, paramValueDetail));
    }

    /**
     * 获取指定参数ID和源码值对应的解析结果
     *
     * @param paramId  参数ID
     * @param rawValue 源码值（字节数组）
     * @return ParamProcessCache 返回参数解析缓存（如果存在的话），包含源码值、工程值以及详细描述
     *
     * 该方法根据提供的参数ID和源码值，查找对应的缓存数据。如果缓存中没有该数据，返回null。
     * 该方法能够加速参数解析过程，避免每次都重新计算解析值。
     */
    public static ParamProcessCache getParamProcessCache(Long paramId, byte[] rawValue) {
        Cache<BytesWrapper, ParamProcessCache> rawValueToParamProcessCache = paramIdProcessCacheMap.getIfPresent(paramId);
        if (rawValueToParamProcessCache == null) {
            return null;
        }
        return rawValueToParamProcessCache.getIfPresent(new BytesWrapper(rawValue));
    }
}
