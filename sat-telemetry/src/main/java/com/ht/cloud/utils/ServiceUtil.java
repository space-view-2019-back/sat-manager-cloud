package com.ht.cloud.utils;

import com.ht.cloud.controller.ParamDataController;
import com.ht.cloud.service.*;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;

/**
 * @program: sat-manager-cloud
 * @description: 用于调用Service与数据缓存
 * @author: JiachengLai
 * @create: 2021-03-19
 **/

@Order(1)
@Component
public class ServiceUtil {
    /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil util;

    @Autowired
    public IRedisService redisService;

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
    private IBCurveService curveService;

    @Autowired
    private IBCurvePointService curvePointService;

    @Autowired
    private IBThermistorService thermistorService;

    @Autowired
    private IBTemperatureService temperatureService;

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

    public static IBSatelliteService getSatelliteService() {
        return ServiceUtil.util.satelliteService;
    }

    public static IBPackageService getPackageService() {
        return ServiceUtil.util.packageService;
    }

    public static IBParamService getParamService() {
        return ServiceUtil.util.paramService;
    }

    public static IBCurveService getCurveService() {
        return ServiceUtil.util.curveService;
    }

    public static IBCurvePointService getCurvePointService() {
        return ServiceUtil.util.curvePointService;
    }

    public static IBThermistorService getThermistorService() {
        return ServiceUtil.util.thermistorService;
    }

    public static IBTemperatureService getTemperatureService() {
        return ServiceUtil.util.temperatureService;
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
