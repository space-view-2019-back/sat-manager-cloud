package com.ht.cloud.dao.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.RTelemetryPlanInstruction;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-26
 */
public interface RTelemetryPlanInstructionMapper extends BaseMapper<RTelemetryPlanInstruction> {

    @Update("UPDATE r_telemetry_plan_instruction   set sort = sort+#{size}   WHERE (telemetry_plan_id = #{telemetryPlanId} AND sort >=  #{sort})")
    void updateTelemetryPlanInstruction(@Param("sort") Integer sort, @Param("size") Integer size, @Param("telemetryPlanId") Long telemetryPlanId);

    @Update("UPDATE b_data_transmission_task  set instruction_send_flag = #{sendFlag}   WHERE id = #{taskId} and instruction_send_flag = 0")
    void updateDataSendFlag(@Param("taskId")Long taskId, @Param("sendFlag")int sendFlag);
    
    @Update("UPDATE b_imaging_task  set instruction_flag = #{sendFlag}   WHERE id = #{taskId} and instruction_flag = 0 ")
    void updateImageSendFlag(@Param("taskId")Long taskId, @Param("sendFlag")int sendFlag);

    @Update("update r_telemetry_plan_instruction set sort = sort+ #{size} where satellite_id = #{satelliteId} and instruction_send_type = 6 and send_status = 0 and sort >= #{sort} ")
    void updateUploadInstructionSort(@Param("satelliteId") Long satelliteId, @Param("sort") Integer sort, @Param("size") Integer size);
}
