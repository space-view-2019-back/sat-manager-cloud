package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.RUserParamMapper;
import com.ht.cloud.entity.RUserParam;
import com.ht.cloud.service.IRUserParamService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-04-13
 */
@Service
public class RUserParamServiceImpl extends ServiceImpl<RUserParamMapper, RUserParam> implements IRUserParamService {
    @Autowired
    RUserParamMapper userParamMapper;

    @Override
    public List<RUserParam> queryUserSat(Long satelliteId) {
        return userParamMapper.queryUserSat(satelliteId);
    }

    @Override
    public List<Long> querySatelliteIds(Long userId) {
        return userParamMapper.querySatelliteIds(userId);
    }
}
