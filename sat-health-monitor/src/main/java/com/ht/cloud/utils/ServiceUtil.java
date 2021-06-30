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
    public RocketMQService rocketMQService;

    @Autowired
    IRedisService redisService;
    
    private volatile Map<Object, Object> paramRulesMap;

    @PostConstruct
    public void init() {
        util = this;
    }
    
    public Map<Object, Object> getParamRuleCache() {
        if (paramRulesMap == null) {
            synchronized (ServiceUtil.class){
                paramRulesMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_RULEID);
                if (paramRulesMap == null) {
                    CacheUtil.initRuleIdRuleJsonsMap();
                    return redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_RULEID);
                }
            }
        }
        return paramRulesMap;
    }
    
}
