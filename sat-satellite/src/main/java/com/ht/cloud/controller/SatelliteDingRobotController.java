package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BDingTalkRobot;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.RSatelliteDingRobot;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.JacksonUtil;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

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
    public CommonResponse<List<BDingTalkRobot>> list(@RequestParam(name = "satelliteId", required = false) Long satelliteId) {
        //无卫星id仅显示所有可用机器人
        //有卫星id显示所有可用机器人以及与卫星绑定的机器人
        List<BDingTalkRobot> robotList = new ArrayList<>();
            if (null != satelliteId){
                List<BDingTalkRobot> robots = dingTalkRobotService.list();
                for (BDingTalkRobot dingTalkRobot : robots) {
                    Long robotId = dingTalkRobot.getId();
                    //先添加与卫星绑定的机器人
                    List<RSatelliteDingRobot> satIds = satelliteDingRobotService.listSatelliteDingRobot(satelliteId,robotId);
                    if (satIds.size() > 0) {
                        dingTalkRobot.setIsBindSatellite(true);
                        robotList.add(dingTalkRobot);
                    }
                    //再添加未绑定卫星的机器人
                    List<RSatelliteDingRobot> satelliteDingRobots = satelliteDingRobotService.lambdaQuery().eq(RSatelliteDingRobot::getDingRobotId,dingTalkRobot.getId()).list();
                    if (satelliteDingRobots.size() == 0){
                        robotList.add(dingTalkRobot);
                    }
                }
            } else {
                //无卫星id,显示所有未被绑定卫星的机器人列表
                List<BDingTalkRobot> robots = dingTalkRobotService.list();
                for (BDingTalkRobot bDingTalkRobot : robots){
                    List<RSatelliteDingRobot> satelliteDingRobots = satelliteDingRobotService.lambdaQuery().eq(RSatelliteDingRobot::getDingRobotId,bDingTalkRobot.getId()).list();
                    if (satelliteDingRobots.size() == 0){
                        robotList.add(bDingTalkRobot);
                    }
                }
            }
        return CommonResponse.success(robotList);
    }

    /**
     * 添加或者修改钉钉机器人关联
     *
     * @return
     */
    @ResponseBody
    @RequestMapping(value = "/addRelation", method = {RequestMethod.POST, RequestMethod.GET})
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
//            Object satellite = redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, info.getSatelliteId().toString());
            BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, info.getSatelliteId()).one();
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
            // 移除关联
            if (ObjectUtils.isNotEmpty(firstSatelliteId)) {
                satelliteDingRobotService.lambdaUpdate().eq(RSatelliteDingRobot::getSatelliteId, firstSatelliteId).remove();
            }
        }
        List<RSatelliteDingRobot> satelliteDingRobotList = Arrays.asList(data);
        for (RSatelliteDingRobot rSatelliteDingRobot : satelliteDingRobotList) {
            satelliteDingRobotService.saveOrUpdate(rSatelliteDingRobot);
        }
        return CommonResponse.success();
    }

    /**
     * 移除某个一机器人与卫星的关联
     *
     * @return
     */
    @ResponseBody
    @RequestMapping(value = "/remove", method = {RequestMethod.POST, RequestMethod.GET})
    public CommonResponse<Object> remove(String data) {
        BSatellite satellite = JacksonUtil.parseObject(data, BSatellite.class);
        List<Long> robotIds = satellite.getRobotIds();
        if (null!= robotIds && robotIds.size() > 0) {
            for (Long robotId : robotIds) {
                satelliteDingRobotService.lambdaUpdate().eq(RSatelliteDingRobot::getDingRobotId, robotId)
                        .eq(RSatelliteDingRobot::getSatelliteId, satellite.getId()).remove();
            }
        } else {
            satelliteDingRobotService.lambdaUpdate().eq(RSatelliteDingRobot::getSatelliteId, satellite.getId()).remove();
        }
        return CommonResponse.success();
    }
}
