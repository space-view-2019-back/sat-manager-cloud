package com.ht.cloud.controller;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.RSatelliteDingRobot;
import com.ht.cloud.entity.BDingTalkRobot;
import com.ht.cloud.service.IRSatelliteDingRobotService;
import com.ht.cloud.service.IBDingTalkRobotService;
import com.ht.cloud.utils.JacksonUtil;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("dingRobot")
public class DingRobotController {

	@Autowired
	private IBDingTalkRobotService dingTalkRobotService;

	@Autowired
	private IRSatelliteDingRobotService satelliteDingRobotService;

	/**
	 * 查询钉钉机器人
	 * 
	 * @param condition
	 * @param page
	 * @return
	 */
	@ResponseBody
	@RequestMapping(value = "/list", method = { RequestMethod.POST, RequestMethod.GET })
	public CommonResponse<IPage<BDingTalkRobot>> list(String condition, String page) {
		Page<BDingTalkRobot> pageInfo = JacksonUtil.parseObject(page, Page.class);
		LambdaQueryWrapper<BDingTalkRobot> queryWrapper = Wrappers.lambdaQuery();
		if (StringUtils.isNotEmpty(condition)) {
			BDingTalkRobot query = JacksonUtil.parseObject(condition, BDingTalkRobot.class);
			queryWrapper.eq(ObjectUtils.isNotEmpty(query.getLevel()), BDingTalkRobot::getLevel, query.getLevel())
					.eq(StringUtils.isNotEmpty(query.getSignKey()), BDingTalkRobot::getSignKey, query.getSignKey())
					.eq(ObjectUtils.isNotEmpty(query.getStatus()), BDingTalkRobot::getStatus, query.getStatus())
					.like(StringUtils.isNotEmpty(query.getRemark()), BDingTalkRobot::getRemark, query.getRemark());
		}
		queryWrapper.orderByDesc(BDingTalkRobot::getId);
		IPage<BDingTalkRobot> queryList = dingTalkRobotService.listWithDetailPaging(pageInfo, queryWrapper);
		return CommonResponse.success(queryList);
	}

	/**
	 * 添加或者修改钉钉机器人
	 * 
	 * @return
	 */
	@ResponseBody
	@RequestMapping(value = "/saveOrUpdate", method = { RequestMethod.POST, RequestMethod.GET })
	public CommonResponse<Object> saveOrUpdate(@RequestParam String condition) {
	    BDingTalkRobot data = JacksonUtil.parseObject(condition, BDingTalkRobot.class);
		if (StringUtils.isEmpty(data.getSignKey())) {
			return CommonResponse.validateError("signKey不能为空!");
		}
		if (StringUtils.isEmpty(data.getWebhook())) {
			return CommonResponse.validateError("webhook不能为空!");
		}
		if (StringUtils.isEmpty(data.getRemark())) {
			return CommonResponse.validateError("remark不能为空!");
		}
		if (ObjectUtils.isEmpty(data.getLevel())) {
			return CommonResponse.validateError("level不能为空!");
		}
		boolean isAdd = ObjectUtils.isEmpty(data.getId());
		if (!isAdd && ObjectUtils.isEmpty(data.getStatus())) {
			return CommonResponse.validateError("status不能为空!");
		}
		if (isAdd) {
			data.setStatus(true);
		}
		dingTalkRobotService.saveOrUpdate(data);
		return CommonResponse.success();
	}

	/**
	 * 移除机器人
	 * 
	 * @return
	 */
	@ResponseBody
	@RequestMapping(value = "/remove", method = { RequestMethod.POST, RequestMethod.GET })
	public CommonResponse<Object> remove(@RequestParam Long id) {
		if (ObjectUtils.isEmpty(id)) {
			return CommonResponse.validateError("id不能为空!");
		}
		BDingTalkRobot dbEty = dingTalkRobotService.lambdaQuery().eq(BDingTalkRobot::getId, id).one();
		if (ObjectUtils.isEmpty(dbEty)) {
			CommonResponse.validateError("id 不存在!");
		}
		// 移除关联表数据
		satelliteDingRobotService.lambdaUpdate().eq(RSatelliteDingRobot::getDingRobotId, id).remove();
		dingTalkRobotService.removeById(id);
		return CommonResponse.success();
	}

}
