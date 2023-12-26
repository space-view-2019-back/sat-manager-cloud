package com.ht.cloud.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BTleMapper;
import com.ht.cloud.model.entity.BTle;
import com.ht.cloud.model.vo.QueryBtleConditionVO;
import com.ht.cloud.service.IBTleService;
import com.ht.cloud.service.IRedisService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-25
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
        BTle tle = tleMapper.queryTle(query);
        if(ObjectUtil.isNotNull(tle)){
            page.setRecords(Arrays.asList(tle));
            page.setSize(1);
        }
        return page;
    }
}
