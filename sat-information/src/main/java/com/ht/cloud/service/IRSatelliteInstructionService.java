package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.RSatelliteInstruction;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author wh
 * @since 2021-03-24
 */
public interface IRSatelliteInstructionService extends IService<RSatelliteInstruction> {

	public RSatelliteInstruction getEntityByCache(Long satelliteId, Integer type);
}
