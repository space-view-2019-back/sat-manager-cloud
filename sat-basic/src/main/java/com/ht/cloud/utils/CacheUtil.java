package com.ht.cloud.utils;

import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.service.IRedisService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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

    /**
     * 缓存所有参数的rule，key-paramId value-bParamRuleJsons
     */
    public static void initParamIdRuleJsonsMap() {
        List<BParamRule> paramRules = ServiceUtil.serviceUtil.paramRuleService.lambdaQuery().eq(BParamRule::getStatus, true).list();
        List<Long> associatedIds = new ArrayList<>();
        for (BParamRule paramRule : paramRules) {
            String associateIds = paramRule.getAssociateRuleId();
            if (null != associateIds && !"".equals(associateIds)) {
                String[] associateId = associateIds.replaceAll(" ", "").split(",");
                for (String s : associateId) {
                    associatedIds.add(Long.valueOf(s));
                }
            }
        }
        //获取已被其他规则关联的规则,并去除
        if (CollectionUtil.isNotEmpty(associatedIds)) {
            List<BParamRule> associatedRules = ServiceUtil.serviceUtil.paramRuleService.lambdaQuery().in(BParamRule::getId, associatedIds).list();
            paramRules.removeAll(associatedRules);
        }
        Map<String, String> paramIdRulesJsonMap = new HashMap<>();
        Map<Long, List<BParamRule>> paramIdRulesMap = paramRules.stream().collect(Collectors.groupingBy(BParamRule::getParamId));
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
