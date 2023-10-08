package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.model.entity.DCustomizedEnumerate23;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-20
 */
public interface DCustomizedEnumerate23Mapper extends BaseMapper<DCustomizedEnumerate23> {

    @Select("SELECT * from d_customized_enumerate_23 \n" +
            "where \n" +
            "label in ('BatteryStatus','DataTransmissionStatus','StartPointPosition','SatelliteAttitude','LightConditions')\n" +
            "and status = 1\n" +
            "and satellite_id = #{satelliteId}")
    List<DCustomizedEnumerate23> queryByAllLabel(Long satelliteId);
}
