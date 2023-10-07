package com.ht.cloud.utils;

import com.ht.cloud.controller.ParamDataController;
import com.ht.cloud.service.*;
import com.ht.cloud.service.feign.SatBasicFeignService;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.concurrent.CountDownLatch;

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
    private IRocketMQService rocketMQService;

    @Autowired
    private IBTleService tleService;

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

    @Autowired
    private IBParamRuleService paramRuleService;

    @Autowired
    private IDEnumerateService enumerateService;

    @Autowired
    private IRedisService redisService;

    @Autowired
    private IRUserMessageService userMessageService;

    @Autowired
    private IRUserSubscribeMessageService userSubscribeMessageService;

    @Autowired
    private SatBasicFeignService satBasicFeignService;

    private static CountDownLatch initCountDownLatch = new CountDownLatch(1);

    @PostConstruct
    private void init() {
        util = this;
        initCountDownLatch.countDown();
        System.out.println("========ServiceUtil初始化完毕...==========");
        CacheService.checkReady();
    }

    private static void checkReady() {
        ThreadUtil.safeAwait(initCountDownLatch);
    }

    public static IRocketMQService getRocketMQService() {
        checkReady();
        return ServiceUtil.util.rocketMQService;
    }

    public static IBTleService getTleService() {
        checkReady();
        return ServiceUtil.util.tleService;
    }

    public static IBSatelliteService getSatelliteService() {
        checkReady();
        return ServiceUtil.util.satelliteService;
    }

    public static IBPackageService getPackageService() {
        checkReady();
        return ServiceUtil.util.packageService;
    }

    public static IBParamService getParamService() {
        checkReady();
        return ServiceUtil.util.paramService;
    }

    public static IBCurveService getCurveService() {
        checkReady();
        return ServiceUtil.util.curveService;
    }

    public static IBCurvePointService getCurvePointService() {
        checkReady();
        return ServiceUtil.util.curvePointService;
    }

    public static IBThermistorService getThermistorService() {
        checkReady();
        return ServiceUtil.util.thermistorService;
    }

    public static IBTemperatureService getTemperatureService() {
        checkReady();
        return ServiceUtil.util.temperatureService;
    }

    public static IBCustomizedPackageService getCustomizedPackageService() {
        checkReady();
        return ServiceUtil.util.customizedPackageService;
    }

    public static IBCustomizedParamService getCustomizedParamService() {
        checkReady();
        return ServiceUtil.util.customizedParamService;
    }

    public static ParamDataController getParamDataController() {
        checkReady();
        return ServiceUtil.util.paramDataController;
    }

    public static IBParamRuleService getParamRuleService() {
        checkReady();
        return ServiceUtil.util.paramRuleService;
    }

    public static IDEnumerateService getEnumerateService() {
        checkReady();
        return ServiceUtil.util.enumerateService;
    }

    public static IRedisService getRedisService() {
        checkReady();
        return ServiceUtil.util.redisService;
    }

    public static IRUserMessageService getUserMessageService() {
        checkReady();
        return ServiceUtil.util.userMessageService;
    }

    public static IRUserSubscribeMessageService getUserSubscribeMessageService() {
        checkReady();
        return ServiceUtil.util.userSubscribeMessageService;
    }

    public static SatBasicFeignService getSatBasicFeignService() {
        checkReady();
        return ServiceUtil.util.satBasicFeignService;
    }
}
