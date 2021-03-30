package com.ht.info.service.impl;

import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.annotation.Resource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.SDingTalkRobot;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.DingTalkMessage;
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
	public SDingTalkRobotMapper sDingTalkRobotMapper;
	
	/**
	 * 发送群消息到钉钉 true 发送成功 false 失败
	 */
	@Override
	public boolean sendDingTalkMessage(DingTalkMessage msg) {
		SDingTalkRobot robot = getSDingTalkRobot(msg);
		try {
			return RobotHelperUtil.sendMessageByMarkdown(msg, robot);
		}catch (Exception e) {
			log.error(JSON.toJSONString(robot));
			log.error(e.getMessage());
		}
		return false;
	}
	
	/**
	 * 获取当前可以使用的机器人
	 * @param msg
	 * @return
	 */
	private SDingTalkRobot getSDingTalkRobot(DingTalkMessage msg) {
		List<SDingTalkRobot> robotList = getDingTalkRobot(msg.getSatelliteId(),msg.getLevel()) ;
		for (SDingTalkRobot robot : robotList) {
			String robotCountKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_DING_TALK_ROBOT_MSG_COUNT, robot.getId());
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
	
	private List<SDingTalkRobot> getDingTalkRobot(Long satelliteId,Integer level) {
		 String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_DING_TALK_ROBOT_SATELLITE_ID_LEVEL, satelliteId,level);
		 Object robotObj =   redisTemplate.opsForValue().get(redisKey);
		 if(ObjectUtils.isEmpty(robotObj)) {
			 List<SDingTalkRobot> robotList =  sDingTalkRobotMapper.queryEnableDingTalkRobot(satelliteId, level);
			 redisTemplate.opsForValue().set(redisKey,JacksonUtil.toJsonString(robotList));
			 return robotList;
		 }
		 return JacksonUtil.parseObject(robotObj.toString(), new TypeReference<List<SDingTalkRobot>>() {});
	}
}
