package com.ht.info.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.RSatelliteInstruction;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.info.dao.mapper.RSatelliteInstructionMapper;
import com.ht.info.service.IRSatelliteInstructionService;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author wh
 * @since 2021-03-24
 */
@Service
public class RSatelliteInstructionServiceImpl extends ServiceImpl<RSatelliteInstructionMapper, RSatelliteInstruction> implements IRSatelliteInstructionService {

	@Autowired
	private IRedisService redisService;
	
	@Override
	public RSatelliteInstruction getEntityByCache(Long satelliteId,Integer type) {
		String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_SRATELLITE_INSTRUCTION_SATELLITE_ID_TYPE, satelliteId,type);
		Object redisObj =   redisService.get(redisKey);
		if(ObjectUtils.isEmpty(redisObj)) {
			RSatelliteInstruction ety = lambdaQuery().eq(RSatelliteInstruction::getSatelliteId, satelliteId).eq(RSatelliteInstruction::getInstructionType, type).one();
			redisService.set(redisKey, JacksonUtil.toJsonString(ety));
			return ety;
		}
		return JacksonUtil.parseObject(redisService.get(redisKey).toString(), RSatelliteInstruction.class);
	}
	
}
