package com.ht.cloud.service;

import com.ht.cloud.entity.BTle;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author LJH
 * @since 2021-03-30
 */
public interface IBTleService extends IService<BTle> {

    BTle getLatestTleBySatelliteId(Long satelliteId);
}
