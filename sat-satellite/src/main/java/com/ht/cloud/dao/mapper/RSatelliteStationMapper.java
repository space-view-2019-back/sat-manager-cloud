package com.ht.cloud.dao.mapper;

import com.ht.cloud.bo.SatelliteStationBO;
import com.ht.cloud.entity.RSatelliteStation;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;


/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-01
 */
public interface RSatelliteStationMapper extends BaseMapper<RSatelliteStation> {

    List<SatelliteStationBO> getInfoBySatId(Long satelliteId);

    @Select("SELECT DISTINCT\n" +
            "  station_id\n" +
            "FROM\n" +
            "\tr_satellite_station \n" +
            "WHERE\n" +
            "  r_satellite_station.satellite_id = #{satelliteId}")
    List<Long> getStationIds(Long satelliteId);
}
