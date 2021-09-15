package com.ht.cloud.utils;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.service.IRedisService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.Map;

@Component
public class CacheUtil {
    @Autowired
    public IRedisService redisService;

    public static Map<Object, Object> paramMap;
    public static Map<Object, Object> logMap;

    /* 用于调用 @Autowired注入的参数 */
    public static CacheUtil cacheUtil;

    @PostConstruct
    public void init() {
        cacheUtil = this;
    }

    public static void initParamRuleMap() {
        paramMap = CacheUtil.cacheUtil.redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID);
        logMap = CacheUtil.cacheUtil.redisService.hGetAll(RedisGlobalConstant.HASH_SMC_LOG_LOGS_TYPEINFO);
    }
}
