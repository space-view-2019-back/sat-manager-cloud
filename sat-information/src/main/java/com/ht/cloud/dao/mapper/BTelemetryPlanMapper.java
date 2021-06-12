package com.ht.cloud.dao.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.BTelemetryPlan;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2020-09-28
 */
public interface BTelemetryPlanMapper extends BaseMapper<BTelemetryPlan> {

    void receiveFinish(BTelemetryPlan plan);

    @Select("select b_telemetry_plan.*,b_station.provider_id from b_station inner join b_telemetry_plan  " + 
    		"on b_station.id = b_telemetry_plan.station_id " + 
    		"and b_telemetry_plan.actual_start_time is null " + 
    		"and b_telemetry_plan.scheduled_start_time BETWEEN #{startTime} and #{endTime} ")
	List<BTelemetryPlan> queryStartTimeIsNullTelemetryPlan(@Param("startTime") LocalDateTime startTime,@Param("endTime") LocalDateTime endTime);

}
