package com.ht.cloud.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;

import javax.annotation.Resource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.enums.TaskTypeEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.QueryTelemetryPlanVo;

import cn.hutool.core.util.ArrayUtil;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-06-29
 **/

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
     * 查询数传,测控任务列表
     *
     * @param queryCondition 信息体
     * @return 返回是否添加成功
     */
    @ResponseBody
    @RequestMapping(value = "/list", method = RequestMethod.POST)
    public CommonResponse<Object> list(@RequestParam String queryCondition) {
        QueryTelemetryPlanVo query = JacksonUtil.parseObject(queryCondition, QueryTelemetryPlanVo.class);
        List<Object> dataList = new ArrayList<>();
        CountDownLatch countDownLatch = new CountDownLatch(null == query.getMissionType() ? 2 : 1);
        if (null == query.getMissionType() || TaskTypeEnum.DATA_TRANSMISSION_TASK.getType().equals(query.getMissionType())) {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                LambdaQueryWrapper<BDataTransmissionTask> queryWrapper = Wrappers.lambdaQuery();
                queryWrapper
                    .between(null != query.getEndTime(), BDataTransmissionTask::getScheduledStartTime,
                        query.getStartTime(), query.getEndTime())
                    .eq(null != query.getSatelliteId(), BDataTransmissionTask::getSatelliteId, query.getSatelliteId())
                    .in(ArrayUtil.isNotEmpty(query.getSatIds()), BDataTransmissionTask::getSatelliteId, query.getSatIds())
                    .eq(null != query.getStationId(), BDataTransmissionTask::getStationId, query.getStationId());
                if(null == query.getIsPass()) {
                    dataTransmissionTaskService.queryDataTelemetryPlanPass(queryWrapper).forEach(item -> {
                        dataList.add(item);
                    });
                    dataTransmissionTaskService.queryDataTelemetryPlan(queryWrapper).forEach(item -> {
                        dataList.add(item);
                    });
                }else {
                    if (query.getIsPass()) {
                        dataTransmissionTaskService.queryDataTelemetryPlanPass(queryWrapper).forEach(item -> {
                            dataList.add(item);
                        });
                    } else {
                        dataTransmissionTaskService.queryDataTelemetryPlan(queryWrapper).forEach(item -> {
                            dataList.add(item);
                        });
                    }
                }
                countDownLatch.countDown();
            });
        }
        if (null == query.getMissionType() || TaskTypeEnum.TELEMETRY_PLAN.getType().equals(query.getMissionType())) {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                LambdaQueryWrapper<BTelemetryPlan> queryWrapper = Wrappers.lambdaQuery();
                queryWrapper
                    .between(null != query.getEndTime(), BTelemetryPlan::getScheduledStartTime, query.getStartTime(),
                        query.getEndTime())
                    .eq(null != query.getSatelliteId(), BTelemetryPlan::getSatelliteId, query.getSatelliteId())
                    .eq(null != query.getStationId(), BTelemetryPlan::getStationId, query.getStationId())
                    .in(ArrayUtil.isNotEmpty(query.getSatIds()), BTelemetryPlan::getSatelliteId, query.getSatIds());
                if(null != query.getIsPass()) {
                    if (query.getIsPass()) {
                        queryWrapper.isNotNull(BTelemetryPlan::getActualEndTime);
                    } else {
                        queryWrapper.isNull(BTelemetryPlan::getActualStartTime);
                    }
                }
                queryWrapper.orderByDesc(BTelemetryPlan::getScheduledStartTime);
                telemetryPlanService.queryTelemetryPlan(queryWrapper).forEach(item -> {
                    dataList.add(item);
                });
                countDownLatch.countDown();
            });
        }
        try {
            countDownLatch.await();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        return CommonResponse.success(dataList);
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
        if (TaskTypeEnum.DATA_TRANSMISSION_TASK.getType().equals(query.getMissionType())) {
            Page<BTelemetryPlan> page = query.getPage();
            if (null == page) {
                page = new Page<>();
            }
            Page<BDataTransmissionTask> queryPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
            LambdaQueryWrapper<BDataTransmissionTask> queryWrapper = Wrappers.lambdaQuery();
            queryWrapper
                .between(null != query.getEndTime(), BDataTransmissionTask::getScheduledStartTime, query.getStartTime(),
                    query.getEndTime())
                .eq(null != query.getSatelliteId(), BDataTransmissionTask::getSatelliteId, query.getSatelliteId())
                .eq(null != query.getStationId(), BDataTransmissionTask::getStationId, query.getStationId())
                .orderByDesc(BDataTransmissionTask::getScheduledStartTime);
            return CommonResponse
                .success(dataTransmissionTaskService.queryDataTelemetryPlanPaging(queryPage, queryWrapper));
        }
        if (TaskTypeEnum.TELEMETRY_PLAN.getType().equals(query.getMissionType())) {
            Page<BTelemetryPlan> page = query.getPage();
            if(null == page) {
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
