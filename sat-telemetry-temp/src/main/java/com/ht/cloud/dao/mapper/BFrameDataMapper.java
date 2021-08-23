package com.ht.cloud.dao.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.BFrameData;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-23
 */
@DS("tdengine")
public interface BFrameDataMapper extends BaseMapper<BFrameData> {

    @Update("create table if not exists b_frame_data_#{satelliteId} using b_frame_data tags(#{satelliteId})")
    void createSatelliteIdListPartitionTable(Long satelliteId);
    
    @Insert("insert into b_frame_data_#{satelliteId} values (#{insertTimeTamp},#{frameData},#{delayFlag},#{satelliteTimeTamp},#{isValid},#{stationId},#{telemetryPlanId})")
    Integer save(BFrameData ety);
    
    @Select("select "
        + "fd.id, "
        + "fd.frame_data, "
        + "fd.delay_flag, "
        + "fd.satellite_time, "
        + "fd.insert_time, "
        + "fd.satellite_id, "
        + "fd.is_valid, "
        + "(select dtp.id from b_telemetry_plan dtp where dtp.satellite_id = fd.satellite_id and  dtp.actual_start_time  <= fd.insert_time and dtp.actual_end_time  >= fd.insert_time "
        + ")   telemetry_plan_id "
        + "from  b_frame_data  fd  where  fd.satellite_id = #{satelliteId} and fd.id > #{lastId}  order by fd.id asc OFFSET 0 limit 10000")
    List<BFrameData> queryFrameData(Long satelliteId,Long lastId);
}
