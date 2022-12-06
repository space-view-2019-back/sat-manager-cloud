package com.ht.cloud.service.impl;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BWatchRule;
import com.ht.cloud.dao.mapper.BWatchRuleMapper;
import com.ht.cloud.enums.WatchTypeEnum;
import com.ht.cloud.service.IBWatchRuleService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.RegexUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-10-25
 */
@Slf4j
@Service
public class BWatchRuleServiceImpl extends ServiceImpl<BWatchRuleMapper, BWatchRule> implements IBWatchRuleService {

    @Autowired
    private IRedisService redisService;

    @Override
    public void initParamWatchRule() {
        log.info("开始初始化参数规则");
        Map<String, List<BWatchRule>> watchRuleMap = new HashMap<>();
        lambdaQuery().eq(BWatchRule::getType, WatchTypeEnum.TELEMETRY_PARAM)
                .list().stream().collect(Collectors.groupingBy(BWatchRule::getSatelliteId))
                .forEach((satId,watchRuleList)->{
                    watchRuleList.forEach(watchRule -> {
                        RegexUtil.getSnowflakeIds(watchRule.getFormula()).forEach(item->{
                            List<BWatchRule>  ruleList = watchRuleMap.getOrDefault(item,new ArrayList<>());
                            ruleList.add(watchRule);
                            watchRuleMap.put(item,ruleList);
                        });
                    });
        });
        Map<String,String>  transMap = new HashMap<>();
        watchRuleMap.forEach((key, val)->{
            transMap.put(key, JacksonUtil.toJsonString(val));
        });
        log.info("参数规则初始化完成");
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTH_MONITOR_WATCH_RULE,transMap);
    }

}
