package com.ht.cloud.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.RSatelliteDingRobotMapper;
import com.ht.cloud.entity.RSatelliteDingRobot;
import com.ht.cloud.service.IRSatelliteDingRobotService;
import com.ht.cloud.vo.DingTalkRobotVo;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-16
 */
@Service
public class RSatelliteDingRobotServiceImpl extends ServiceImpl<RSatelliteDingRobotMapper, RSatelliteDingRobot> implements IRSatelliteDingRobotService {
	@Autowired
	private RSatelliteDingRobotMapper satelliteDingRobotMapper;
	
	@Override
	public IPage<DingTalkRobotVo> listWithDetailPaging(Page<DingTalkRobotVo> pageInfo,
			LambdaQueryWrapper<DingTalkRobotVo> queryWrapper) {
		return satelliteDingRobotMapper.listWithDetailPaging(pageInfo, queryWrapper);
	}

}
