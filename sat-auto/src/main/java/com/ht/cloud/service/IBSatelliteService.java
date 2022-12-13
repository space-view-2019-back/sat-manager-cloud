package com.ht.cloud.service;

import com.ht.cloud.entity.BSatellite;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-12-13
 */
public interface IBSatelliteService extends IService<BSatellite> {
    BSatellite getSatellite(Long id);
}
