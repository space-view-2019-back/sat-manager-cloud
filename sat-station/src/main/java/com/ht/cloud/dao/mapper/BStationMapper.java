package com.ht.cloud.dao.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.vo.StationVo;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author wh
 * @since 2021-03-26
 */
public interface BStationMapper extends BaseMapper<BStation> {

    List<StationVo> list(@Param("satelliteId") Long satelliteId);

    @Select("SELECT id from b_telemetry_plan  where  satellite_id = #{satelliteId}  and actual_start_time is not null and actual_end_time is null order by actual_start_time desc  limit 1")
    Long getTelemetryPlanId(@Param("satelliteId") Long satelliteId);

    @Select("SELECT id from b_station  where  bit_mark = #{bitMark}")
    Long getStationIdByMark(@Param("bitMark") String bitMark);
    
    @Select("SELECT receive_station_id from b_telemetry_plan  where  id = #{telemetryPlanId}")
    Long getStationId(@Param("telemetryPlanId") Long telemetryPlanId);

    @Select("select array_to_string(array_agg(ur.user_id),',')"
        + " from r_user_role ur where "
        + " ur.role_id in( select "
            + "distinct(rp.role_id) from "
        + " r_role_permission rp ,s_permission sp where "
        + " sp.permission_code in('sendDirectly','manage')"
        + "and rp.permission_id = sp.id)")
    String getSendDirectlyUser();

}
