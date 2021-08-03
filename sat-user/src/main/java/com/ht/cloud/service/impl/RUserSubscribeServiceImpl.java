package com.ht.cloud.service.impl;

import com.ht.cloud.entity.RUserSubscribe;
import com.ht.cloud.dao.mapper.RUserSubscribeMapper;
import com.ht.cloud.service.IRUserSubscribeService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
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
public class RUserSubscribeServiceImpl extends ServiceImpl<RUserSubscribeMapper, RUserSubscribe> implements IRUserSubscribeService {
    @Autowired
    RUserSubscribeMapper userSubscribeMapper;

    @Override
    public List<RUserSubscribe> queryUserSat(Long satelliteId) {
        return userSubscribeMapper.queryUserSat(satelliteId);
    }

    @Override
    public List<Long> querySatelliteIds(Long userId) {
        return userSubscribeMapper.querySatelliteIds(userId);
    }
}
