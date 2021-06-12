package com.ht.cloud.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BTelemetryPlan;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-09-28
 */
public interface IBTelemetryPlanService extends IService<BTelemetryPlan> {

    void receiveFinish(BTelemetryPlan plan);

	List<BTelemetryPlan> queryStartTimeIsNullTelemetryPlan(Integer beforMinutes,Integer afterMinutes);

}
