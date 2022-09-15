package com.ht.cloud.utils;


import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.service.*;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * @program: sat-manager-cloud
 * @description: 用于调用Service与数据缓存
 * @author: JiachengLai
 * @create: 2021-03-19
 **/

@Component
public class ServiceUtil {
    /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil util;

    @Autowired
    public IBSatelliteService satelliteService;

    @Autowired
    public IBParamService paramService;

    @Autowired
    public IBParamRuleService paramRuleService;

    @Autowired
    public IBParamDataService paramDataService;

    @Autowired
    public RocketMQTemplate rocketMQTemplate;

    @Autowired
    public IDEnumerateService enumerateService;

    @Autowired
    public RocketMQService rocketMQService;

    @Autowired
    public IBCustomizedParamService customizedParamService;

    @Autowired
    public IRedisService redisService;

    @Autowired
    public ICustomRedisService customRedisService;

    private static Map<Long, BParam> paramIdBParamMap;


    private volatile Map<Object, Object> paramRuleEtyMap;

    private volatile Map<Object, Object> satelliteMap;

    private volatile Map<Object, Object> paramRulesMap;

    @PostConstruct
    public void init() {
        util = this;
    }

    public void resetParamRuleEtyCache() {
        CacheUtil.initRuleIdRuleJsonsMap();
        paramRuleEtyMap = null;
        getParamRuleEtyCache();
    }

    public void resetParamRulesCache() {
        CacheUtil.initParamIdRuleJsonsMap();
        paramRulesMap = null;
        getParamRulesCache();
    }

    /**
     * 从缓存中拿取所有的参数规则缓存
     *
     * @return
     */
    public Map<Object, Object> getParamRulesCache() {
        if (CollectionUtil.isEmpty(this.paramRulesMap)) {
            CacheUtil.initParamIdRuleJsonsMap();
            this.paramRulesMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID);
        }
        return paramRulesMap;
    }

    public Map<Object, Object> getParamRuleEtyCache() {
        if (CollectionUtil.isEmpty(paramRuleEtyMap)) {
            synchronized (ServiceUtil.class) {
                CacheUtil.initRuleIdRuleJsonsMap();
                this.paramRuleEtyMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_RULEID);
            }
        }
        return paramRuleEtyMap;
    }

    /**
     * 从缓存中拿取所有的卫星缓存
     */
    public Map<Object, Object> getSatelliteIdSatelliteCache() {
        if (CollectionUtil.isEmpty(this.satelliteMap)) {
            CacheUtil.initSatelliteIdSatelliteJsonMap();
            this.satelliteMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_BSATELLITE);
        }
        return satelliteMap;
    }

    /**
     * 从缓存中拿取所有的参数缓存
     */
    public void cacheParamIdBParamMap() {
        CacheUtil.initParamIdParamJsonMap();
        Map<Long, BParam> paramIdBParamMap = new ConcurrentHashMap<>();
        redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID)
                .forEach((paramIdStr, bParamJson) -> {
                    paramIdBParamMap.put(Long.valueOf(paramIdStr.toString()), JacksonUtil.parseObject(bParamJson.toString(), BParam.class));
                });
        this.paramIdBParamMap = paramIdBParamMap;
    }

    /**
     * 根据参数id获取参数
     */
    public static BParam getBParam(Long paramId) {
        return paramIdBParamMap.get(paramId);
    }

    /**
     * 根据参数id获取参数
     */
    public static BParam getBParam(BParamData paramData) {
        return paramIdBParamMap.get(paramData.getParamId());
    }

    public static ICustomRedisService getCustomRedisService() {
        return ServiceUtil.util.customRedisService;
    }
}
