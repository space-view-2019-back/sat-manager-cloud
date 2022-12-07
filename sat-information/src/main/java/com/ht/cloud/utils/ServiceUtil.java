package com.ht.cloud.utils;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.entity.DEnumerate;
import com.ht.cloud.service.*;
import com.ht.cloud.service.feign.SatBasicFeignService;
import com.ht.cloud.service.feign.SatHealthMonitorFeignService;
import com.ht.cloud.service.feign.SatInstructionFeignService;
import com.ht.cloud.service.feign.SatTelemetryFeignService;
import com.ht.cloud.thread.TelemetryDataThread;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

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
    public static ServiceUtil instance;

    @Autowired
    private IBTelemetryPlanService telemetryPlanService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IDEnumerateService enumerateService;

    @Autowired
    private ISDingTalkLogService dingTalkLogService;

    @Autowired
    private IRedisService redisService;

    @Autowired
    private IBProviderFrameConfigService providerFrameConfigService;

    @Autowired
    private IBProviderTcpService providerTcpService;

    @Autowired
    private IRTelemetryPlanInstructionService telemetryPlanInstructionService;

    @Autowired
    private IBStationService stationService;

    @Autowired
    private IBSecretkeyService secretkeyService;

    /*===================MQ 服务调用==========================*/
    @Autowired
    private RocketMQService rocketMQService;

    /*===================open feign 服务调用==========================*/
    @Autowired
    private SatBasicFeignService satBasicFeignService;

    @Autowired
    private SatInstructionFeignService satInstructionFeignService;

    @Autowired
    private SatTelemetryFeignService satTelemetryFeignService;

    @Autowired
    private SatHealthMonitorFeignService satHealthMonitorFeignService;

    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;

    /**
     * 主要用于缓存TCP列表，做卫星离境检查
     */
    private Map<String, BProviderTcp> tcpInfoMap = new HashMap<>();


    private Long dataReceiveDelay;

    /**
     * 卫星遥测线程缓存
     */
    private Map<String, TelemetryDataThread> telemetryThreadCache = new HashMap<>();

    private AtomicLong dataTransCount = new AtomicLong(0);

    @PostConstruct
    public void init() {
        instance = this;
    }

    public Boolean isTest() {
        DEnumerate demoEnum = enumerateService.getEntityByCache("IsTestMode");
        return "1".equals(demoEnum.getValue());
    }

    public void initDataReceiveDelay() {
        DEnumerate enumCfg = enumerateService.getEntityByCache("DATA_RECEIVE_DELAY");
        this.dataReceiveDelay = ObjectUtil.isNotEmpty(enumCfg)?Long.valueOf(enumCfg.getValue()):5L;
    }

}
