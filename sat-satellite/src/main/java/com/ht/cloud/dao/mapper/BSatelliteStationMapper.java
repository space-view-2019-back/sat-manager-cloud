package com.ht.cloud.dao.mapper;

import com.ht.cloud.bo.SatelliteStationBO;
import com.ht.cloud.entity.BSatelliteStation;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import java.util.List;


/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-01
 */
public interface BSatelliteStationMapper extends BaseMapper<BSatelliteStation> {

    List<SatelliteStationBO> getInfoBySatId(Long satelliteId);
}
