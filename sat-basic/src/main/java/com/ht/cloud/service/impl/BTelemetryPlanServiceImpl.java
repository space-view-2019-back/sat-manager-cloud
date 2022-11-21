package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.InsTotalBO;
import com.ht.cloud.dao.mapper.BTelemetryPlanMapper;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.SDingTalkLog;
import com.ht.cloud.service.IBTelemetryPlanService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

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
    public List<BTelemetryPlan> queryTelemetryPlan(Wrapper<BTelemetryPlan> queryWrapper) {
        return telemetryPlanMapper.queryTelemetryPlan(queryWrapper);
    }

    @Override
    public void batchInsert(List<BTelemetryPlan> planList) {
        telemetryPlanMapper.batchInsert(planList);
    }

    @Override
    public List<SDingTalkLog> getDingLog(BTelemetryPlan telemetryPlan) {
        return telemetryPlanMapper.getDingLog(telemetryPlan);
    }

    @Override
    public List<InsTotalBO> getInsTotal(BTelemetryPlan telemetryPlan) {
        return telemetryPlanMapper.getInsTotal(telemetryPlan.getId());
    }
}
