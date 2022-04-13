package com.ht.cloud.util;

import com.ht.cloud.service.*;
import com.ht.cloud.service.feign.SatTelemetryFeignService;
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
    public SatTelemetryFeignService satTelemetryFeignService;

    @Autowired
    public IBSatelliteService satelliteService;

    @Autowired
    public IBDataTransmissionTaskService dataTransmissionTaskService;

    @Autowired
    public IDCustomizedEnumerate23Service customizedEnumerate23Service;

    @Autowired
    public IBProviderTcpService providerTcpService;

    @Autowired
    public IDEnumerateService enumerateService;

    @Autowired
    public IBDataTransmissionFrameLogService dataTransmissionFrameLogService;

    @Autowired
    public IBDataTransmissionFrameConfigService dataTransmissionFrameConfigService;

    @PostConstruct
    public void init() {
        serviceUtil = this;
    }

    public static IRedisService getRedisService() {
        return ServiceUtil.serviceUtil.redisService;
    }
}
