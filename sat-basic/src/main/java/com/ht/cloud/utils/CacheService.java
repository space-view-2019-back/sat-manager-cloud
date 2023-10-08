package com.ht.cloud.utils;

import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.model.entity.BParamRule;
import com.ht.cloud.model.entity.BSatellite;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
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
@Order(2)
public class CacheService extends CacheUtil {

    /* ++++++++++++++++++++++++++++++++++BSatellite相关缓存++++++++++++++++++++++++++++++++++ */
    /**
     * 卫星对象缓存
     */
    private static Map<Long, BSatellite> satelliteCache;

    /* ++++++++++++++++++++++++++++++++++健康判读相关缓存++++++++++++++++++++++++++++++++++ */
    /**
     * 遥测参数对应的判读规则
     * key-paramId
     * value-判读规则List
     */
    private static Map<Long, List<BParamRule>> paramIdParamRulesCache;

    /**
     * 缓存是否建立完毕
     */
    private static CountDownLatch initCountDownLatch = new CountDownLatch(1);

    static {
        new Thread(() -> {
            /* 等待ServiceUtil初始化完毕 */
            log.info("========基础微服务热点数据开始创建...==========");
            buildSatelliteCache();
            buildParamIdRulesCache();
            log.info("========基础解析微服务热点数据创建完毕==========");
            initCountDownLatch.countDown();
        }).start();
    }

    /**
     * 等待缓存数据建立完毕
     */
    public static void checkReady() {
        ThreadUtil.safeAwait(initCountDownLatch);
    }

    /**
     * 建立卫星缓存
     * key-satlliteId
     * value-BSatellite
     */
    private static void buildSatelliteCache() {
        satelliteCache = ServiceUtil.getSatelliteService()
                .list()
                .stream()
                .collect(Collectors.toMap(BSatellite::getId, e -> e));
        log.info("========satelliteID-bSatellite映射创建完毕...==========");
    }

    /**
     * 获取卫星缓存
     *
     * @param satelliteId 卫星id
     */
    public static BSatellite getSatellite(Long satelliteId) {
        return satelliteCache.get(satelliteId);
    }

    /* ++++++++++++++++++++++++++++++++++++++++++++++++++健康判读缓存++++++++++++++++++++++++++++++++++++++++++++++++++ */

    /**
     * 缓存所有参数的rule，key-paramId value-bParamRuleJsons
     */
    public static void buildParamIdRulesCache() {
        List<Long> associatedIds = new ArrayList<>();
        List<BParamRule> paramRules = ServiceUtil.getParamRuleService()
                .lambdaQuery()
                .eq(BParamRule::getStatus, true)
                .list();

        paramRules.forEach(paramRule -> {
            String associateIds = paramRule.getAssociateRuleId();
            if (StrUtil.isNotEmpty(associateIds)) {
                String[] associateId = associateIds.replaceAll(" ", "").split(",");
                for (String s : associateId) {
                    associatedIds.add(Long.valueOf(s));
                }
            }
        });

        //获取已被其他规则关联的规则,并去除
        if (CollectionUtil.isNotEmpty(associatedIds)) {
            List<BParamRule> associatedRules = ServiceUtil.getParamRuleService()
                    .lambdaQuery()
                    .in(BParamRule::getId, associatedIds)
                    .list();
            paramRules.removeAll(associatedRules);
        }

        paramIdParamRulesCache = paramRules.stream().collect(Collectors.groupingBy(BParamRule::getParamId));
    }

    /**
     * 获取遥测参数判读规则
     */
    public static List<BParamRule> getParamRules(Long paramId) {
        return paramIdParamRulesCache.get(paramId);
    }

    @Data
    @AllArgsConstructor
    public static class CombineCacheKey {
        private Object key1;
        private Object key2;
    }
}
