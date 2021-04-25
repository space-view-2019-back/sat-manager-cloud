package com.ht.cloud.dao.mapper;

import org.apache.ibatis.annotations.One;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.entity.RSatelliteDingRobot;
import com.ht.cloud.vo.DingTalkRobotVo;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-16
 */
public interface RSatelliteDingRobotMapper extends BaseMapper<RSatelliteDingRobot> {
	
	@Results({
        @Result(column = "satellite_id", property = "satelliteId"),
        @Result(column = "satellite_id", property = "satellite",
                one = @One(select = "com.ht.cloud.dao.mapper.BSatelliteMapper.selectById"))
	})
	@Select("select rsdr.*,sdlr.remark,sdlr.level,sdlr.webhook,sdlr.status,sdlr.sign_key from s_ding_talk_robot sdlr inner join r_satellite_ding_robot rsdr on sdlr.id = rsdr.ding_robot_id ${ew.customSqlSegment}")
	IPage<DingTalkRobotVo> listWithDetailPaging(Page<DingTalkRobotVo> pageInfo,
			@Param(Constants.WRAPPER)  LambdaQueryWrapper<DingTalkRobotVo> queryWrapper);

}
