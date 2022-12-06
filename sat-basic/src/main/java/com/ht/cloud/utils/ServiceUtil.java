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

    private volatile Map<Object, Object> paramRuleEtyMap;

    @PostConstruct
    public void init() {
        serviceUtil = this;
    }

}
