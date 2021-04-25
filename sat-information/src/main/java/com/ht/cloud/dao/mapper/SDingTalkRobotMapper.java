package com.ht.cloud.dao.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.SDingTalkRobot;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author Wh
 * @since 2021-03-18
 */
public interface SDingTalkRobotMapper extends BaseMapper<SDingTalkRobot> {

	List<SDingTalkRobot> queryEnableDingTalkRobot(@Param("satelliteId") Long satelliteId,
			@Param("level") Integer level);

}
