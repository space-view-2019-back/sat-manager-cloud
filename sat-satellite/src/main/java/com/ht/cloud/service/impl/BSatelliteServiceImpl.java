package com.ht.cloud.service.impl;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.dao.mapper.BSatelliteMapper;
import com.ht.cloud.service.IBSatelliteService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import java.util.List;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-03-29
 */
@Service
public class BSatelliteServiceImpl extends ServiceImpl<BSatelliteMapper, BSatellite> implements IBSatelliteService {

    @Autowired
    private BSatelliteMapper bSatelliteMapper;
    @Override
    public List<BSatellite> queryAll() {
        List<BSatellite> bSatellites = bSatelliteMapper.queryAll();
        return bSatellites;
    }

    @Autowired
    public IRedisService redisService;

    @Override
    public BSatellite getEntityByCache(Long satelliteId) {
        String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_BSATELLITE_ID, satelliteId);
        Object redisObj =   redisService.get(redisKey);
        if(ObjectUtils.isEmpty(redisObj)) {
            BSatellite ety = lambdaQuery().eq(BSatellite::getId, satelliteId).one();
            String objJson = JacksonUtil.toJsonString(ety);
            redisService.set(redisKey,objJson);
            redisService.set(String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_BSATELLITE_EN_NAME, ety.getEnName()), objJson);
            return ety;
        }
        return  JacksonUtil.parseObject(redisObj.toString(), BSatellite.class);
    }

    @Override
    public BSatellite getEntityByCache(String enName) {
        String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_BSATELLITE_EN_NAME, enName);
        Object redisObj =   redisService.get(redisKey);
        if(ObjectUtils.isEmpty(redisObj)) {
            BSatellite ety = lambdaQuery().eq(BSatellite::getEnName, enName).one();
            String objJson = JacksonUtil.toJsonString(ety);
            redisService.set(redisKey,objJson);
            redisService.set(String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_BSATELLITE_ID, ety.getId()),objJson);
            return ety;
        }
        return JacksonUtil.parseObject(redisObj.toString(), BSatellite.class);
    }
}
