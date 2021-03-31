package com.ht.info.utils;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;

import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.ht.cloud.service.IRedisService;
import com.ht.info.service.IBInstructionFormatService;
import com.ht.info.service.IBInstructionRuleService;
import com.ht.info.service.IBPackageService;
import com.ht.info.service.IBParamDataService;
import com.ht.info.service.IBParamService;
import com.ht.info.service.IBSatelliteService;
import com.ht.info.service.IBTelemetryPlanService;
import com.ht.info.service.IBTleService;
import com.ht.info.service.IDEnumerateService;
import com.ht.info.service.IRSatelliteInstructionService;
import com.ht.info.service.IRTelemetryPlanInstructionService;
import com.ht.info.service.ISDingTalkLogService;
import com.ht.info.service.ISDingTalkRobotService;
import com.ht.info.service.ISTelemetryPlanInstructionLogService;

/**
 * @program: sat_manager
 * @description: 用于调用Service层工具类
 * @author: JiachengLai
 * @create: 2020-09-02
 **/
@Component
public class ServiceUtil {
	
	 /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil util;
    
	@Autowired
    public IBTelemetryPlanService telemetryPlanService;
	
	@Autowired
    public IRTelemetryPlanInstructionService planInstructionService;

	@Autowired
    public ISTelemetryPlanInstructionLogService instructionLogService;

	@Autowired
	public IBSatelliteService satelliteService;
	
	@Autowired
    public IDEnumerateService enumerateService;
	
	@Autowired
	public ISDingTalkLogService dingTalkLogService;
	
	@Autowired
    public IBPackageService packageService;
	
//	@Autowired
//    public ISDingTalkRobotService dingTalkRobotService;
	
	@Autowired 
	public IBInstructionFormatService instructionFormatService;
	
	@Autowired 
	public IBInstructionRuleService instructionRuleService;
	
	@Autowired 
	public IRSatelliteInstructionService satelliteInstructionService;
	
	@Autowired
	public IRedisService redisService;
	
	@Autowired
	public IBParamService paramService;
	
	@Autowired
	public IBParamDataService paramDataService;
	
	@Autowired
	public IBTleService tleService;
	
	@Autowired
	public RocketMQTemplate rocketMQTemplate;
	
    @PostConstruct
    public void init() {
    	util = this;
    }
}
