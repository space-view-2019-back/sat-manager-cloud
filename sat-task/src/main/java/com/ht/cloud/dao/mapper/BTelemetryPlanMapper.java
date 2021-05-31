package com.ht.cloud.dao.mapper;

import java.util.List;

import org.apache.ibatis.annotations.One;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.vo.QueryTelemetryPlanVo;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2020-09-28
 */
public interface BTelemetryPlanMapper extends BaseMapper<BTelemetryPlan> {
    @Results({
            @Result(column = "satellite_id", property = "satelliteId"),
            @Result(column = "satellite_id", property = "satellite",
                    one = @One(select = "com.ht.cloud.dao.mapper.BSatelliteMapper.selectById"))
    })
    @Select("select * from b_telemetry_plan ${ew.customSqlSegment}")
    List<BTelemetryPlan> listWithSatellite(@Param(Constants.WRAPPER) Wrapper<BTelemetryPlan> wrapper);

    @Results({
            @Result(column = "satellite_id", property = "satelliteId"),
            @Result(column = "satellite_id", property = "satellite",
                    one = @One(select = "com.ht.cloud.dao.mapper.BSatelliteMapper.selectById"))
    })
    @Select("select * from b_telemetry_plan ${ew.customSqlSegment}")
    IPage<BTelemetryPlan> listWithSatellitePaging(Page<BTelemetryPlan> page, @Param(Constants.WRAPPER) Wrapper<BTelemetryPlan> wrapper);
    
	IPage<BTelemetryPlan> queryDataTelemetryPlanPaging(Page<BTelemetryPlan> page, @Param("query") QueryTelemetryPlanVo  query);

    List<BTelemetryPlan> queryTaskBySatId(Long satelliteId);
}
