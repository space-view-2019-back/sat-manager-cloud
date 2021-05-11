package com.ht.cloud.service.impl;

import com.ht.cloud.bo.RUserParamBO;
import com.ht.cloud.entity.RUserParam;
import com.ht.cloud.dao.mapper.RUserParamMapper;
import com.ht.cloud.service.IRUserParamService;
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
 * @since 2021-04-13
 */
@Service
public class RUserParamServiceImpl extends ServiceImpl<RUserParamMapper, RUserParam> implements IRUserParamService {
    @Autowired
    RUserParamMapper userParamMapper;

    @Override
    public List<RUserParamBO> querySubscribeInfo(Long userId,Long satelliteId) {
        return userParamMapper.querySubscribeInfo(userId,satelliteId);
    }
}
