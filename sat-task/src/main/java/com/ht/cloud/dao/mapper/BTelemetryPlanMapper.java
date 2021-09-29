package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.entity.BTelemetryPlan;
import org.apache.ibatis.annotations.*;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2020-09-28
 */
public interface BTelemetryPlanMapper extends BaseMapper<BTelemetryPlan> {
    @Results({@Result(column = "caretaker_user_id", property = "caretakerUserId"),
        @Result(column = "caretaker_user_id", property = "caretakerUser",
            one = @One(select = "com.ht.cloud.dao.mapper.SUserMapper.getUserInfoById")),
        @Result(column = "satellite_id", property = "satelliteId"),
        @Result(column = "satellite_id", property = "satellite",
                one = @One(select = "com.ht.cloud.dao.mapper.BSatelliteMapper.selectById")),
        @Result(column = "receive_station_id", property = "receiveStationId"),
        @Result(column = "receive_station_id", property = "receiveStation",
            one = @One(select = "com.ht.cloud.dao.mapper.BStationMapper.selectById"))})
    @Select("select * from b_telemetry_plan ${ew.customSqlSegment}")
    IPage<BTelemetryPlan> listWithSatellitePaging(Page<BTelemetryPlan> page, @Param(Constants.WRAPPER) Wrapper<BTelemetryPlan> wrapper);
    
    @Results({@Result(column = "caretaker_user_id", property = "caretakerUserId"),
        @Result(column = "caretaker_user_id", property = "caretakerUser",
            one = @One(select = "com.ht.cloud.dao.mapper.SUserMapper.getUserInfoById")),
        @Result(column = "satellite_id", property = "satelliteId"),
        @Result(column = "satellite_id", property = "satellite",
                one = @One(select = "com.ht.cloud.dao.mapper.BSatelliteMapper.selectById")),
        @Result(column = "receive_station_id", property = "receiveStationId"),
        @Result(column = "receive_station_id", property = "receiveStation",
            one = @One(select = "com.ht.cloud.dao.mapper.BStationMapper.selectById"))})
    @Select("select * from b_telemetry_plan ${ew.customSqlSegment}")
    List<BTelemetryPlan> queryTelemetryPlan(@Param(Constants.WRAPPER) Wrapper<BTelemetryPlan> wrapper);
    
    void batchInsert(List<BTelemetryPlan> planList);
}
