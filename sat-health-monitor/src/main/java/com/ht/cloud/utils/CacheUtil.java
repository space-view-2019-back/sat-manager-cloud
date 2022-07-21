package com.ht.cloud.utils;

import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BCustomizedParam;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamRule;

import java.util.ArrayList;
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
        ServiceUtil.util.redisService.del(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_BSATELLITE);
        ServiceUtil.util.redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_BSATELLITE, satelliteIdBSatelliteMap);
    }

    /**
     * 缓存所有参数的rule，key-paramId value-bParamRuleJsons
     */
    public static void initParamIdRuleJsonsMap() {
        List<BParamRule> paramRules = ServiceUtil.util.paramRuleService.lambdaQuery().eq(BParamRule::getStatus, true).list();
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
            List<BParamRule> associatedRules = ServiceUtil.util.paramRuleService.lambdaQuery().in(BParamRule::getId, associatedIds).list();
            paramRules.removeAll(associatedRules);
        }

        Map<String, String> paramIdRulesJsonMap = new HashMap<>();
        Map<Long, List<BParamRule>> paramIdRulesMap = paramRules.stream().collect(Collectors.groupingBy(BParamRule::getParamId));
        paramIdRulesMap.forEach((key, value) -> {
            paramIdRulesJsonMap.put(String.valueOf(key), JacksonUtil.toJsonString(value));
        });
        ServiceUtil.util.redisService.del(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID);
        ServiceUtil.util.redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID, paramIdRulesJsonMap);
    }

    /**
     * 缓存所有参数的rule，key-ruleId value-bParamRuleJsons
     */
    public static void initRuleIdRuleJsonsMap() {
        Map<String, String> paramIdRulesJsonMap = new HashMap<>();
        ServiceUtil.util.paramRuleService.lambdaQuery().eq(BParamRule::getStatus, true).list().stream().forEach((rule) -> {
            paramIdRulesJsonMap.put(String.valueOf(rule.getId()), JacksonUtil.toJsonString(rule));
        });
        ServiceUtil.util.redisService.del(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_RULEID);
        ServiceUtil.util.redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_RULEID, paramIdRulesJsonMap);
    }

    /**
     * 缓存所有参数信息和自定义参数信息
     * ,key-paramId value-paramJson
     */
    public static void initParamIdParamJsonMap() {
        Map<String, String> paramIdParamJsonMap = ServiceUtil.util.paramService.list()
                .stream().collect(Collectors.toMap(e -> e.getId().toString(), JacksonUtil::toJsonString));
        ServiceUtil.util.redisService.del(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID);
        ServiceUtil.util.redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID, paramIdParamJsonMap);
        ServiceUtil.util.customizedParamService.list().forEach(item->{
            paramIdParamJsonMap.put(item.getId().toString(),JacksonUtil.toJsonString(BParam.convertBCustomizedParam(item)));
        });
    }
}
