package com.ht.cloud.utils;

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
    public static ServiceUtil serviceUtil;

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

    public static Boolean ready = false;

    @PostConstruct
    public void init() {
        serviceUtil = this;
        ready = true;
    }

    public static ICustomRedisService getCustomRedisService() {
        return ServiceUtil.serviceUtil.customRedisService;
    }

    public static IBSatelliteService getSatelliteService() {
        return ServiceUtil.serviceUtil.satelliteService;
    }

    public static IBPackageService getPackageService() {
        return ServiceUtil.serviceUtil.packageService;
    }

    public static IBParamService getParamService() {
        return ServiceUtil.serviceUtil.paramService;
    }
}
