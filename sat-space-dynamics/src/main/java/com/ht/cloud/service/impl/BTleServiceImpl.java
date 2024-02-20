package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BTleMapper;
import com.ht.cloud.model.entity.BTle;
import com.ht.cloud.service.IBTleService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-09-02
 */
@Service
public class BTleServiceImpl extends ServiceImpl<BTleMapper, BTle> implements IBTleService {
    /**
     * 获取离给定时间最近的两行数
     *
     * @param satelliteId 卫星id
     * @param time        给定时间
     */
    @Override
    public BTle getLatest(Long satelliteId, LocalDateTime time) {
        List<BTle> tles = this.lambdaQuery().eq(BTle::getSatelliteId, satelliteId)
                .le(BTle::getTleTime, time)
                .orderByDesc(BTle::getTleTime)
                .last("limit 1 offset 0")
                .list();
        if (CollectionUtil.isEmpty(tles)) {
            return null;
        }
        return tles.get(0);
    }
}
