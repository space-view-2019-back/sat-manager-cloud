package com.ht.cloud.dao.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.BDingTalkRobot;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author Wh
 * @since 2021-03-18
 */
public interface BDingTalkRobotMapper extends BaseMapper<BDingTalkRobot> {

    List<BDingTalkRobot> queryEnableDingTalkRobot(@Param("satelliteId") Long satelliteId,
        @Param("level") Integer level,@Param("isTest") Boolean isTest);

}
