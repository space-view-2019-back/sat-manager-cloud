package com.ht.cloud.utils;

import java.util.HashMap;
import java.util.Map;

import javax.annotation.PostConstruct;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.ht.cloud.controller.ProviderController;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.entity.DEnumerate;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBProviderFrameConfigService;
import com.ht.cloud.service.IBProviderTcpService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IBTleService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISDingTalkLogService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.service.feign.SatHealthMonitorFeignService;
import com.ht.cloud.service.feign.SatTelemetryFeignService;
import com.ht.cloud.service.feign.SatUserFeignService;

import lombok.Data;

/**
 * @program: sat_manager
 * @description: 用于调用Service层工具类
 * @author: JiachengLai
 * @create: 2020-09-02
 **/
@Data
@Component
public class ServiceUtil {

    /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil util;

    @Autowired
    public IBTelemetryPlanService telemetryPlanService;

    @Autowired
    public IBSatelliteService satelliteService;

    @Autowired
    public IDEnumerateService enumerateService;

    @Autowired
    public ISDingTalkLogService dingTalkLogService;

    @Autowired
    public IRedisService redisService;

    @Autowired
    public IBProviderFrameConfigService providerFrameConfigService;
    
    @Autowired
    public IBProviderTcpService providerTcpService;
    
    @Autowired
    public IRTelemetryPlanInstructionService telemetryPlanInstructionService;

    @Autowired
    public IBTleService tleService;
    
    @Autowired
    public IBStationService stationService;

    /*===================MQ 服务调用==========================*/
    @Autowired
    public RocketMQService rocketMQService;

    /*===================open feign 服务调用==========================*/
    @Autowired
    public SatUserFeignService satUserFeignService;
    
    @Autowired
    public SatTelemetryFeignService satTelemetryFeignService;

    @Autowired
    public SatHealthMonitorFeignService satHealthMonitorFeignService;
    
    @Autowired
    public IBDataTransmissionTaskService dataTransmissionTaskService;
    
    @Autowired
    public ProviderController providerController;
    
    /**
     * 主要用于缓存TCP列表，做卫星离境检查
     */
    private Map<Long,BProviderTcp> tcpInfoMap = new HashMap<>();

    @PostConstruct
    public void init() {
        util = this;
    }
    
    public Boolean isTest() {
        DEnumerate demoEnum = enumerateService.getEntityByCache("IsTestMode");
        return "1".equals(demoEnum.getValue());
    }
}
