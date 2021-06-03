package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.SServiceLogBO;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.vo.QueryServiceLogVo;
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


	List<SServiceLogBO> queryLogByCondition(Page<SServiceLogBO>page, @Param("query") QueryServiceLogVo query);


}
