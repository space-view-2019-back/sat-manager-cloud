package com.ht.cloud.dao.mapper;

import com.ht.cloud.entity.RTelemetryPlanInstruction;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-26
 */
public interface RTelemetryPlanInstructionMapper extends BaseMapper<RTelemetryPlanInstruction> {

    @Update("UPDATE r_telemetry_plan_instruction   set sort = sort+#{size}   WHERE (telemetry_plan_id = #{telemetryPlanId} AND sort >  #{sort})")
    void updateTelemetryPlanInstruction(@Param("sort") Integer sort,@Param("size") Integer size,@Param("telemetryPlanId") Long  telemetryPlanId);
    
}
