package com.ht.cloud.dao.mapper;

import java.util.List;

import org.apache.ibatis.annotations.One;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2020-09-16
 */
public interface STelemetryPlanInstructionLogMapper extends BaseMapper<STelemetryPlanInstructionLog> {
    @Results({
            @Result(column = "instruction_id", property = "instructionId"),
            @Result(column = "instruction_id", property = "instruction",
                    one = @One(select = "com.ht.cloud.dao.mapper.RTelemetryPlanInstructionMapper.selectById"))
    })
    @Select("select * from s_telemetry_plan_instruction_log ${ew.customSqlSegment}")
    List<STelemetryPlanInstructionLog> listWithInstruction(@Param(Constants.WRAPPER) Wrapper<STelemetryPlanInstructionLog> wrapper);

    void createSatelliteIdListPartitionTable(Long satelliteId);

    void createInsertTimeRangePartitionTable(Long satelliteId, String tableInfo, String startTime, String endTime);
}
