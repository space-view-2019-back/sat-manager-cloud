package com.ht.cloud.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.RSatelliteDingRobotMapper;
import com.ht.cloud.entity.RSatelliteDingRobot;
import com.ht.cloud.service.IRSatelliteDingRobotService;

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
	public List<RSatelliteDingRobot> listSatelliteDingRobot(Long satelliteId,Long robotId) {
		return satelliteDingRobotMapper.listSatelliteDingRobot(satelliteId,robotId);
	}

	@Override
	public List<Long> querySatIds(Long robotId,Long satId) {
		return satelliteDingRobotMapper.querySatIds(robotId,satId);
	}

}
