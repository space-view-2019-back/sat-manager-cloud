package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BTleMapper;
import com.ht.cloud.entity.BTle;
import com.ht.cloud.service.IBTleService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.vo.QueryBtleConditionVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-03-30
 */
@Service
public class BTleServiceImpl extends ServiceImpl<BTleMapper, BTle> implements IBTleService {
    @Autowired
    private BTleMapper tleMapper;
    @Autowired
    IRedisService redisService;


    @Override
    public BTle getLatestTleBySatelliteId(Long satelliteId) {
        /* 优先缓存中获取 */
        BTle tle = (BTle) redisService.get(Long.toString(satelliteId));
        /* 缓存中没有数据则从数据库中获取 */
        if (tle == null) {
            tle = this.lambdaQuery().eq(BTle::getSatelliteId, satelliteId)
                    .orderByDesc(BTle::getInsertTime).last("limit 1 offset 0").one();
        }
        return tle;
    }

    @Override
    public List<BTle> getTleByCondition(Long satelliteId, LocalDateTime time, Integer count) {
        List<BTle> tles = tleMapper.getByTime(satelliteId, time, count);
        return tles;
    }

    @Override
    public IPage<BTle> listPaging(Page<BTle> page, QueryBtleConditionVO query) {
        return tleMapper.listPaging(page,query);
    }
}
