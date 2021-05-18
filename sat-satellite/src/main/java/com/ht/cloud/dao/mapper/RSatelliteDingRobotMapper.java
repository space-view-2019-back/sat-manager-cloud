package com.ht.cloud.dao.mapper;

import java.util.List;

import org.apache.ibatis.annotations.One;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.RSatelliteDingRobot;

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
        @Result(column = "ding_robot_id", property = "dingRobotId"),
        @Result(column = "ding_robot_id", property = "robotInfo",
                one = @One(select = "com.ht.cloud.dao.mapper.SDingTalkRobotMapper.selectById"))
	})
	@Select("select * from r_satellite_ding_robot where satellite_id = #{satelliteId}")
	List<RSatelliteDingRobot> listSatelliteDingRobot(@Param("satelliteId")  Long satelliteId);

}
