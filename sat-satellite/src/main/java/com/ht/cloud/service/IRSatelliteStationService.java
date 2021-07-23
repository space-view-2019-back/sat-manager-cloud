package com.ht.cloud.service;

import com.ht.cloud.bo.SatelliteStationBO;
import com.ht.cloud.entity.RSatelliteStation;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author LJH
 * @since 2021-03-31
 */
public interface IRSatelliteStationService extends IService<RSatelliteStation> {


    List<SatelliteStationBO> getInfoBySatId(Long satelliteId);

    List<Long> getStationIds(Long satelliteId);
}
