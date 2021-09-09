package com.ht.cloud.service;

import com.ht.cloud.entity.RUserSatellite;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-29
 */
public interface IRUserSatelliteService extends IService<RUserSatellite> {

    List<Long> querySatelliteIds(Long userId);
}
