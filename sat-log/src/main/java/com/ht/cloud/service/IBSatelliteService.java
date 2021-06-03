package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BSatellite;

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
    List<BSatellite> querySatellite(Long satelliteId);
}
