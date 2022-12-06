package com.ht.cloud.utils;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BWatchRule;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.WatchTypeEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.service.feign.InformationFeignService;
import com.ht.cloud.service.feign.SatHealthMonitorFeignService;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;

/**
 * @author WangHuan
 * @date 2021年4月28日
 */
@Slf4j
@Getter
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

    @Autowired
    public IBWatchRuleService watchRuleService;

    @Autowired
    public SatHealthMonitorFeignService healthMonitorFeignService;

    @Setter
    @Getter
    public volatile SUser systemUser = null;


    @PostConstruct
    public void init() {
        util = this;
    }

    public BParam getParamInfo(Long paramId) {
        String redisKey = RedisGlobalConstant.HASH_SMC_INSTRUCTION_PARAM;
        Object redisObj = redisService.hGet(redisKey, String.valueOf(paramId));
        if (ObjectUtil.isNotEmpty(redisObj)) {
            return JacksonUtil.parseObject(redisObj.toString(), BParam.class);
        }
        BParam param = paramService.lambdaQuery().select(BParam::getId, BParam::getParaCode, BParam::getParaName, BParam::getSatelliteId).eq(BParam::getId, paramId).one();
        if (ObjectUtil.isNotEmpty(param)) {
            redisService.hSet(redisKey, String.valueOf(paramId), JacksonUtil.toJsonString(param));
            return param;
        }
        return null;
    }


    /**
     * 获取规则表达式（）
     *
     * @param satelliteId
     * @param watchKey    WatchTypeEnum+typeId
     * @return
     */
    public BWatchRule getWatchRule(Long satelliteId, String watchKey) {
        String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INSTRUCTION_WATCH_RULE_SATELLITE_ID, satelliteId);
        Object watchRuleObj = redisService.hGet(redisKey, watchKey);
        if (ObjectUtil.isNotEmpty(watchRuleObj)) {
            return JacksonUtil.parseObject(watchRuleObj, BWatchRule.class);
        }
        String[] watchKeys = watchKey.split("_");
        Long typeId = watchKeys.length > 1 ? Long.valueOf(watchKeys[1]) : null;
        BWatchRule watchRule = watchRuleService.lambdaQuery()
                .eq(BWatchRule::getType, WatchTypeEnum.getEnum(Integer.valueOf(watchKeys[0])))
                .eq(BWatchRule::isStatus, true)
                .eq(ObjectUtil.isNotNull(typeId), BWatchRule::getTypeId, typeId)
                .last(SystemGlobalConstant.LAST_ONE).one();
        if (ObjectUtil.isNotEmpty(watchRule)) {
            redisService.hSet(redisKey, watchKey, watchRule.getFormula());
            return watchRule;
        }
        return null;
    }

}
