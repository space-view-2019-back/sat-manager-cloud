package com.ht.cloud.service.impl;

import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.utils.CacheUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-25
 */
@Slf4j
@Service
public class CacheService extends CacheUtil {
    /**
     * 卫星对象缓存
     */
    private static Map<Long, BSatellite> satelliteCache;

    /**
     * 缓存是否建立完毕
     */
    public static Boolean ready = false;

    static {
        /* 等待ServiceUtil初始化完毕 */
        while (!ServiceUtil.ready) {
            ThreadUtil.safeSleep(300);
        }
        log.info("========遥测解析微服务热点数据开始创建...==========");
        buildSatelliteCache();
        ready = true;
        log.info("========遥测解析微服务热点数据创建完毕==========");
    }

    /**
     * 建立卫星缓存
     * key-satlliteId
     * value-BSatellite
     */
    public static void buildSatelliteCache() {
        satelliteCache = ServiceUtil.getSatelliteService()
                .list()
                .stream()
                .collect(Collectors.toMap(BSatellite::getId, e -> e));
        log.info("========SatelliteID-BSatellite映射创建完毕...==========");
    }

    /**
     * 获取卫星缓存
     *
     * @param satelliteId 卫星id
     */
    public static BSatellite getSatellite(Long satelliteId) {
        return satelliteCache.get(satelliteId);
    }
}
