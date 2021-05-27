package com.ht.cloud.service.impl;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.dao.mapper.BSatelliteMapper;
import com.ht.cloud.service.IBSatelliteService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import java.util.List;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-03-29
 */
@Service
public class BSatelliteServiceImpl extends ServiceImpl<BSatelliteMapper, BSatellite> implements IBSatelliteService {

    @Autowired
    private BSatelliteMapper bSatelliteMapper;
    @Override
    public List<BSatellite> queryAll() {
        List<BSatellite> bSatellites = bSatelliteMapper.queryAll();
        return bSatellites;
    }

    @Autowired
    public IRedisService redisService;
}
