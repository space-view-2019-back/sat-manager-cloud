package com.ht.cloud.controller;

import java.util.Arrays;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.RSatelliteDingRobot;
import com.ht.cloud.entity.SDingTalkRobot;
import com.ht.cloud.service.IRSatelliteDingRobotService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISDingTalkRobotService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.DingTalkRobotVo;

@RestController
@RequestMapping("satelliteDingRobot")
public class SatelliteDingRobotController {

	@Autowired
	private IRSatelliteDingRobotService satelliteDingRobotService;

	@Autowired
	private ISDingTalkRobotService dingTalkRobotService;

	@Autowired
	private IRedisService redisService;

	/**
	 * 查询钉钉机器人分配情况
	 * 
	 * @param condition
	 * @param page
	 * @return
	 */
	@ResponseBody
	@RequestMapping(value = "/list", method = { RequestMethod.POST, RequestMethod.GET })
	public CommonResponse<IPage<DingTalkRobotVo>> list(String condition, String page) {
		Page<DingTalkRobotVo> pageInfo = JacksonUtil.parseObject(page, Page.class);
		LambdaQueryWrapper<DingTalkRobotVo> queryWrapper = Wrappers.lambdaQuery();
		if (StringUtils.isNotEmpty(condition)) {
			DingTalkRobotVo query = JacksonUtil.parseObject(condition, DingTalkRobotVo.class);
			queryWrapper.eq(ObjectUtils.isNotEmpty(query.getLevel()), DingTalkRobotVo::getLevel, query.getLevel())
					.eq(StringUtils.isNotEmpty(query.getSignKey()), DingTalkRobotVo::getSignKey, query.getSignKey())
					.eq(ObjectUtils.isNotEmpty(query.getStatus()), DingTalkRobotVo::getStatus, query.getStatus())
					.like(StringUtils.isNotEmpty(query.getRemark()), DingTalkRobotVo::getRemark, query.getRemark());
		}
		queryWrapper.orderByDesc(DingTalkRobotVo::getId);
		IPage<DingTalkRobotVo> queryList = satelliteDingRobotService.listWithDetailPaging(pageInfo, queryWrapper);
		return CommonResponse.success(queryList);
	}

	/**
	 * 添加或者修改钉钉机器人关联
	 * 
	 * @return
	 */
	@ResponseBody
	@RequestMapping(value = "/saveOrUpdate", method = { RequestMethod.POST, RequestMethod.GET })
	public CommonResponse<Object> saveOrUpdate(@RequestBody RSatelliteDingRobot[] data) {
		// 校验参数
		Long firstSatelliteId = null;
		for (RSatelliteDingRobot info : data) {
			if (ObjectUtils.isEmpty(info.getSatelliteId())) {
				return CommonResponse.validateError("satelliteId不能为空!");
			}
			if (ObjectUtils.isEmpty(info.getDingRobotId())) {
				return CommonResponse.validateError("dingRobotId不能为空!");
			}
			Object satellite = redisService.get(
					String.format(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE_ID, info.getSatelliteId().toString()));
			// 卫星不存在
			if (ObjectUtils.isEmpty(satellite)) {
				return CommonResponse.validateError("satelliteId不存在!");
			}
			// 检查机器人ID
			Integer count = dingTalkRobotService.lambdaQuery().eq(SDingTalkRobot::getId, info.getDingRobotId()).count();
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
