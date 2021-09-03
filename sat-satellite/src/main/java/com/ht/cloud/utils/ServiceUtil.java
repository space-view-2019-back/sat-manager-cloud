package com.ht.cloud.utils;

import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.service.*;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.Map;

/**
 * @program: sat_manager
 * @description: 用于调用Service层工具类
 * @author: JiachengLai
 * @create: 2020-09-02
 **/
@Component
public class ServiceUtil {

//    /* 用于调用 @Autowired注入的参数 */
//    public static ServiceUtil util;

    @Autowired
    public IBTelemetryPlanService telemetryPlanService;

    @Autowired
    public IRTelemetryPlanInstructionService planInstructionService;

    @Autowired
    public ISTelemetryPlanInstructionLogService instructionLogService;

    @Autowired
    public IBSatelliteService satelliteService;

    @Autowired
    public IDEnumerateService enumerateService;

    @Autowired
    public ISDingTalkLogService dingTalkLogService;

    @Autowired
    public IBPackageService packageService;

    @Autowired
    public IBDingTalkRobotService dingTalkRobotService;



    @Autowired
    public IRedisService redisService;

    @Autowired
    public IBParamService paramService;

    @Autowired
    public IBParamDataService paramDataService;

    @Autowired
    public IBTleService tleService;

    @Autowired
    public RocketMQTemplate rocketMQTemplate;
    @Autowired
    public IBParamRuleService paramRuleService;

    private volatile Map<Object, Object> paramRuleEtyMap;

    private volatile Map<Object, Object> paramRulesMap;


    /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil serviceUtil;


    @PostConstruct
    public void init() {
        serviceUtil = this;
    }

    public void resetParamRuleEtyCache() {
        CacheUtil.initRuleIdRuleJsonsMap();
        resetParamRuleEtyCache2();
    }

    public void resetParamRuleEtyCache2() {
        paramRuleEtyMap = null;
        getParamRuleEtyCache();
    }

    public void resetParamRulesCache() {
        CacheUtil.initParamIdRuleJsonsMap();
        resetParamRulesCache2();
    }

    public void resetParamRulesCache2() {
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
            this.paramRulesMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID);
            if (CollectionUtil.isEmpty(this.paramRulesMap)) {
                CacheUtil.initParamIdRuleJsonsMap();
                this.paramRulesMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID);
            }
        }
        return paramRulesMap;
    }

    public Map<Object, Object> getParamRuleEtyCache() {
        if (CollectionUtil.isEmpty(paramRuleEtyMap)) {
            synchronized (ServiceUtil.class) {
                paramRuleEtyMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_RULEID);
                if (CollectionUtil.isEmpty(paramRuleEtyMap)) {
                    CacheUtil.initRuleIdRuleJsonsMap();
                    return redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_RULEID);
                }
            }
        }
        return paramRuleEtyMap;
    }
}
