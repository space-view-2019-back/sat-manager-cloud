package com.ht.cloud.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BTelemetryPlanMapper;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.service.IBTelemetryPlanService;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-09-28
 */
@Service
public class BTelemetryPlanServiceImpl extends ServiceImpl<BTelemetryPlanMapper, BTelemetryPlan>
    implements IBTelemetryPlanService {

    @Autowired
    private BTelemetryPlanMapper telemetryPlanMapper;

    @Override
    public void receiveFinish(BTelemetryPlan plan) {
        telemetryPlanMapper.receiveFinish(plan);
    }

	@Override
	public List<BTelemetryPlan> queryStartTimeIsNullTelemetryPlan(Integer beforMinutes,Integer afterMinutes) {
		LocalDateTime endTime = LocalDateTime.now().plusMinutes(afterMinutes);
		LocalDateTime startTime = LocalDateTime.now().minusMinutes(beforMinutes);
		return	telemetryPlanMapper.queryStartTimeIsNullTelemetryPlan(startTime,endTime);
	}

}
