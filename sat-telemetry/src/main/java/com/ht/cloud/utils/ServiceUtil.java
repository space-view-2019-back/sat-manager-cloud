package com.ht.cloud.utils;

import com.ht.cloud.controller.ParamDataController;
import com.ht.cloud.service.*;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;

/**
 * @program: sat-manager-cloud
 * @description: 用于调用Service与数据缓存
 * @author: JiachengLai
 * @create: 2021-03-19
 **/

@Component
public class ServiceUtil {
    /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil util;

    @Autowired
    public IRedisService redisService;

    @Autowired
    public ICustomRedisService customRedisService;

    @Autowired
    public RocketMQTemplate rocketMQTemplate;

    @Autowired
    public IRocketMQService rocketMQService;

    @Autowired
    public ITDBFrameDataService tdFrameDataService;

    @Autowired
    public IBTleService tleService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IBPackageService packageService;

    @Autowired
    private IBParamService paramService;

    @Autowired
    private IBCustomizedPackageService customizedPackageService;

    @Autowired
    private IBCustomizedParamService customizedParamService;

    @Autowired
    private ParamDataController paramDataController;

    private static boolean ready;

    @PostConstruct
    public void init() {
        util = this;
        ready = true;
    }

    public static void waitForInitialization() {
        while (!ready) {
            ThreadUtil.safeSleep(500);
        }
    }

    public static ICustomRedisService getCustomRedisService() {
        return ServiceUtil.util.customRedisService;
    }

    public static IBSatelliteService getSatelliteService() {
        return ServiceUtil.util.satelliteService;
    }

    public static IBPackageService getPackageService() {
        return ServiceUtil.util.packageService;
    }

    public static IBParamService getParamService() {
        return ServiceUtil.util.paramService;
    }

    public static IBCustomizedPackageService getCustomizedPackageService() {
        return ServiceUtil.util.customizedPackageService;
    }

    public static IBCustomizedParamService getCustomizedParamService() {
        return ServiceUtil.util.customizedParamService;
    }

    public static ParamDataController getParamDataController() {
        return ServiceUtil.util.paramDataController;
    }
}
