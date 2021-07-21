package com.ht.cloud.service.impl;

import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.annotation.Resource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dao.mapper.BDingTalkRobotMapper;
import com.ht.cloud.entity.BDingTalkRobot;
import com.ht.cloud.service.IBDingTalkRobotService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.RobotHelperUtil;
import com.ht.cloud.utils.ServiceUtil;

import lombok.extern.slf4j.Slf4j;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author Wh
 * @since 2021-03-18
 */
@Service
@Slf4j
public class SDingTalkRobotServiceImpl extends ServiceImpl<BDingTalkRobotMapper, BDingTalkRobot>
    implements IBDingTalkRobotService {

    @Resource
    public RedisTemplate<String, Object> redisTemplate;
    
    @Autowired
    public BDingTalkRobotMapper dingTalkRobotMapper;

    /**
     * 发送群消息到钉钉 true 发送成功 false 失败
     */
    @Override
    public boolean sendDingTalkMessage(DingTalkMessage msg) {
        BDingTalkRobot robot = getSDingTalkRobot(msg);
        try {
            if (null == robot) {
//                log.error("未匹配到机器人 info: 卫星ID={}, 级别={}", msg.getSatelliteId(), msg.getLevel());
                return false;
            }
            /*log.debug("使用机器人{}【{}】 发送信息", robot.getRemark(), robot.getId());
            boolean isSendSuccess = RobotHelperUtil.sendMessageByMarkdown(msg, robot);
                              其他行为导致发送失败，不要计数 
            if (!isSendSuccess) {
                String robotCountKey =
                    String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_DING_TALK_ROBOT_MSG_COUNT, robot.getId());
                redisTemplate.opsForValue().decrement(robotCountKey);
            }*/
            return  RobotHelperUtil.sendMessageByMarkdown(msg, robot);
        } catch (Exception e) {
            log.error("{} info:{},{}", e.getMessage(), msg.getSatelliteId(), msg.getLevel());
        }
        return false;
    }

    /**
     * 获取当前可以使用的机器人
     * 
     * @param msg
     * @return
     */
    private synchronized BDingTalkRobot getSDingTalkRobot(DingTalkMessage msg) {
        List<BDingTalkRobot> robotList = getDingTalkRobot(msg.getSatelliteId(), msg.getLevel());
        for (BDingTalkRobot robot : robotList) {
            String robotCountKey =
                String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_DING_TALK_ROBOT_MSG_COUNT, robot.getId());
            Long robotCount = redisTemplate.opsForValue().increment(robotCountKey);
            if (robotCount.equals(1L)) {
                redisTemplate.expire(robotCountKey, 1, TimeUnit.MINUTES);
                return robot;
            }
            // 每分钟发送消息<20次
            if (robotCount <= 19) {
                return robot;
            }
            log.info("{} =====>>> {}", robotCountKey, robotCount);
        }
        return null;
    }

    private List<BDingTalkRobot> getDingTalkRobot(Long satelliteId, Integer level) {
        String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_DING_TALK_ROBOT_SATELLITE_ID_LEVEL,
            satelliteId, level);
        Object robotObj = redisTemplate.opsForValue().get(redisKey);
        if (ObjectUtils.isEmpty(robotObj)) {
            boolean isTestMode = ServiceUtil.util.isTest();
            List<BDingTalkRobot> robotList = dingTalkRobotMapper.queryEnableDingTalkRobot(satelliteId, level,isTestMode);
            redisTemplate.opsForValue().set(redisKey, JacksonUtil.toJsonString(robotList));
            return robotList;
        }
        return JacksonUtil.parseObject(robotObj.toString(), new TypeReference<List<BDingTalkRobot>>() {});
    }
}
