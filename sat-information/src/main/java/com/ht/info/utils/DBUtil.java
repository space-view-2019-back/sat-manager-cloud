package com.ht.info.utils;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import com.ht.info.service.IBPackageService;
import com.ht.info.service.IBSatelliteService;
import com.ht.info.service.IBTelemetryPlanService;
import com.ht.info.service.IDEnumerateService;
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
public class DBUtil {
	
	 /* 用于调用 @Autowired注入的参数 */
    public static DBUtil dBUtil;
    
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
	
	@Autowired
    public ISDingTalkRobotService dingTalkRobotService;
	
	@Resource
	public RedisTemplate<String, Object> redisTemplate;
	
    @PostConstruct
    public void init() {
        dBUtil = this;
    }
}
