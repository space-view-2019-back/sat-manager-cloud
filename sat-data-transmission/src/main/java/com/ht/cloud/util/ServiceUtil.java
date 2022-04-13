package com.ht.cloud.util;


import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.annotation.PostConstruct;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.ht.cloud.controller.DataTransmissionController;
import com.ht.cloud.service.IBDataTransmissionFrameConfigService;
import com.ht.cloud.service.IBDataTransmissionFrameLogService;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBProviderTcpService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBTaskDataService;
import com.ht.cloud.service.IDCustomizedEnumerate23Service;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.service.feign.SatImageProcessorService;
import com.ht.cloud.service.feign.SatInformationService;
import com.ht.cloud.service.feign.SatTelemetryFeignService;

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
    public IBDataTransmissionTaskService dataTransmissionTaskService;

    @Autowired
    public IDCustomizedEnumerate23Service customizedEnumerate23Service;

    @Autowired
    public IBProviderTcpService providerTcpService;

    @Autowired
    public IDEnumerateService enumerateService;
    
    @Autowired
    public IBSatelliteService satelliteService;

    @Autowired
    public IBDataTransmissionFrameLogService dataTransmissionFrameLogService;

    @Autowired
    public IBDataTransmissionFrameConfigService dataTransmissionFrameConfigService;
    
    @Autowired
    public DataTransmissionController dataTransmissionController;
    
    @Autowired
    public  SatInformationService satInformationService;
    
    @Autowired
    public SatImageProcessorService satImageProcessorServices;
    
    @Autowired
    public IBTaskDataService taskDataService;
    
    @Autowired
    public RocketMQService rocketMQService;
    
    public  ExecutorService newSingleThreadPool = Executors.newSingleThreadExecutor();
    

    @PostConstruct
    public void init() {
        serviceUtil = this;
    }

    public static IRedisService getRedisService() {
        return ServiceUtil.serviceUtil.redisService;
    }
    
    public static String getRootPath() {
        return  File.separator+"sat_data"+ File.separator;
    }
    
}
