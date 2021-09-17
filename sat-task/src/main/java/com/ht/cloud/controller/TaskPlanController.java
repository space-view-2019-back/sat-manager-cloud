package com.ht.cloud.controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.annotation.Resource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.enums.TaskTypeEnum;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.QueryTelemetryPlanVo;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2020-06-29
 **/
@Slf4j
@RestController
@RequestMapping("/taskPlan")
public class TaskPlanController {
    @Autowired
    private IBTelemetryPlanService telemetryPlanService;
    
    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;

    @Resource
    private IRedisService redisService;

    /**
     * 查询数传、测控、成像等任务列表
     *
     * @param condition 查询条件
     */
    @ResponseBody
    @PostMapping("/list")
    public CommonResponse<?> list(@RequestBody QueryTelemetryPlanVo condition) {
        List<Object> result = new ArrayList<>();

        /* 获取查询条件 */
        Integer missionType = condition.getMissionType();
        Long satelliteId = condition.getSatelliteId();
        List<Long> satelliteIds = condition.getSatelliteIds();
        LocalDateTime startTime = condition.getStartTime();
        LocalDateTime endTime = condition.getEndTime();
        Long stationId = condition.getStationId();
        Boolean isPass = condition.getIsPass();

        /* 入参校验 */
        List<Integer> resultMissionType;
        if (ObjectUtil.isNull(missionType)) {
            resultMissionType = Arrays.asList(1, 2);
        } else {
            resultMissionType = Collections.singletonList(missionType);
        }
        
        /* 获取测控圈次 */
        if (resultMissionType.contains(TaskTypeEnum.TELEMETRY_PLAN.getType())) {
            LambdaQueryWrapper<BTelemetryPlan> queryWrapper = Wrappers.lambdaQuery();
            queryWrapper.ge(ObjectUtil.isNotNull(startTime), BTelemetryPlan::getScheduledStartTime, startTime)
                    .le(ObjectUtil.isNotNull(endTime), BTelemetryPlan::getScheduledEndTime, endTime)
                    .eq(ObjectUtil.isNotNull(stationId), BTelemetryPlan::getStationId, stationId)
                    .eq(ObjectUtil.isNotNull(satelliteId), BTelemetryPlan::getSatelliteId, satelliteId)
                    .in(CollectionUtil.isNotEmpty(satelliteIds), BTelemetryPlan::getSatelliteId, satelliteIds)
                    .orderByDesc(BTelemetryPlan::getScheduledStartTime);

            /* 筛选是否已过境圈次 */
            if (ObjectUtil.isNotNull(isPass)) {
                if (isPass) {
                    queryWrapper.isNotNull(BTelemetryPlan::getActualEndTime);
                } else {
                    queryWrapper.isNull(BTelemetryPlan::getActualStartTime);
                }
            }

            /* 将计划加入返回结果中 */
            telemetryPlanService.queryTelemetryPlan(queryWrapper).forEach(item -> {
                /* 有地面站的同时设置地面站运营商信息 */
                if (null != item.getStationId()) {
                    Object providerJson = redisService.hGet(RedisGlobalConstant.HASH_SMC_TASK_STATION_PROVIDER, item.getStationId().toString());
                    try {
                        item.setProvider(JacksonUtil.parseObject(providerJson.toString(), BProvider.class));
                    } catch (Exception e) {
                        log.error(e.getMessage(), e);
                    }
                }
                result.add(item);
            });
        }
        
        if(resultMissionType.contains(TaskTypeEnum.DATA_TRANSMISSION_TASK.getType())) {
            LambdaQueryWrapper<BDataTransmissionTask> queryWrapper = Wrappers.lambdaQuery();
            queryWrapper.ge(ObjectUtil.isNotNull(startTime), BDataTransmissionTask::getScheduledStartTime, startTime)
                    .le(ObjectUtil.isNotNull(endTime), BDataTransmissionTask::getScheduledEndTime, endTime)
                    .eq(ObjectUtil.isNotNull(stationId), BDataTransmissionTask::getStationId, stationId)
                    .eq(ObjectUtil.isNotNull(satelliteId), BDataTransmissionTask::getSatelliteId, satelliteId)
                    .in(CollectionUtil.isNotEmpty(satelliteIds), BDataTransmissionTask::getSatelliteId, satelliteIds)
                    .orderByDesc(BDataTransmissionTask::getScheduledStartTime);

            /* 筛选是否已过境圈次 */
            if (ObjectUtil.isNotNull(isPass)) {
                if (isPass) {
                    queryWrapper.isNotNull(BDataTransmissionTask::getActualEndTime);
                } else {
                    queryWrapper.isNull(BDataTransmissionTask::getActualStartTime);
                }
            }
            /* 将计划加入返回结果中 */
            dataTransmissionTaskService.queryTelemetryPlan(queryWrapper).forEach(item -> {
                /* 有地面站的同时设置地面站运营商信息 */
                if (null != item.getStationId()) {
                    Object providerJson = redisService.hGet(RedisGlobalConstant.HASH_SMC_TASK_STATION_PROVIDER, item.getStationId().toString());
                    try {
                        item.setProvider(JacksonUtil.parseObject(providerJson.toString(), BProvider.class));
                    } catch (Exception e) {
                        log.error(e.getMessage(), e);
                    }
                }
                result.add(item);
            });
        }
        return CommonResponse.success(result);
    }


    /**
     * 查询数传,测控任务列表
     *
     * @param queryCondition 信息体
     * @return 返回是否添加成功
     */
    @ResponseBody
    @RequestMapping(value = "/listPage", method = RequestMethod.POST)
    public CommonResponse<Object> listPage(@RequestParam String queryCondition) {
        QueryTelemetryPlanVo query = JacksonUtil.parseObject(queryCondition, QueryTelemetryPlanVo.class);
        List<Object> dataList = new ArrayList<>();
        if (TaskTypeEnum.TELEMETRY_PLAN.getType().equals(query.getMissionType())) {
            Page<BTelemetryPlan> page = query.getPage();
            if (null == page) {
                page = new Page<>();
            }
            LambdaQueryWrapper<BTelemetryPlan> queryWrapper = Wrappers.lambdaQuery();
            queryWrapper
                    .between(null != query.getEndTime(), BTelemetryPlan::getScheduledStartTime, query.getStartTime(),
                            query.getEndTime())
                    .eq(null != query.getSatelliteId(), BTelemetryPlan::getSatelliteId, query.getSatelliteId())
                    .eq(null != query.getStationId(), BTelemetryPlan::getStationId, query.getStationId())
                    .orderByDesc(BTelemetryPlan::getScheduledStartTime);
            return CommonResponse.success(telemetryPlanService.listWithSatellitePaging(page, queryWrapper));
        }
        return CommonResponse.success(dataList);
    }
}
