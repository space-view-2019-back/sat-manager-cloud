package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.thread.ThreadUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.dao.mapper.BDingTalkRobotMapper;
import com.ht.cloud.model.bo.DingTalkMessage;
import com.ht.cloud.model.entity.BDingTalkRobot;
import com.ht.cloud.service.IBDingTalkRobotService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.RobotHelperUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StrUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import java.util.List;
import java.util.concurrent.TimeUnit;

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
    public void sendDingTalkMessage(DingTalkMessage msg) {
        BDingTalkRobot robot = getSDingTalkRobot(msg);
        try {
            if (null == robot) {
                /*没有匹配到机器人，休眠等待重发*/
                ThreadUtil.safeSleep(3000);
                log.info("未匹配到机器人 延时3S 卫星ID={}, 级别={}", msg.getSatelliteId(), msg.getLevel());
                sendDingTalkMessage(msg);
                return;
            } else if (StrUtil.isEmpty(robot.getWebhook())) {
                log.info("未配置机器人，直接跳过。内容：{}", JacksonUtil.toJsonString(msg));
                return;
            }
            boolean isSendSuccess = RobotHelperUtil.sendMessageByMarkdown(msg, robot);
            if (!isSendSuccess) {
                // 发送失败，寻找新的机器人匹配发送
                log.info("发送失败，寻找新的机器人匹配发送,卫星ID{}==级别{}", msg.getSatelliteId(), msg.getLevel());
                ThreadUtil.safeSleep(100);
                sendDingTalkMessage(msg);
                return;
            }
        } catch (Exception e) {
            log.error("发送失败， info:{},数据：{}", e.getMessage(), JacksonUtil.toJsonString(msg));
        }
    }

    /**
     * 获取当前可以使用的机器人
     *
     * @param msg
     * @return
     */
    private synchronized BDingTalkRobot getSDingTalkRobot(DingTalkMessage msg) {
        List<BDingTalkRobot> robotList = getDingTalkRobot(msg.getSatelliteId(), msg.getType());
        if (CollectionUtil.isEmpty(robotList)) {
            return new BDingTalkRobot();
        }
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

    private List<BDingTalkRobot> getDingTalkRobot(Long satelliteId, Integer type) {
        String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_DING_TALK_ROBOT_SATELLITE_ID_MSG_TYPE,
                satelliteId, type);
        Object robotObj = redisTemplate.opsForValue().get(redisKey);
        if (ObjectUtils.isEmpty(robotObj)) {
            boolean isTestMode = ServiceUtil.instance.isTest();
            String queryType = String.format(SystemGlobalConstant.COMMA_FMT, type);
            List<BDingTalkRobot> robotList = dingTalkRobotMapper.queryEnableDingTalkRobot(satelliteId, queryType, isTestMode);
            long timeout = 60 * 24; // 存放1天
            if (CollectionUtil.isEmpty(robotList)) {
                timeout = 2;
            }
            redisTemplate.opsForValue().set(redisKey, JacksonUtil.toJsonString(robotList), timeout, TimeUnit.MINUTES);
            return robotList;
        }
        return JacksonUtil.parseObject(robotObj.toString(), new TypeReference<List<BDingTalkRobot>>() {
        });
    }
}
