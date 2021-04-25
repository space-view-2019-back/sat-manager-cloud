package com.ht.cloud.service;

import com.ht.cloud.entity.RSatelliteDingRobot;
import com.ht.cloud.vo.DingTalkRobotVo;

import org.springframework.beans.factory.annotation.Autowired;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-16
 */
public interface IRSatelliteDingRobotService extends IService<RSatelliteDingRobot> {
	
	IPage<DingTalkRobotVo> listWithDetailPaging(Page<DingTalkRobotVo> pageInfo,
			LambdaQueryWrapper<DingTalkRobotVo> queryWrapper);

}
