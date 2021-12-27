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

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.entity.BDingTalkRobot;
import com.ht.cloud.entity.RSatelliteDingRobot;
import com.ht.cloud.service.IBConstellationService;
import com.ht.cloud.service.IBDingTalkRobotService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IRSatelliteDingRobotService;
import com.ht.cloud.service.IRedisService;

@RestController
@RequestMapping("satelliteDingRobot")
public class SatelliteDingRobotController {

    @Autowired
    private IRSatelliteDingRobotService satelliteDingRobotService;

    @Autowired
    private IBDingTalkRobotService dingTalkRobotService;

    @Autowired
    private IRedisService redisService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IBConstellationService constellationService;

    /**
     * 查询与卫星ID关联的钉钉机器列表
     *
     * @param satelliteId 卫星ID
     * @return
     */
    @ResponseBody
    @RequestMapping(value = "/listRelation", method = {RequestMethod.POST, RequestMethod.GET})
    public CommonResponse<Object> list(@RequestParam Long satelliteId) {
        List<RSatelliteDingRobot> satelliteDingRobots = satelliteDingRobotService.lambdaQuery().eq(RSatelliteDingRobot::getSatelliteId,satelliteId).list();
        satelliteDingRobots.forEach(item->{
            item.setRobotInfo(dingTalkRobotService.getById(item.getDingRobotId()));
        });
        return CommonResponse.success(satelliteDingRobots);
    }

    /**
     * 添加或者修改钉钉机器人关联
     *
     * @return
     */
    @ResponseBody
    @RequestMapping(value = "/remove", method = {RequestMethod.POST, RequestMethod.GET})
    public CommonResponse<Object> addRelation(Long rRobotId) {
        if (ObjectUtils.isEmpty(rRobotId)) {
            return CommonResponse.validateError("dingRobotId 必须输入!");
        }
        RSatelliteDingRobot rBot = satelliteDingRobotService.lambdaQuery().eq(RSatelliteDingRobot::getId, rRobotId).one();
        if (ObjectUtils.isEmpty(rBot)) {
            return CommonResponse.validateError("dingRobotId不存在!");
        }
        // 移除关联
        satelliteDingRobotService.lambdaUpdate().eq(RSatelliteDingRobot::getId, rRobotId).remove();
        BDingTalkRobot robot = dingTalkRobotService.lambdaQuery().eq(BDingTalkRobot::getId, rBot.getDingRobotId()).one();
        if (ObjectUtils.isNotEmpty(robot)) {
            int count =  satelliteDingRobotService.lambdaQuery().eq(RSatelliteDingRobot::getDingRobotId, rBot.getDingRobotId()).count();
            if(count < 1) {
                dingTalkRobotService.lambdaUpdate().eq(BDingTalkRobot::getId, rBot.getDingRobotId()).remove();
            }
            clearRobotCache(rBot.getSatelliteId(),robot.getMsgTypes());
        }
        return CommonResponse.success();
    }
    
    
    private void  clearRobotCache(Long satelliteId ,String msgTypes) {
        String[] typeArray =  msgTypes.split(SystemGlobalConstant.COMMA);
        for (String type : typeArray) {
            if(StringUtils.isNotBlank(type)) {
                String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_DING_TALK_ROBOT_SATELLITE_ID_MSG_TYPE,
                    satelliteId, type);
                redisService.del(redisKey);
            }
        }
    }
}
