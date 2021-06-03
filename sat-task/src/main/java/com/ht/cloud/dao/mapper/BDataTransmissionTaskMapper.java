package com.ht.cloud.dao.mapper;

import java.util.List;

import org.apache.ibatis.annotations.One;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.entity.BDataTransmissionTask;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2020-12-14
 */
public interface BDataTransmissionTaskMapper extends BaseMapper<BDataTransmissionTask> {

    @Results({@Result(column = "satellite_id", property = "satelliteId"),
        @Result(column = "satellite_id", property = "satellite",
            one = @One(select = "com.ht.cloud.dao.mapper.BSatelliteMapper.selectById")),
        @Result(column = "scheduled_plan_id", property = "scheduledPlanId"),
        @Result(column = "scheduled_plan_id", property = "scheduledPlan",
            one = @One(select = "com.ht.cloud.dao.mapper.BTelemetryPlanMapper.selectById")),
        @Result(column = "actual_plan_id", property = "actualPlanId"),
        @Result(column = "actual_plan_id", property = "actualPlan",
            one = @One(select = "com.ht.cloud.dao.mapper.BTelemetryPlanMapper.selectById")),
        @Result(column = "target_station_id", property = "targetStationId"),
        @Result(column = "target_station_id", property = "targetStation",
            one = @One(select = "com.ht.cloud.dao.mapper.BStationMapper.selectById"))})
    @Select("select * from b_data_transmission_task ${ew.customSqlSegment}")
    IPage<BDataTransmissionTask> listWithDetailPaging(Page<BDataTransmissionTask> page,
        @Param(Constants.WRAPPER) LambdaQueryWrapper<BDataTransmissionTask> wrapper);

    @Results({@Result(column = "caretaker_user_id", property = "caretakerUserId"),
        @Result(column = "caretaker_user_id", property = "caretakerUser",
            one = @One(select = "com.ht.cloud.dao.mapper.SUserMapper.getUserInfoById")),
        @Result(column = "station_id", property = "stationId"),
        @Result(column = "station_id", property = "stationInfo",
            one = @One(select = "com.ht.cloud.dao.mapper.BStationMapper.selectById")),
        @Result(column = "satellite_id", property = "satelliteId"),
        @Result(column = "satellite_id", property = "satellite",
                one = @One(select = "com.ht.cloud.dao.mapper.BSatelliteMapper.selectById")),
        @Result(column = "scheduled_plan_id", property = "scheduledPlanId"),
        @Result(column = "scheduled_plan_id", property = "scheduledPlan",
            one = @One(select = "com.ht.cloud.dao.mapper.BTelemetryPlanMapper.selectById"))})
    @Select("SELECT b_data_transmission_task.* FROM  b_data_transmission_task  INNER JOIN b_telemetry_plan btp ON b_data_transmission_task.scheduled_plan_id = btp.id and btp.actual_start_time is null "
        + "   ${ew.customSqlSegment}")
    List<BDataTransmissionTask>
        queryDataTelemetryPlan(@Param(Constants.WRAPPER) Wrapper<BDataTransmissionTask> wrapper);

    @Results({@Result(column = "caretaker_user_id", property = "caretakerUserId"),
        @Result(column = "caretaker_user_id", property = "caretakerUser",
            one = @One(select = "com.ht.cloud.dao.mapper.SUserMapper.getUserInfoById")),
        @Result(column = "station_id", property = "stationId"),
        @Result(column = "station_id", property = "stationInfo",
            one = @One(select = "com.ht.cloud.dao.mapper.BStationMapper.selectById")),
        @Result(column = "satellite_id", property = "satelliteId"),
        @Result(column = "satellite_id", property = "satellite",
            one = @One(select = "com.ht.cloud.dao.mapper.BSatelliteMapper.selectById")),
        @Result(column = "scheduled_plan_id", property = "scheduledPlanId"),
        @Result(column = "scheduled_plan_id", property = "scheduledPlan",
            one = @One(select = "com.ht.cloud.dao.mapper.BTelemetryPlanMapper.selectById"))})
    @Select("SELECT b_data_transmission_task.* FROM  b_data_transmission_task  INNER JOIN b_telemetry_plan btp ON b_data_transmission_task.scheduled_plan_id = btp.id  and btp.actual_end_time is not null  "
        + "   ${ew.customSqlSegment}")
    List<BDataTransmissionTask>
        queryDataTelemetryPlanPass(@Param(Constants.WRAPPER) Wrapper<BDataTransmissionTask> wrapper);

    @Results({@Result(column = "caretaker_user_id", property = "caretakerUserId"),
        @Result(column = "caretaker_user_id", property = "caretakerUser",
            one = @One(select = "com.ht.cloud.dao.mapper.SUserMapper.getUserInfoById")),
        @Result(column = "station_id", property = "stationId"),
        @Result(column = "station_id", property = "stationInfo",
            one = @One(select = "com.ht.cloud.dao.mapper.BStationMapper.selectById")),
        @Result(column = "satellite_id", property = "satelliteId"),
        @Result(column = "satellite_id", property = "satellite",
            one = @One(select = "com.ht.cloud.dao.mapper.BSatelliteMapper.selectById")),
        @Result(column = "scheduled_plan_id", property = "scheduledPlanId"),
        @Result(column = "scheduled_plan_id", property = "scheduledPlan",
            one = @One(select = "com.ht.cloud.dao.mapper.BTelemetryPlanMapper.selectById"))})
    @Select("SELECT b_data_transmission_task.* FROM  b_data_transmission_task  INNER JOIN b_telemetry_plan btp ON b_data_transmission_task.scheduled_plan_id = btp.id and btp.actual_start_time is null "
        + "   ${ew.customSqlSegment}")
    IPage<BDataTransmissionTask> queryDataTelemetryPlanPaging(Page<BDataTransmissionTask> page,
        @Param(Constants.WRAPPER) LambdaQueryWrapper<BDataTransmissionTask> wrapper);

}
