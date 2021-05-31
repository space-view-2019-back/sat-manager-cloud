package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.SServiceLogBO;
import com.ht.cloud.entity.SServiceLog;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-19
 */
public interface  ServiceLogMapper extends BaseMapper<SServiceLog> {

	@Select("select * from s_service_log  ${ew.customSqlSegment}")
	IPage<SServiceLog> listWithDetailPaging(Page<SServiceLog> pageInfo,
											@Param(Constants.WRAPPER) LambdaQueryWrapper<SServiceLog> queryWrapper);


	List<SServiceLogBO> queryLogByCondition(Number type,Long typeInfo, LocalDateTime startTime, LocalDateTime endTime, Long satelliteId,Long userId);

	@Select("SELECT\n" +
			"\ts_service_log.*,\n" +
			"\t b_satellite.en_name\n" +
			"FROM\n" +
			"\ts_service_log,\n" +
			"\tb_satellite \n" +
			"WHERE\n" +
			"\ts_service_log.TYPE IN ( 501, 601 ) \n" +
			"\tAND s_service_log.satellite_id = b_satellite.\"id\"\n" +
			"\tand b_satellite.\"id\" = #{satelliteId}\n" +
			"ORDER BY\n" +
			"\tinsert_time ASC")
    List<SServiceLog> keyMessages(Long satelliteId);
}
