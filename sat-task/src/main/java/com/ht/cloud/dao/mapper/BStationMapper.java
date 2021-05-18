package com.ht.cloud.dao.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.vo.StationDetailInfoVo;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author wh
 * @since 2021-03-26
 */
public interface BStationMapper extends BaseMapper<BStation> {

	@Select("select bs.id, bs.name, rs.function  from b_station bs inner join r_station_detail rs "
			+ " on bs.id = rs.station_id where bs.id = #{stationId} and bs.status = true")
	List<StationDetailInfoVo> getStationDetailInfo(Long stationId);

}
