package com.ht.cloud.utils;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamRule;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description: Redis数据缓存工具类
 * @author: JiachengLai
 * @create: 2021-06-08
 **/

public class CacheUtil {
    /**
     * 缓存b_satellite表中的所有数据,field-satelliteId value-bSatellite对象Json
     */
    public static void initSatelliteIdSatelliteJsonMap() {
        Map<String, String> satelliteIdBSatelliteMap = ServiceUtil.util.satelliteService.list()
                .stream().collect(Collectors.toMap(e -> e.getId().toString(), JacksonUtil::toJsonString));
        ServiceUtil.util.redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_BSATELLITE, satelliteIdBSatelliteMap);
    }

    /**
     * 缓存所有参数的rule，key-paramId value-bParamRuleJsons
     */
    public static void initParamIdRuleJsonsMap() {
        Map<Long, List<BParamRule>> paramIdRulesMap = ServiceUtil.util.paramRuleService.list()
                .stream().collect(Collectors.groupingBy(BParamRule::getParamId));
        Map<String, String> paramIdRulesJsonMap = new HashMap<>();
        paramIdRulesMap.forEach((key, value) -> {
            paramIdRulesJsonMap.put(String.valueOf(key), JacksonUtil.toJsonString(value));
        });
        ServiceUtil.util.redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID, paramIdRulesJsonMap);
    }

    /**
     * 缓存所有参数信息,key-paramId value-paramJson
     */
    public static void initParamIdParamJsonMap() {
        Map<String, String> paramIdParamJsonMap = ServiceUtil.util.paramService.list()
                .stream().collect(Collectors.toMap(e -> e.getId().toString(), JacksonUtil::toJsonString));
        ServiceUtil.util.redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID, paramIdParamJsonMap);
    }
}
