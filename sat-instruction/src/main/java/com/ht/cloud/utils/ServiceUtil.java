package com.ht.cloud.utils;

import java.util.Map;

import javax.annotation.PostConstruct;

import com.ht.cloud.entity.SUser;
import lombok.Getter;
import lombok.Setter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.service.IBBlockCategoryService;
import com.ht.cloud.service.IBDataBlockTypeDetailService;
import com.ht.cloud.service.IBDataBlockTypeService;
import com.ht.cloud.service.IBInstructionBlockCategoryDetailService;
import com.ht.cloud.service.IBInstructionRuleService;
import com.ht.cloud.service.IBInstructionService;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IBProviderServiceNotifyService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.IRDataBlockInstructionCategoryTypeService;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.service.IRTemplateBlockCategoryService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISTelemetryPlanInstructionLogService;
import com.ht.cloud.service.ISTelemetryPlanQueueLogService;
import com.ht.cloud.service.InstructionValidateService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.service.feign.InformationFeignService;

/**
 * @author WangHuan
 * @date 2021年4月28日
 */
@Component
public class ServiceUtil {

    /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil util;

    @Autowired
    public RocketMQService rocketMQService;

    @Autowired
    public IRedisService redisService;
    
    @Autowired
    public IBStationService stationService;

    @Autowired
    public IRTelemetryPlanInstructionService telemetryPlanInstructionService;

    @Autowired
    public IBInstructionRuleService instructionRuleService;
    
    @Autowired
    public IBProviderServiceNotifyService providerServiceNotifyService;

    @Autowired
    public InstructionValidateService instructionValidateService;

    @Autowired
    public ISTelemetryPlanInstructionLogService instructionLogService;
    
    @Autowired
    public IBTelemetryPlanService telemetryPlanService;

    @Autowired
    public IBParamService paramService;

    @Autowired
    public InformationFeignService informationFeignService;

    @Autowired
    public IDEnumerateService enumerateService;

    @Autowired
    public IBSatelliteService satelliteService;

    @Autowired
    public IBInstructionService instructionService;

    @Autowired
    public ISTelemetryPlanQueueLogService telemetryPlanQueueLogService;

    @Autowired
    public IRTemplateBlockCategoryService templateBlockCategoryService;

    @Autowired
    public IBInstructionBlockCategoryDetailService instructionBlockCategoryDetailService;

    @Autowired
    public IBBlockCategoryService blockCategoryService;

    @Autowired
    public IRDataBlockInstructionCategoryTypeService dataBlockInstructionCategoryTypeService;

    @Autowired
    public IBDataBlockTypeService dataBlockTypeService;

    @Autowired
    public IBDataBlockTypeDetailService dataBlockTypeDetailService;

    /**
     * 参数MAP
     */
    private volatile Map<Object, Object> paramMap = null;

    @Setter
    @Getter
    public volatile SUser systemUser = null;

    @PostConstruct
    public void init() {
        util = this;
    }

    public Map<Object, Object> getParamCache() {
        if (paramMap == null) {
            synchronized (ServiceUtil.class) {
                paramMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID);
                if (paramMap == null) {
                    return redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID);
                }
            }
        }
        return paramMap;
    }

}
