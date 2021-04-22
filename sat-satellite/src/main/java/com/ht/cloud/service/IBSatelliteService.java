package com.ht.cloud.service;

import com.ht.cloud.entity.BSatellite;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author LJH
 * @since 2021-03-29
 */
public interface IBSatelliteService extends IService<BSatellite> {

    List<BSatellite> queryAll();
    /**
     *  b_satellite表缓存 根据 satelliteId 获取对应的BSatellite的对象
     *如无缓存，走DB并添加缓存
     */
    BSatellite  getEntityByCache(Long satelliteId);

    /**
     *  b_satellite表缓存 根据 enName 获取对应的BSatellite的对象
     *如无缓存，走DB并添加缓存
     */
    BSatellite  getEntityByCache(String enName);

}
