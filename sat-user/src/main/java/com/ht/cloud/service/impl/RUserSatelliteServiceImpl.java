package com.ht.cloud.service.impl;

import com.ht.cloud.entity.RUserSatellite;
import com.ht.cloud.dao.mapper.RUserSatelliteMapper;
import com.ht.cloud.service.IRUserSatelliteService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.omg.CORBA.PRIVATE_MEMBER;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-29
 */
@Service
public class RUserSatelliteServiceImpl extends ServiceImpl<RUserSatelliteMapper, RUserSatellite> implements IRUserSatelliteService {

    @Autowired
    private RUserSatelliteMapper userSatelliteMapper;
    @Override
    public List<Long> querySatelliteIds(Long userId) {
        return userSatelliteMapper.querySatelliteIds(userId);
    }
}
