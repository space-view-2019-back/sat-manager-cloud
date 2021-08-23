package com.ht.cloud.service.impl;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BSatelliteMapper;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.service.IBSatelliteService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-03-29
 */
@Service
@DS("pgtest")
public class BSatelliteServiceImpl extends ServiceImpl<BSatelliteMapper, BSatellite> implements IBSatelliteService {

    @Autowired
    private IBSatelliteService satelliteService;

    @Override
    public List<BSatellite> queryAll() {
        List<BSatellite> bSatellites = satelliteService.list();
        return bSatellites;
    }
}
