package com.ht.cloud.utils;


import java.util.Map;

import javax.annotation.PostConstruct;

import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.IBParamRuleService;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.RocketMQService;

import cn.hutool.core.collection.CollectionUtil;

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
    public RocketMQTemplate rocketMQTemplate;

    @Autowired
    public RocketMQService rocketMQService;

    @Autowired
    IRedisService redisService;
    
    private volatile Map<Object, Object> paramRuleEtyMap;
    
    private volatile Map<Object, Object> satelliteMap;
    
    private volatile Map<Object, Object> paramMap;
    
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
     * @return
     */
    public Map<Object, Object> getParamRulesCache() {
        if (CollectionUtil.isEmpty(this.paramRulesMap)) {
            this.paramRulesMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID);
            if (CollectionUtil.isEmpty(this.paramRulesMap)) {
                CacheUtil.initParamIdRuleJsonsMap();
                this.paramRulesMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID);
            }
        }
        return paramRulesMap;
    }
    
    public Map<Object, Object> getParamRuleEtyCache() {
        if (CollectionUtil.isEmpty(this.paramRuleEtyMap)) {
            synchronized (ServiceUtil.class){
                paramRuleEtyMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_RULEID);
                if (CollectionUtil.isEmpty(this.paramRuleEtyMap)) {
                    CacheUtil.initRuleIdRuleJsonsMap();
                    return redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_RULEID);
                }
            }
        }
        return paramRuleEtyMap;
    }
    
    /**
     * 从缓存中拿取所有的卫星缓存
     */
    public Map<Object, Object> getSatelliteIdSatelliteCache() {
        if (CollectionUtil.isEmpty(this.satelliteMap)) {
            this.satelliteMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_BSATELLITE);
            if (CollectionUtil.isEmpty(this.satelliteMap)) {
                CacheUtil.initSatelliteIdSatelliteJsonMap();
                this.satelliteMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_BSATELLITE);
            }
        }
        return satelliteMap;
    }
    
    /**
     * 从缓存中拿取所有的参数缓存
     */
    public Map<Object, Object> getParamIdParamCache() {
        /*  */
        if (CollectionUtil.isEmpty(this.paramMap)) {
            this.paramMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID);
            if (CollectionUtil.isEmpty(this.paramMap)) {
                CacheUtil.initParamIdParamJsonMap();
                this.paramMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID);
            }
        }
        return paramMap;
    }
    
}
