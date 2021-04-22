package com.ht.cloud.utils;

import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.*;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;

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


	/* 用于调用 @Autowired注入的参数 */
	public static ServiceUtil serviceUtil;



	@PostConstruct
    public void init() {
		serviceUtil = this;
    }
}
