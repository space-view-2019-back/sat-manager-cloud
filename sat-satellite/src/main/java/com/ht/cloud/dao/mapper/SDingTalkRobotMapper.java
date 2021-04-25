package com.ht.cloud.dao.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.entity.SDingTalkRobot;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author Wh
 * @since 2021-03-18
 */
public interface SDingTalkRobotMapper extends BaseMapper<SDingTalkRobot> {

	@Select("select * from s_ding_talk_robot ${ew.customSqlSegment}")
	IPage<SDingTalkRobot> listWithDetailPaging(Page<SDingTalkRobot> pageInfo,
			@Param(Constants.WRAPPER) LambdaQueryWrapper<SDingTalkRobot> queryWrapper);
	
}
