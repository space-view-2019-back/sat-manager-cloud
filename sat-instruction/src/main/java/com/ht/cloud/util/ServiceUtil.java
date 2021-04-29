package com.ht.cloud.util;

import javax.annotation.PostConstruct;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.ht.cloud.service.IBInstructionRuleService;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISTelemetryPlanInstructionLogService;
import com.ht.cloud.service.InstructionValidateService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.service.feign.InformationFeignService;

/**
 * 
 * @author WangHuan
 * @date 2021年4月28日
 */
@Component
public class ServiceUtil {

	/* 用于调用 @Autowired注入的参数 */
	public static ServiceUtil util;

	@Autowired
	public IRTelemetryPlanInstructionService rtelemetryPlanInstructionService;
	
	@Autowired
	public IBInstructionRuleService instructionRuleService;
	
	@Autowired
	public InstructionValidateService instructionValidateService;
	
	@Autowired
	public ISTelemetryPlanInstructionLogService instructionLogService;
	
	@Autowired
	public RocketMQService rocketMQService;
	
	@Autowired
	public  IBParamDataService paramDataService;
	
	@Autowired
	public IBParamService paramService;
	
	@Autowired
	public IRedisService redisService;
	
	@Autowired
	public InformationFeignService informationFeignService;
	
	@Autowired
	public IDEnumerateService enumerateService;

	@PostConstruct
	public void init() {
		util = this;
	}
}
