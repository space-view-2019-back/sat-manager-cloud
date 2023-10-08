package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BProviderMapper;
import com.ht.cloud.model.entity.BProvider;
import com.ht.cloud.service.IBProviderService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author wh
 * @since 2021-06-21
 */
@Service
public class BProviderServiceImpl extends ServiceImpl<BProviderMapper, BProvider> implements IBProviderService {

    @Autowired
    private BProviderMapper providerMapper;

    @Override
    public List<BProvider> getAuthProvider(Set<Long> satelliteIdSet) {
        return providerMapper.getAuthProvider(satelliteIdSet);
    }
}
