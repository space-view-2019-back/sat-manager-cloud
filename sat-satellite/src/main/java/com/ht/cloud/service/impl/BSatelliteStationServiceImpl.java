package com.ht.cloud.service.impl;

import com.ht.cloud.bo.SatelliteStationBO;
import com.ht.cloud.entity.BSatelliteStation;
import com.ht.cloud.dao.mapper.BSatelliteStationMapper;
import com.ht.cloud.service.IBSatelliteStationService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-03-31
 */
@Service
public class BSatelliteStationServiceImpl extends ServiceImpl<BSatelliteStationMapper, BSatelliteStation> implements IBSatelliteStationService {

    @Autowired
    private BSatelliteStationMapper satelliteStationMapper;

    @Override
    public List<SatelliteStationBO> getInfoBySatId(Long satelliteId) {
        List<SatelliteStationBO> list = satelliteStationMapper.getInfoBySatId(satelliteId);
        return list;
    }
}
