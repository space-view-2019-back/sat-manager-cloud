package com.ht.cloud.service;

import com.ht.cloud.bo.SatelliteStationBo;
import com.ht.cloud.entity.BSatelliteStation;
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
public interface IBSatelliteStationService extends IService<BSatelliteStation> {


    List<SatelliteStationBo> getInfoBySatId(Long satelliteId);
}
