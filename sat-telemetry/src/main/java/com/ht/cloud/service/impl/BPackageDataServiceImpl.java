package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BPackageDataMapper;
import com.ht.cloud.model.entity.BPackageData;
import com.ht.cloud.service.IBPackageDataService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author wang
 * @since 2023-03-17
 */
@Service
public class BPackageDataServiceImpl extends ServiceImpl<BPackageDataMapper, BPackageData> implements IBPackageDataService {

    @Autowired
    private BPackageDataMapper packageDataMapper;

}
