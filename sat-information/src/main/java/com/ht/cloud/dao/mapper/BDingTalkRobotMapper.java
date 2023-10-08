package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.model.entity.BDingTalkRobot;
import org.apache.ibatis.annotations.Param;

import java.util.List;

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
        @Param("type") String type,@Param("isTest") Boolean isTest);

}
