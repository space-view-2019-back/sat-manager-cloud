package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BTelemetryPlanMapper;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.service.IBTelemetryPlanService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-09-28
 */
@Service
public class BTelemetryPlanServiceImpl extends ServiceImpl<BTelemetryPlanMapper, BTelemetryPlan> implements IBTelemetryPlanService {

    @Autowired
    BTelemetryPlanMapper telemetryPlanMapper;

    @Override
    public IPage<BTelemetryPlan> listWithSatellitePaging(Page<BTelemetryPlan> page, Wrapper<BTelemetryPlan> queryWrapper) {
        return telemetryPlanMapper.listWithSatellitePaging(page,queryWrapper);
    }

    @Override
    public List<BTelemetryPlan> queryTelemetryPlan(Wrapper<BTelemetryPlan> queryWrapper) {
         return telemetryPlanMapper.queryTelemetryPlan(queryWrapper);
    }

    @Override
    public void batchInsert(List<BTelemetryPlan> planList) {
        telemetryPlanMapper.batchInsert(planList);
    }
}
