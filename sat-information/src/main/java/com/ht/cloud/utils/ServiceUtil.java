package com.ht.cloud.utils;

import javax.annotation.PostConstruct;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.ht.cloud.service.IBInstructionFormatService;
import com.ht.cloud.service.IBPackageService;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IBTleService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.IRSatelliteInstructionService;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISDingTalkLogService;
import com.ht.cloud.service.ISTelemetryPlanInstructionLogService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.service.feign.SatHealthMonitorFeignService;
import com.ht.cloud.service.feign.SatUserFeignService;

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
	public RocketMQService rocketMQService;
	
	@Autowired
	public SatUserFeignService satUserFeignService;
	
	@Autowired
	public SatHealthMonitorFeignService satHealthMonitorFeignService;
	
	@PostConstruct
	public void init() {
		util = this;
	}
}
