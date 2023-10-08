package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.model.entity.BDingTalkRobot;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author Wh
 * @since 2021-03-18
 */
public interface BDingTalkRobotMapper extends BaseMapper<BDingTalkRobot> {

    @Select("select * from b_ding_talk_robot ${ew.customSqlSegment}")
    IPage<BDingTalkRobot> listWithDetailPaging(Page<BDingTalkRobot> pageInfo,
                                               @Param(Constants.WRAPPER) LambdaQueryWrapper<BDingTalkRobot> queryWrapper);

}
