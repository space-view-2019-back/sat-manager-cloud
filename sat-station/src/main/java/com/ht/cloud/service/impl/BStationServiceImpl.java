package com.ht.cloud.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dao.mapper.BStationMapper;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.StationVo;

import cn.hutool.core.util.ObjectUtil;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author wh
 * @since 2021-03-26
 */
@Service
public class BStationServiceImpl extends ServiceImpl<BStationMapper, BStation> implements IBStationService {

    @Autowired
    private BStationMapper stationMapper;
    
    @Autowired
    private IRedisService redisService;
    
    @Override
    public List<StationVo> list(Long satelliteId) {
         return stationMapper.list(satelliteId);
    }

    @Override
    public Long getStationId(Long telemetryPlanId) {
        return stationMapper.getStationId(telemetryPlanId);
    }

    @Override
    public Long getStationId(String bitMark) {
        return stationMapper.getStationIdByMark(bitMark);
    }

    @Override
    public Long getTelemetryPlanId(Long satelliteId) {
        return stationMapper.getTelemetryPlanId(satelliteId);
    }

    @Override
    public BStation getStationByCache(String bitMark) {
        Object obj = redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_STATION, bitMark);
        if (ObjectUtil.isEmpty(obj)) {
            BStation statcion = lambdaQuery().eq(BStation::getBitMark, bitMark).one();
            redisService.hSet(RedisGlobalConstant.HASH_SMC_COMMON_STATION, bitMark,JacksonUtil.toJsonString(statcion));
            return statcion;
        }
        return JacksonUtil.parseObject(obj.toString(), BStation.class);
    }

}
