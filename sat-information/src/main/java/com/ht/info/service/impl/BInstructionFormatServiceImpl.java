package com.ht.info.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.entity.BInstructionFormat;
import com.ht.cloud.service.IRedisService;
import com.ht.info.constant.RedisGlobalConstant;
import com.ht.info.dao.mapper.BInstructionFormatMapper;
import com.ht.info.service.IBInstructionFormatService;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author wh
 * @since 2021-03-24
 */
@Service
public class BInstructionFormatServiceImpl extends ServiceImpl<BInstructionFormatMapper, BInstructionFormat> implements IBInstructionFormatService {

	@Autowired
	private IRedisService redisService;
	
	@Override
	public BInstructionFormat getEntityByCache(Long satelliteId) {
		String redisKey = String.format(RedisGlobalConstant.INFO_BINSTRUCTION_FORMAT_SATELLITE_ID, satelliteId);
		if (!redisService.hasKey(redisKey)) {
			BInstructionFormat ety = lambdaQuery().eq(BInstructionFormat::getSatelliteId, satelliteId).one();
			redisService.set(redisKey, ety);
			return ety;
		}
		return (BInstructionFormat) redisService.get(redisKey);
	}

}
