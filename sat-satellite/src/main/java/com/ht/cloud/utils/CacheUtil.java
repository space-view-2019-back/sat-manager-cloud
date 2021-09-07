package com.ht.cloud.utils;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParamRule;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class CacheUtil {

    /**
     * 缓存所有参数的rule，key-paramId value-bParamRuleJsons
     */
    public static void initParamIdRuleJsonsMap() {
        Map<Long, List<BParamRule>> paramIdRulesMap = ServiceUtil.serviceUtil.paramRuleService.lambdaQuery()
                .eq(BParamRule::getStatus, true).list()
                .stream().collect(Collectors.groupingBy(BParamRule::getParamId));
        Map<String, String> paramIdRulesJsonMap = new HashMap<>();
        paramIdRulesMap.forEach((key, value) -> {
            paramIdRulesJsonMap.put(String.valueOf(key), JacksonUtil.toJsonString(value));
        });
        ServiceUtil.serviceUtil.redisService.del(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID);
        ServiceUtil.serviceUtil.redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID, paramIdRulesJsonMap);
    }


    /**
     * 缓存所有参数的rule，key-ruleId value-bParamRuleJsons
     */
    public static void initRuleIdRuleJsonsMap() {
        Map<String, String> paramIdRulesJsonMap = new HashMap<>();
        ServiceUtil.serviceUtil.paramRuleService.lambdaQuery().eq(BParamRule::getStatus, true).list().stream().forEach((rule) -> {
            paramIdRulesJsonMap.put(String.valueOf(rule.getId()), JacksonUtil.toJsonString(rule));
        });
        ServiceUtil.serviceUtil.redisService.del(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_RULEID);
        ServiceUtil.serviceUtil.redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_RULEID, paramIdRulesJsonMap);
    }
}
