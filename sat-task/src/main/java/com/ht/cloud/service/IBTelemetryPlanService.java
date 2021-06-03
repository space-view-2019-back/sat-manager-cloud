package com.ht.cloud.service;

import java.util.List;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.vo.QueryTelemetryPlanVo;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-09-28
 */
public interface IBTelemetryPlanService extends IService<BTelemetryPlan> {

    List<BTelemetryPlan> listWithSatellite(Wrapper<BTelemetryPlan> queryWrapper);

    IPage<BTelemetryPlan> listWithSatellitePaging(Page<BTelemetryPlan> page, Wrapper<BTelemetryPlan> queryWrapper);

	IPage<BTelemetryPlan> queryDataTelemetryPlanPaging(Page<BTelemetryPlan> page,QueryTelemetryPlanVo query);

    List<BTelemetryPlan> queryTaskBySatId(Long satelliteId);
    
    List<BTelemetryPlan> queryTelemetryPlan(Wrapper<BTelemetryPlan> queryWrapper);

}
