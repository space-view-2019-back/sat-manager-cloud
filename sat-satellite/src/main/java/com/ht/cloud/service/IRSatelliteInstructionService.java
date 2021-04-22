package com.ht.cloud.service;

import com.ht.cloud.entity.RSatelliteInstruction;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author LJH
 * @since 2021-04-19
 */
public interface IRSatelliteInstructionService extends IService<RSatelliteInstruction> {

    public RSatelliteInstruction getEntityByCache(Long satelliteId,Integer type);
}
