package com.ht.cloud.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.bo.InsTotalBO;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.SDingTalkLog;

import java.util.List;
import java.util.Map;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-09-28
 */
public interface IBTelemetryPlanService extends IService<BTelemetryPlan> {
    List<BTelemetryPlan> queryTelemetryPlan(Wrapper<BTelemetryPlan> queryWrapper);

    void batchInsert(List<BTelemetryPlan> planList);

    List<SDingTalkLog> getDingLog(BTelemetryPlan telemetryPlan);

    List<InsTotalBO> getInsTotal(BTelemetryPlan telemetryPlan);
}
