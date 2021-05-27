package com.ht.cloud.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BProviderTcpMapper;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.service.IBProviderTcpService;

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
}
