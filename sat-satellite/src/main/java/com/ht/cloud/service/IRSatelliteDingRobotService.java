package com.ht.cloud.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.RSatelliteDingRobot;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-16
 */
public interface IRSatelliteDingRobotService extends IService<RSatelliteDingRobot> {
	
	List<RSatelliteDingRobot> listSatelliteDingRobot(Long satelliteId,Long robotId);

    List<Long> querySatIds(Long robotId,Long satId);
}
