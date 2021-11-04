package com.ht.cloud.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BProviderTcpMapper;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.service.IBProviderTcpService;

import cn.hutool.core.collection.CollectionUtil;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author wh
 * @since 2021-05-24
 */
@Service
public class BProviderTcpServiceImpl extends ServiceImpl<BProviderTcpMapper, BProviderTcp>
    implements IBProviderTcpService {

    @Autowired
    private BProviderTcpMapper providerTcpMapper;

    @Override
    public List<BProviderTcp> queryProviderTcp(Integer type, Boolean isTest, Boolean isServer) {
        return providerTcpMapper.queryProviderTcp(type, isTest, isServer);
    }

    @Override
    public BProviderTcp getProviderTcp(Long providerId, Long satelliteId, Integer type, Boolean isTest) {
        List<BProviderTcp> list =providerTcpMapper.getProviderTcp(providerId, satelliteId, type, isTest);
        if (CollectionUtil.isNotEmpty(list)) {
            return list.get(0);
        }
        return null;
    }
}
