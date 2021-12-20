package com.ht.cloud.controller;

import java.util.List;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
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
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BDingTalkRobot;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.RSatelliteDingRobot;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.service.IBDingTalkRobotService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IRSatelliteDingRobotService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceLogUtil;

import cn.hutool.core.collection.CollectionUtil;

@RestController
@RequestMapping("dingRobot")
public class DingRobotController {

	@Autowired
	private IBDingTalkRobotService dingTalkRobotService;
	
	@Autowired
    private IRedisService redisService;

	@Autowired
	private IRSatelliteDingRobotService satelliteDingRobotService;
	
	@Autowired
    private RocketMQService rocketMQService;
	
	@Autowired
	private IBSatelliteService satelliteService;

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
	    if (ObjectUtils.isEmpty(data.getSatelliteId())) {
            return CommonResponse.validateError("请选择卫星ID");
        }
	    BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, data.getSatelliteId()).one();
	    // 卫星不存在
        if (ObjectUtils.isEmpty(satellite)) {
            return CommonResponse.validateError("satelliteId不存在!");
        }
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
		// 推送至日志MQ
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.SATELLITE_ROBOT_MANAGE, data,
            data.getId(), data.getSatelliteId());
        rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
		dingTalkRobotService.saveOrUpdate(data);
		if (isAdd) {
		    RSatelliteDingRobot rRobot = new RSatelliteDingRobot();
            rRobot.setDingRobotId(data.getId());
            rRobot.setSatelliteId(data.getSatelliteId());
            satelliteDingRobotService.save(rRobot);
        }
		List<RSatelliteDingRobot> rLIst =  satelliteDingRobotService.lambdaQuery().select(RSatelliteDingRobot::getSatelliteId).eq(RSatelliteDingRobot::getDingRobotId,data.getId()).list();
		if(CollectionUtil.isNotEmpty(rLIst)) {
		    rLIst.forEach(item->{
	            clearRobotCache(item.getSatelliteId(),data.getLevel());
	        }); 
		}
		return CommonResponse.success();
	}
	
	private void  clearRobotCache(Long satelliteId ,Integer level) {
	    String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_DING_TALK_ROBOT_SATELLITE_ID_LEVEL,
	        satelliteId, level);
	    redisService.del(redisKey);
	}

	/**
	 * 移除机器人
	 * 
	 * @return
	 */
	@ResponseBody
	@RequestMapping(value = "/remove", method = { RequestMethod.POST, RequestMethod.GET })
	public CommonResponse<Object> remove(@RequestParam Long rRobotId ) {
		if (ObjectUtils.isEmpty(rRobotId )) {
			return CommonResponse.validateError("id不能为空!");
		}
		BDingTalkRobot dbEty = dingTalkRobotService.lambdaQuery().eq(BDingTalkRobot::getId, rRobotId ).one();
		if (ObjectUtils.isEmpty(dbEty)) {
			return CommonResponse.validateError("id 不存在!");
		}
		// 移除关联表数据
		satelliteDingRobotService.lambdaUpdate().eq(RSatelliteDingRobot::getDingRobotId, rRobotId ).remove();
		dingTalkRobotService.removeById(rRobotId);
		clearRobotCache(dbEty.getSatelliteId(),dbEty.getLevel());
		// 推送至日志MQ
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.SATELLITE_ROBOT_REMOVE, dbEty,
            dbEty.getId(), dbEty.getSatelliteId());
        rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
		return CommonResponse.success();
	}

}
