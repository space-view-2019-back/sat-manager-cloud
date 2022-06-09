package com.ht.cloud.dao.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.RTelemetryPlanInstruction;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2020-09-01
 */
public interface RTelemetryPlanInstructionMapper extends BaseMapper<RTelemetryPlanInstruction> {

    @Update("update r_telemetry_plan_instruction set sort = sort+1 where satellite_id = #{satelliteId} and instruction_send_type = 6 and send_status = 0 and sort >= #{sort} ")
    void updateUploadInstructionSort(@Param("satelliteId") Long satelliteId, @Param("sort") Integer sort);


}
