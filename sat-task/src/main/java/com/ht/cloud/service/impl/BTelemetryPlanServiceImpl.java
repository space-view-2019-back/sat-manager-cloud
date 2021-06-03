package com.ht.cloud.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BTelemetryPlanMapper;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.vo.QueryTelemetryPlanVo;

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
    public List<BTelemetryPlan> listWithSatellite(Wrapper<BTelemetryPlan> queryWrapper) {
        return telemetryPlanMapper.listWithSatellite(queryWrapper);
    }

    @Override
    public IPage<BTelemetryPlan> listWithSatellitePaging(Page<BTelemetryPlan> page, Wrapper<BTelemetryPlan> queryWrapper) {
        return telemetryPlanMapper.listWithSatellitePaging(page,queryWrapper);
    }

	@Override
	public IPage<BTelemetryPlan> queryDataTelemetryPlanPaging(Page<BTelemetryPlan> page, QueryTelemetryPlanVo query) {
		return telemetryPlanMapper.queryDataTelemetryPlanPaging(page,query);
	}

	
	
    @Override
    public List<BTelemetryPlan> queryTaskBySatId(Long satelliteId) {
        return telemetryPlanMapper.queryTaskBySatId(satelliteId);
    }

    @Override
    public List<BTelemetryPlan> queryTelemetryPlan(Wrapper<BTelemetryPlan> queryWrapper) {
         return telemetryPlanMapper.queryTelemetryPlan(queryWrapper);
    }
}
