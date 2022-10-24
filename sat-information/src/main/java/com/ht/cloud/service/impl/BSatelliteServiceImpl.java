package com.ht.cloud.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.*;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.SatInfoGlobalConstant;
import com.ht.cloud.dao.mapper.BSatelliteMapper;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.*;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-06-18
 */
@Slf4j
@Service
public class BSatelliteServiceImpl extends ServiceImpl<BSatelliteMapper, BSatellite> implements IBSatelliteService {

    @Autowired
    private IRedisService redisService;

    @Autowired
    private IBStationService stationService;

    @Autowired
    private IBTelemetryPlanService telemetryPlanService;

    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;

    @Autowired
    private IBSecretkeyService secretkeyService;

    @Autowired
    private IBTaskDataService taskDataService;

    @Autowired
    private BSatelliteMapper satelliteMapper;

    @Override
    public BSatellite getEntityBySatelliteId(Long satelliteId) {
        return cacheSatellite(satelliteId,null);
    }

    @Override
    public BSatellite getEntityByEnName(String enName) {
        return cacheSatellite(null,enName);
    }

    private BSatellite cacheSatellite(Long satelliteId,String enName){
        Object redisObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, ObjectUtil.isNotNull(satelliteId)?satelliteId.toString():enName);
        if (ObjectUtils.isEmpty(redisObj)) {
            BSatellite ety = lambdaQuery().eq(StrUtil.isNotEmpty(enName), BSatellite::getEnName, enName).eq(ObjectUtil.isNotNull(satelliteId), BSatellite::getId, satelliteId).one();
            String objJson = JacksonUtil.toJsonString(ety);
            redisService.hSet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, String.valueOf(ety.getId()), objJson);
            redisService.hSet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, String.valueOf(ety.getEnName()), objJson);
            return ety;
        }
        return JacksonUtil.parseObject(redisObj.toString(), BSatellite.class);
    }





    @Override
    public String getCommonBeforeExp(Long satelliteId) {
        return satelliteMapper.getCommonBeforExp(satelliteId);
    }

}
