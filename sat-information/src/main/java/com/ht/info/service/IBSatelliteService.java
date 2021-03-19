package com.ht.info.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.info.entity.BSatellite;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-06-18
 */
public interface IBSatelliteService extends IService<BSatellite> {
	
	/**
	 *  b_satellite表缓存 根据 satelliteId 获取对应的BSatellite的对象 
	 *如无缓存，走DB并添加缓存
	 */
	BSatellite  getEntityByCache(Integer satelliteId);
	
	/**
	 *  b_satellite表缓存 根据 enName 获取对应的BSatellite的对象 
	 *如无缓存，走DB并添加缓存
	 */
	BSatellite  getEntityByCache(String enName);

}
