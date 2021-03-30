package com.ht.info.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BInstructionFormat;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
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
		String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_BINSTRUCTION_FORMAT_SATELLITE_ID, satelliteId);
		Object redisObj =   redisService.get(redisKey);
		if(ObjectUtils.isEmpty(redisObj)) {
			BInstructionFormat ety = lambdaQuery().eq(BInstructionFormat::getSatelliteId, satelliteId).one();
			redisService.set(redisKey, JacksonUtil.toJsonString(redisObj));
			return ety;
		}
		return  JacksonUtil.parseObject(redisService.get(redisKey).toString(), BInstructionFormat.class);
	}

}
