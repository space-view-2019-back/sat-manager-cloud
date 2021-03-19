package com.ht.info.service.impl;

import javax.annotation.Resource;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.info.constant.RedisGlobalConstant;
import com.ht.info.dao.mapper.BSatelliteMapper;
import com.ht.info.entity.BSatellite;
import com.ht.info.service.IBSatelliteService;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-06-18
 */
@Service
public class BSatelliteServiceImpl extends ServiceImpl<BSatelliteMapper, BSatellite> implements IBSatelliteService {

	@Resource
	private RedisTemplate<String, Object> redisTemplate;
	
	@Override
	public BSatellite getEntityByCache(Integer satelliteId) {
		String redisKey = String.format(RedisGlobalConstant.ALL_SATELLITE_OBJ_ID_KEY, satelliteId);
		if(!redisTemplate.hasKey(redisKey)) {
			BSatellite ety = lambdaQuery().eq(BSatellite::getId, satelliteId).one();
			redisTemplate.opsForValue().set(redisKey, ety);
//			redisTemplate.opsForValue().set(String.format(RedisGlobalConstant.ALL_SATELLITE_OBJ_EN_NAME_KEY, ety.getEnName()), ety);
			return ety;
		}
		return (BSatellite) redisTemplate.opsForValue().get(redisKey);
	}

	@Override
	public BSatellite getEntityByCache(String enName) {
		/*
		 * String redisKey =
		 * String.format(RedisGlobalConstant.ALL_SATELLITE_OBJ_EN_NAME_KEY, enName);
		 * if(!redisTemplate.hasKey(redisKey)) { BSatellite ety =
		 * lambdaQuery().eq(BSatellite::getEnName, enName).one();
		 * redisTemplate.opsForValue().set(redisKey, ety);
		 * redisTemplate.opsForValue().set(String.format(RedisGlobalConstant.
		 * ALL_SATELLITE_OBJ_ID_KEY, ety.getId()), ety); return ety; } return
		 * (BSatellite) redisTemplate.opsForValue().get(redisKey);
		 */
		return null;
	}

}
