package com.ht.cloud.utils;

import com.ht.cloud.controller.DataTransmissionController;
import com.ht.cloud.service.*;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;

/**
 * @program: sat-manager-cloud
 * @description: 用于调用Service与数据缓存
 * @author: JiachengLai
 * @create: 2021-07-14
 **/

@Component
public class ServiceUtil {
    /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil serviceUtil;

    @Autowired
    public IRedisService redisService;

    @Autowired
    public RocketMQTemplate rocketMQTemplate;

    @Autowired
    public IBDataTransmissionTaskService dataTransmissionTaskService;

    @Autowired
    public IBDataTransmissionFrameLogService dataTransmissionFrameLogService;

    @Autowired
    public IBStationService stationService;

    @Autowired
    public IDCustomizedEnumerate23Service customizedEnumerate23Service;

    @Autowired
    public IBProviderTcpService providerTcpService;

    @Autowired
    public IDEnumerateService enumerateService;

    @Autowired
    public IBSatelliteService satelliteService;

    @Autowired
    public DataTransmissionController dataTransmissionController;

    @Autowired
    public IBDataTransmissionFrameConfigService dataTransmissionFrameConfigService;

    @Autowired
    public IBProviderService providerService;

    @Autowired
    public IGateWayService gateWayService;

    @PostConstruct
    public void init() {
        serviceUtil = this;
    }

    public static IRedisService getRedisService() {
        return ServiceUtil.serviceUtil.redisService;
    }
}
