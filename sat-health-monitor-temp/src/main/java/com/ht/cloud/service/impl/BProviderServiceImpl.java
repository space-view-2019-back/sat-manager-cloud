package com.ht.cloud.service.impl;

import com.ht.cloud.entity.BProvider;
import com.ht.cloud.dao.mapper.BProviderMapper;
import com.ht.cloud.service.IBProviderService;
import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author wh
 * @since 2021-07-29
 */
@Service
@DS("pgtest")
public class BProviderServiceImpl extends ServiceImpl<BProviderMapper, BProvider> implements IBProviderService {

}
