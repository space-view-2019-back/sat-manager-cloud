package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.collection.CollectionUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.entity.BDingTalkRobot;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.RSatelliteDingRobot;
import com.ht.cloud.model.entity.SServiceLog;
import com.ht.cloud.model.enums.DingTalkLogEnum;
import com.ht.cloud.model.enums.ServiceLogTypeEnum;
import com.ht.cloud.model.vo.DingTalkMessageTypeVO;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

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
    @RequestMapping(value = "/list", method = {RequestMethod.POST, RequestMethod.GET})
    @SaCheckPermission(value = "satelliteManagement:display")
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

    @ResponseBody
    @RequestMapping(value = "/msgTypeList", method = {RequestMethod.POST, RequestMethod.GET})
    @SaCheckPermission(value = "satelliteManagement:display")
    public CommonResponse<Object> msgTypeList() {
        List<DingTalkMessageTypeVO> list = new ArrayList<>();
        for (DingTalkLogEnum enums : DingTalkLogEnum.values()) {
            list.add(new DingTalkMessageTypeVO(enums.getValue(), enums.getDesc()));
        }
        return CommonResponse.success(list);
    }

    /**
     * 添加或者修改钉钉机器人
     *
     * @return
     */
    @ResponseBody
    @RequestMapping(value = "/saveOrUpdate", method = {RequestMethod.POST, RequestMethod.GET})
    @SaCheckPermission(value = "satelliteManagement:display")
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
        if (StringUtils.isEmpty(data.getMsgTypes())) {
            return CommonResponse.validateError("msgTypes不能为空!");
        }
        boolean isAdd = ObjectUtils.isEmpty(data.getId());
        if (!isAdd && ObjectUtils.isEmpty(data.getStatus())) {
            return CommonResponse.validateError("status不能为空!");
        }
        if (isAdd) {
            data.setStatus(true);
        }
        String[] typeArray = data.getMsgTypes().split(SystemGlobalConstant.COMMA);
        for (String type : typeArray) {
            if (StringUtils.isNotBlank(type) && null == DingTalkLogEnum.getEntityByCode(Integer.valueOf(type))) {
                return CommonResponse.validateError("msgTypes错误! " + type);
            }
        }
        String end = data.getMsgTypes().substring(data.getMsgTypes().length() - 1);
        if (!SystemGlobalConstant.COMMA.equals(end)) {
            String queryType = String.format(SystemGlobalConstant.COMMA_FMT, data.getMsgTypes());
            data.setMsgTypes(queryType);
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
        List<RSatelliteDingRobot> rLIst = satelliteDingRobotService.lambdaQuery().select(RSatelliteDingRobot::getSatelliteId).eq(RSatelliteDingRobot::getDingRobotId, data.getId()).list();
        if (CollectionUtil.isNotEmpty(rLIst)) {
            rLIst.forEach(item -> {
                clearRobotCache(item.getSatelliteId(), data.getMsgTypes());
            });
        }
        return CommonResponse.success();
    }

    private void clearRobotCache(Long satelliteId, String msgTypes) {
        String[] typeArray = msgTypes.split(SystemGlobalConstant.COMMA);
        for (String type : typeArray) {
            if (StringUtils.isNotBlank(type)) {
                String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_DING_TALK_ROBOT_SATELLITE_ID_MSG_TYPE,
                        satelliteId, type);
                redisService.del(redisKey);
            }
        }
    }

    /**
     * 移除机器人
     *
     * @return
     */
    @ResponseBody
    @RequestMapping(value = "/remove", method = {RequestMethod.POST, RequestMethod.GET})
    @SaCheckPermission(value = "satelliteManagement:display")
    public CommonResponse<Object> remove(@RequestParam Long rRobotId) {
        if (ObjectUtils.isEmpty(rRobotId)) {
            return CommonResponse.validateError("id不能为空!");
        }
        BDingTalkRobot dbEty = dingTalkRobotService.lambdaQuery().eq(BDingTalkRobot::getId, rRobotId).one();
        if (ObjectUtils.isEmpty(dbEty)) {
            return CommonResponse.validateError("id 不存在!");
        }
        // 移除关联表数据
        satelliteDingRobotService.lambdaUpdate().eq(RSatelliteDingRobot::getDingRobotId, rRobotId).remove();
        dingTalkRobotService.removeById(rRobotId);
        clearRobotCache(dbEty.getSatelliteId(), dbEty.getMsgTypes());
        // 推送至日志MQ
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.SATELLITE_ROBOT_REMOVE, dbEty,
                dbEty.getId(), dbEty.getSatelliteId());
        rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        return CommonResponse.success();
    }

}
