package com.ht.cloud.utils;

import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.bo.SatelliteKeyGroup;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.service.*;
import lombok.Getter;
import lombok.Setter;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * @program: sat_manager
 * @description: 用于调用Service层工具类
 * @author: JiachengLai
 * @create: 2020-09-02
 **/
@Component
@Getter
public class ServiceUtil {

    /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil serviceUtil;

    @Autowired
    public IBSatelliteService satelliteService;

    @Autowired
    public IRedisService redisService;

    @Autowired
    public IBParamService paramService;

    @Autowired
    public RocketMQService rocketMQService;

    @Autowired
    public RocketMQTemplate rocketMQTemplate;

    @Autowired
    public IBTelemetryPlanService telemetryPlanService;

    @Autowired
    public IRTelemetryPlanInstructionService planInstructionService;

    @Autowired
    public ISTelemetryPlanInstructionLogService instructionLogService;

    @Autowired
    public IDEnumerateService enumerateService;

    @Autowired
    public ISDingTalkLogService dingTalkLogService;

    @Autowired
    public IBPackageService packageService;

    @Autowired
    public IBDingTalkRobotService dingTalkRobotService;

    @Autowired
    public IBTleService tleService;

    @Autowired
    public IBParamRuleService paramRuleService;

    private volatile Map<Object, Object> paramRuleEtyMap;

    private volatile Map<Object, Object> paramRulesMap;

    @Setter
    private  Map<Long,  Map<Integer, String>> paramDescMap;

    @PostConstruct
    public void init() {
        serviceUtil = this;
        initTempPath();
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

    public String tempPath = "";

    public String aitRedirectUrl = "";

    private void initTempPath() {
        try {
            File tempFile = File.createTempFile("test", ".dat");
            tempPath= tempFile.getParent()+File.separator;
            tempFile.deleteOnExit();
        }catch (Exception e) {
        }
    }


    public String getAitRedirectUrl() {
        if(StrUtil.isEmpty(aitRedirectUrl)){
            aitRedirectUrl =  enumerateService.getValue("AIT_REDIRECT_URL");
        }
        return aitRedirectUrl;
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

    public List<SatelliteKeyGroup> getKeyGroups(List<String> checkIds){
        List<SatelliteKeyGroup> retList = new ArrayList<>();
        checkIds.forEach(item->{
            retList.add(SatelliteKeyGroup.makeGroup(item));
        });
        return  retList;
    }
}
