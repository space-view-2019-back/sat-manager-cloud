package com.ht.cloud.service.impl;

import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.dao.mapper.BSatelliteMapper;
import com.ht.cloud.service.IBSatelliteService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-04-30
 */
@Service
public class BSatelliteServiceImpl extends ServiceImpl<BSatelliteMapper, BSatellite> implements IBSatelliteService {

    @Autowired
    private BSatelliteMapper satelliteMapper;
    
    @Override
    public List<BSatellite> getAssignSatByRoleId(List<Long> roleIds) {
         return satelliteMapper.getAssignSatByRoleId(roleIds);
    }

}
