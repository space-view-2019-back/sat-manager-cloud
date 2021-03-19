package com.ht.info.dao.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.ht.info.entity.STelemetryPlanInstructionLog;
import org.apache.ibatis.annotations.*;

import java.util.List;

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
                    one = @One(select = "com.ht.satmanager.dao.mapper.RTelemetryPlanInstructionMapper.selectById"))
    })
    @Select("select * from s_telemetry_plan_instruction_log ${ew.customSqlSegment}")
    List<STelemetryPlanInstructionLog> listWithInstruction(@Param(Constants.WRAPPER) Wrapper<STelemetryPlanInstructionLog> wrapper);

    void createSatelliteIdListPartitionTable(Integer satelliteId);

    void createInsertTimeRangePartitionTable(Integer satelliteId, String tableInfo, String startTime, String endTime);
}
