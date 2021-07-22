package com.ht.cloud.controller;

import java.util.Arrays;
import java.util.List;

import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.RSatelliteDingRobot;
import com.ht.cloud.entity.BDingTalkRobot;
import com.ht.cloud.service.IRSatelliteDingRobotService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.IBDingTalkRobotService;

@RestController
@RequestMapping("satelliteDingRobot")
public class SatelliteDingRobotController {

	@Autowired
	private IRSatelliteDingRobotService satelliteDingRobotService;

	@Autowired
	private IBDingTalkRobotService dingTalkRobotService;

	@Autowired
	private IRedisService redisService;
	
	
	/**
	 * 查询与卫星ID关联的钉钉机器列表
	 * @param satelliteId  卫星ID
	 * @return
	 */
	@ResponseBody
	@RequestMapping(value = "/listRelation", method = { RequestMethod.POST, RequestMethod.GET })
	public CommonResponse<List<RSatelliteDingRobot>> list(@RequestParam(name = "satelliteId",required = false) Long satelliteId) {
		return CommonResponse.success(satelliteDingRobotService.listSatelliteDingRobot(satelliteId));
	}

	/**
	 * 添加或者修改钉钉机器人关联
	 * 
	 * @return
	 */
	@ResponseBody
	@RequestMapping(value = "/addRelation", method = { RequestMethod.POST, RequestMethod.GET })
	public CommonResponse<Object> addRelation(@RequestBody RSatelliteDingRobot[] data) {
		// 校验参数
		Long firstSatelliteId = null;
		for (RSatelliteDingRobot info : data) {
			if (ObjectUtils.isEmpty(info.getSatelliteId())) {
				return CommonResponse.validateError("satelliteId不能为空!");
			}
			if (ObjectUtils.isEmpty(info.getDingRobotId())) {
				return CommonResponse.validateError("dingRobotId不能为空!");
			}
			Object satellite = redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, info.getSatelliteId().toString());
			// 卫星不存在
			if (ObjectUtils.isEmpty(satellite)) {
				return CommonResponse.validateError("satelliteId不存在!");
			}
			// 检查机器人ID
			Integer count = dingTalkRobotService.lambdaQuery().eq(BDingTalkRobot::getId, info.getDingRobotId()).count();
			if (count < 1) {
				return CommonResponse.validateError("dingRobotId不存在!");
			}
			firstSatelliteId = info.getSatelliteId();
		}
		// 移除关联
		if (ObjectUtils.isNotEmpty(firstSatelliteId)) {
			satelliteDingRobotService.lambdaUpdate().eq(RSatelliteDingRobot::getSatelliteId, firstSatelliteId).remove();
		}
		satelliteDingRobotService.saveBatch(Arrays.asList(data));
		return CommonResponse.success();
	}

	/**
	 * 移除某个一机器人与卫星的关联
	 * 
	 * @return
	 */
	@ResponseBody
	@RequestMapping(value = "/remove", method = { RequestMethod.POST, RequestMethod.GET })
	public CommonResponse<Object> remove(@RequestBody RSatelliteDingRobot data) {
		if (ObjectUtils.isEmpty(data.getId())) {
			return CommonResponse.validateError("id不存在!");
		}
		satelliteDingRobotService.lambdaUpdate().eq(RSatelliteDingRobot::getId, data.getId()).remove();
		return CommonResponse.success();
	}

}
