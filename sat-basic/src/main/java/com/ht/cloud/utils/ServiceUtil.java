package com.ht.cloud.utils;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.model.entity.BProviderServiceNotify;
import com.ht.cloud.model.enums.hy.HuanYuApiEnum;
import com.ht.cloud.service.*;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.HashMap;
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

    @Getter
    private Map<Long, Map<Integer, String>> paramDescMap = new HashMap<>();

    private static CountDownLatch initCountDownLatch = new CountDownLatch(1);

    @Autowired
    public IBProviderServiceNotifyService providerServiceNotifyService;
    @Getter
    private BProviderServiceNotify planStationHyAppNotify;
    @Getter
    private BProviderServiceNotify stationListHySyncNotify;

    @PostConstruct
    public void init() {
        util = this;
        initTempPath();
        initNotifyService();
        initCountDownLatch.countDown();
    }

    private void initNotifyService() {
        planStationHyAppNotify = providerServiceNotifyService.lambdaQuery().eq(com.ht.cloud.model.entity.BProviderServiceNotify::getProviderId, 3L)
                .eq(BProviderServiceNotify::getFunCode, HuanYuApiEnum.PLAN_STATION_HY_APP.getFunCode()).one();
        if (ObjectUtil.isNull(planStationHyAppNotify)) {
            throw new RuntimeException("【寰宇地面站计划资源申请】配置异常");
        }
        stationListHySyncNotify = providerServiceNotifyService.lambdaQuery().eq(com.ht.cloud.model.entity.BProviderServiceNotify::getProviderId, 3L)
                .eq(BProviderServiceNotify::getFunCode, HuanYuApiEnum.STATION_LIST_HY_SYNC.getFunCode()).one();
        if (ObjectUtil.isNull(stationListHySyncNotify)) {
            throw new RuntimeException("【寰宇地面站列表同步】配置异常");
        }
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


    public static IBSatelliteService getSatelliteService() {
        checkReady();
        return ServiceUtil.util.satelliteService;
    }

    public static IBParamRuleService getParamRuleService() {
        return ServiceUtil.util.paramRuleService;
    }
}
