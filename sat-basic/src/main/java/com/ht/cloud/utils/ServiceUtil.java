package com.ht.cloud.utils;

import com.ht.cloud.model.bo.SatelliteKeyGroup;
import com.ht.cloud.service.*;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

/**
 * @program: sat_manager
 * @description: 用于调用Service层工具类
 * @author: JiachengLai
 * @create: 2020-09-02
 **/
@Component
public class ServiceUtil {

    /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil util;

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
    private IBParamRuleService paramRuleService;

    @Setter
    private Map<Long, Map<Integer, String>> paramDescMap;

    private static CountDownLatch initCountDownLatch = new CountDownLatch(1);

    @PostConstruct
    public void init() {
        util = this;
        initTempPath();
        initCountDownLatch.countDown();
        CacheService.checkReady();
    }

    private static void checkReady() {
        ThreadUtil.safeAwait(initCountDownLatch);
    }

    @Getter
    public String tempPath = "";

    @Getter
    public String aitRedirectUrl = "";

    private void initTempPath() {
        try {
            File tempFile = File.createTempFile("test", ".dat");
            tempPath = tempFile.getParent() + File.separator;
            tempFile.deleteOnExit();
        } catch (Exception e) {
        }
    }


    public String getAitRedirectUrl() {
        if (StrUtil.isEmpty(aitRedirectUrl)) {
            aitRedirectUrl = enumerateService.getValue("AIT_REDIRECT_URL");
        }
        return aitRedirectUrl;
    }

    public List<SatelliteKeyGroup> getKeyGroups(List<String> checkIds) {
        List<SatelliteKeyGroup> retList = new ArrayList<>();
        checkIds.forEach(item -> {
            retList.add(SatelliteKeyGroup.makeGroup(item));
        });
        return retList;
    }

    public static IBSatelliteService getSatelliteService() {
        checkReady();
        return ServiceUtil.util.satelliteService;
    }

    public static IBParamRuleService getParamRuleService() {
        return ServiceUtil.util.paramRuleService;
    }
}
