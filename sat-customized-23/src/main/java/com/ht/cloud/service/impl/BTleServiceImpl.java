package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BTleMapper;
import com.ht.cloud.model.entity.BTle;
import com.ht.cloud.service.IBTleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-08-04
 */
@Service
public class BTleServiceImpl extends ServiceImpl<BTleMapper, BTle> implements IBTleService {

    @Autowired
    private BTleMapper tleMapper;

    @Override
    public List<Long> getLastTle(List<Long> satelliteId) {
        return tleMapper.getLastTle(satelliteId);
    }
}
