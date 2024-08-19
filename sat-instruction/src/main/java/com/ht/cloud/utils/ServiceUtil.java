package com.ht.cloud.utils;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.controller.InstructionApplicationController;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.entity.BProviderServiceNotify;
import com.ht.cloud.model.entity.SUser;
import com.ht.cloud.model.enums.hy.HuanYuApiEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.service.feign.InformationFeignService;
import com.ht.cloud.service.feign.SatTelemetryConsumerFeignService;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Map;

/**
 * @author WangHuan
 * @date 2021年4月28日
 */
@Slf4j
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

    @Autowired
    private SatTelemetryConsumerFeignService satTelemetryConsumerFeignService;

    @Getter
    private BProviderServiceNotify insAppNotify;
    @Getter
    private BProviderServiceNotify insUploadNotify;
    @Getter
    private BProviderServiceNotify insHighSpeedUploadNotify;

    @Autowired
    @Getter
    private InstructionApplicationController instructionApplicationController;

    @Autowired
    @Getter
    private IBInstructionApplicationService instructionApplicationService;

    @Getter
    private byte[] rsByte = new byte[128];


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
        initEfNotifyApi();
        init128Byte();
    }

    private void init128Byte() {
        byte defByte = (byte) -86;
        Arrays.fill(rsByte, defByte);
    }

    private void initEfNotifyApi() {
        insAppNotify = providerServiceNotifyService.lambdaQuery().eq(com.ht.cloud.model.entity.BProviderServiceNotify::getProviderId, 99L)
                .eq(BProviderServiceNotify::getFunCode, HuanYuApiEnum.INS_APPLICATION.getFunCode()).one();
        if (ObjectUtil.isNull(insAppNotify)) {
            throw new RuntimeException("【上注指令申请结果推送】配置异常");
        }
        insUploadNotify = providerServiceNotifyService.lambdaQuery().eq(com.ht.cloud.model.entity.BProviderServiceNotify::getProviderId, 99L)
                .eq(BProviderServiceNotify::getFunCode, HuanYuApiEnum.INS_UPLOAD_RET.getFunCode()).one();
        if (ObjectUtil.isNull(insUploadNotify)) {
            throw new RuntimeException("【上注指令发送结果推送】配置异常");
        }
        insHighSpeedUploadNotify = providerServiceNotifyService.lambdaQuery().eq(com.ht.cloud.model.entity.BProviderServiceNotify::getProviderId, 99L)
                .eq(BProviderServiceNotify::getFunCode, HuanYuApiEnum.INS_SPEED_UPLOAD_UPLOAD_RET.getFunCode()).one();
        if (ObjectUtil.isNull(insHighSpeedUploadNotify)) {
            throw new RuntimeException("【高速遥控上注结果推送】配置异常");
        }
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

    /**
     * 获取卫星星时
     */
    public static LocalDateTime getSatelliteTime(Long satelliteId, Long taskId, Boolean delay) {
        CommonResponse<String> satelliteTimeResp = ServiceUtil.util.satTelemetryConsumerFeignService.getSatelliteTime(satelliteId, taskId, delay);
        if (!satelliteTimeResp.isStatus()
                || StrUtil.isEmpty(satelliteTimeResp.getInfo())) {
            return null;
        }
        String formattedSatelliteTime = satelliteTimeResp.getInfo();
        return DateUtil.toLocalDateTime(formattedSatelliteTime, "yyyy-MM-dd HH:mm:ss.SSS");
    }

}
