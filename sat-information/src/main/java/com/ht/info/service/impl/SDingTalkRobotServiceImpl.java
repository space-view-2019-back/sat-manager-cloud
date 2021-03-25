package com.ht.info.service.impl;

import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.annotation.Resource;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.entity.SDingTalkRobot;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.vo.DingTalkMessage;
import com.ht.info.constant.RedisGlobalConstant;
import com.ht.info.dao.mapper.SDingTalkRobotMapper;
import com.ht.info.service.ISDingTalkRobotService;
import com.ht.info.utils.RobotHelperUtil;

import lombok.extern.slf4j.Slf4j;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author Wh
 * @since 2021-03-18
 */
@Service
@Slf4j
public class SDingTalkRobotServiceImpl extends ServiceImpl<SDingTalkRobotMapper, SDingTalkRobot> implements ISDingTalkRobotService {

	@Resource
	public RedisTemplate<String, Object> redisTemplate;
	
	@Autowired
	SDingTalkRobotMapper sDingTalkRobotMapper;
	
	/**
	 * 发送群消息到钉钉
	 */
	@Override
	public void sendDingTalkMessage(DingTalkMessage msg) {
		//待移走
		if(ObjectUtils.isEmpty(msg.getSatelliteId())
				|| StringUtils.isEmpty(msg.getTitle())
				|| StringUtils.isEmpty(msg.getContent())
				|| ObjectUtils.isEmpty(DingTalkLogEnum.getEntityByCode(msg.getType()))) {
			log.error("msg error  "+JSON.toJSONString(msg));
		}
		SDingTalkRobot robot = getSDingTalkRobot(msg);
		//没有闲置机器人,1S 后重新尝试匹配
		if(ObjectUtils.isEmpty(robot)) {
			try {
				Thread.sleep(1000);
			}catch (Exception e) {}
			sendDingTalkMessage(msg);
			return ;
		}
		try {
			RobotHelperUtil.sendMessageByMarkdown(msg, robot);
		}catch (Exception e) {
			log.error(JSON.toJSONString(robot));
			e.printStackTrace();
		}
	}
	
	/**
	 * 获取当前可以使用的机器人
	 * @param msg
	 * @return
	 */
	private SDingTalkRobot getSDingTalkRobot(DingTalkMessage msg) {
		List<SDingTalkRobot> robotList = getDingTalkRobot(msg.getSatelliteId(),msg.getLevel()) ;
		for (SDingTalkRobot robot : robotList) {
			String robotCountKey = String.format(RedisGlobalConstant.INFO_DING_TALK_ROBOT_MSG_COUNT, robot.getId());
			Long robotCount = redisTemplate.opsForValue().increment(robotCountKey);
			if(robotCount.equals(1L)) {
				redisTemplate.expire(robotCountKey, 1, TimeUnit.MINUTES);
				return robot;
			}
			//每分钟发送消息<19次
			if(robotCount <= 19) {
				redisTemplate.opsForValue().increment(robotCountKey);
				return robot;
			}
		}
		return null;
	}
	
	@SuppressWarnings("unchecked")
	private List<SDingTalkRobot> getDingTalkRobot(Long satelliteId,Integer level) {
		 String redisKey = String.format(RedisGlobalConstant.INFO_DING_TALK_ROBOT_SATELLITE_ID_LEVEL, satelliteId,level);
		 Object  robotObj =   redisTemplate.opsForValue().get(redisKey);
		 if(ObjectUtils.isEmpty(robotObj)) {
			 List<SDingTalkRobot> robotList =  sDingTalkRobotMapper.queryEnableDingTalkRobot(satelliteId, level);
			 redisTemplate.opsForValue().set(redisKey, robotList);
			 return robotList;
		 }
		 return (List<SDingTalkRobot>) robotObj;
	 }
}
