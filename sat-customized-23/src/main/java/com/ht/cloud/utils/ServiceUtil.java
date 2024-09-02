package com.ht.cloud.utils;

import com.ht.cloud.controller.DataTransmissionController;
import com.ht.cloud.service.*;
import com.ht.cloud.service.fign.SatAisMonitorService;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * @program: sat-manager-cloud
 * @description: 用于调用Service与数据缓存
 * @author: JiachengLai
 * @create: 2021-07-14
 **/

@Component
@Getter
@Slf4j
public class ServiceUtil {
    /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil serviceUtil;

    @Autowired
    public IRedisService redisService;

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
    public IBFtpConfigService ftpConfigService;

    @Autowired
    public DataTransmissionController dataTransmissionController;

    @Autowired
    public IBDataTransmissionFrameConfigService dataTransmissionFrameConfigService;

    @Autowired
    public IBProviderService providerService;

    @Autowired
    public IGateWayService gateWayService;

    @Autowired
    public IBTaskDataService taskDataService;

    @Autowired
    public ISServiceLogService serviceLogService;

    @Autowired
    public RocketMQService rocketMQService;

    @Autowired
    private IBFileHistoryService fileHistoryService;

    @Autowired
    private SatAisMonitorService satAisMonitorService;

    @PostConstruct
    public void init() {
        serviceUtil = this;
        enumerateService.getSatelliteList().forEach(item -> {
            newSingleThreadPoolMap.put(item.getId(), Executors.newSingleThreadExecutor());
        });
        log.info("valid satAisMonitor=>{}", satAisMonitorService.validTcp());
    }

    public static IRedisService getRedisService() {
        return ServiceUtil.serviceUtil.redisService;
    }

    public Map<Long, ExecutorService> newSingleThreadPoolMap = new HashMap<>();

}
