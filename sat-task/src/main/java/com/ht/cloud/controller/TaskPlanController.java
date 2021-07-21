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
import com.ht.cloud.bo.hy.ReqFilePush;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BProviderServiceNotify;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.enums.TaskTypeEnum;
import com.ht.cloud.enums.hy.HuanYuApiEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBProviderServiceNotifyService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.SatHttpUtil;
import com.ht.cloud.vo.QueryTelemetryPlanVo;
import com.ht.cloud.vo.hy.ReqWorkPlanVo;
import com.ht.cloud.vo.hy.ResultWorkPlanVo;

import cn.hutool.core.util.ArrayUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat_manager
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
    @Resource
    private IRedisService redisService;
    @Resource
    private IBProviderServiceNotifyService providerServiceNotifyService;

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
        // if (null == query.getMissionType() || TaskTypeEnum.DATA_TRANSMISSION_TASK.getType().equals(query.getMissionType())) {
        //     CachedThreadPoolSingleton.getInstance().execute(() -> {
        //         LambdaQueryWrapper<BDataTransmissionTask> queryWrapper = Wrappers.lambdaQuery();
        //         queryWrapper
        //                 .between(null != query.getEndTime(), BDataTransmissionTask::getScheduledStartTime,
        //                         query.getStartTime(), query.getEndTime())
        //                 .eq(null != query.getSatelliteId(), BDataTransmissionTask::getSatelliteId, query.getSatelliteId())
        //                 .in(ArrayUtil.isNotEmpty(query.getSatelliteIds()), BDataTransmissionTask::getSatelliteId, query.getSatelliteIds())
        //                 .eq(null != query.getStationId(), BDataTransmissionTask::getStationId, query.getStationId());
        //         List<BDataTransmissionTask> queryDataList = new ArrayList<>();
        //         if(null == query.getIsPass()) {
        //             queryDataList.addAll(dataTransmissionTaskService.queryDataTelemetryPlanPass(queryWrapper));
        //             queryDataList.addAll(dataTransmissionTaskService.queryDataTelemetryPlan(queryWrapper));
        //         }else {
        //             if (query.getIsPass()) {
        //                 queryDataList.addAll(dataTransmissionTaskService.queryDataTelemetryPlanPass(queryWrapper));
        //             } else {
        //                 queryDataList.addAll(dataTransmissionTaskService.queryDataTelemetryPlan(queryWrapper));
        //             }
        //         }
        //         queryDataList.forEach(item -> {
        //             if(null != item.getStationId()) {
        //                 Object proJson =   redisService.hGet(RedisGlobalConstant.HASH_SMC_TASK_STATION_PROVIDER,item.getStationId().toString());
        //                 try {
        //                     item.setProvider(JacksonUtil.parseObject(proJson.toString(), BProvider.class));
        //                 } catch (Exception e) {
        //                    log.error(e.getMessage(),e);
        //                 }
        //             }
        //             dataList.add(item);
        //         });
        //         countDownLatch.countDown();
        //     });
        // }
        if (null == query.getMissionType() || TaskTypeEnum.TELEMETRY_PLAN.getType().equals(query.getMissionType())) {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                LambdaQueryWrapper<BTelemetryPlan> queryWrapper = Wrappers.lambdaQuery();
                queryWrapper
                        .between(null != query.getEndTime(), BTelemetryPlan::getScheduledStartTime, query.getStartTime(),
                                query.getEndTime())
                        .eq(null != query.getSatelliteId(), BTelemetryPlan::getSatelliteId, query.getSatelliteId())
                        .eq(null != query.getStationId(), BTelemetryPlan::getStationId, query.getStationId())
                        .in(ArrayUtil.isNotEmpty(query.getSatelliteIds()), BTelemetryPlan::getSatelliteId, query.getSatelliteIds());
                if (null != query.getIsPass()) {
                    if (query.getIsPass()) {
                        queryWrapper.isNotNull(BTelemetryPlan::getActualEndTime);
                    } else {
                        queryWrapper.isNull(BTelemetryPlan::getActualStartTime);
                    }
                }
                queryWrapper.orderByDesc(BTelemetryPlan::getScheduledStartTime);
                telemetryPlanService.queryTelemetryPlan(queryWrapper).forEach(item -> {
                    if (null != item.getStationId()) {
                        Object proJson = redisService.hGet(RedisGlobalConstant.HASH_SMC_TASK_STATION_PROVIDER, item.getStationId().toString());
                        try {
                            item.setProvider(JacksonUtil.parseObject(proJson.toString(), BProvider.class));
                        } catch (Exception e) {
                            log.error(e.getMessage(), e);
                        }
                    }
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
        // if (TaskTypeEnum.DATA_TRANSMISSION_TASK.getType().equals(query.getMissionType())) {
        //     Page<BTelemetryPlan> page = query.getPage();
        //     if (null == page) {
        //         page = new Page<>();
        //     }
        //     Page<BDataTransmissionTask> queryPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        //     LambdaQueryWrapper<BDataTransmissionTask> queryWrapper = Wrappers.lambdaQuery();
        //     queryWrapper
        //             .between(null != query.getEndTime(), BDataTransmissionTask::getScheduledStartTime, query.getStartTime(),
        //                     query.getEndTime())
        //             .eq(null != query.getSatelliteId(), BDataTransmissionTask::getSatelliteId, query.getSatelliteId())
        //             .eq(null != query.getStationId(), BDataTransmissionTask::getStationId, query.getStationId())
        //             .orderByDesc(BDataTransmissionTask::getScheduledStartTime);
        //     return CommonResponse
        //             .success(dataTransmissionTaskService.queryDataTelemetryPlanPaging(queryPage, queryWrapper));
        // }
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
    
    /**
     * 查询数传,测控任务列表
     *
     * @param queryCondition 信息体
     * @return 返回是否添加成功
     */
    @ResponseBody
    @RequestMapping(value = "/test", method = RequestMethod.POST)
    public CommonResponse<Object> test() {
        
        BProviderServiceNotify service = providerServiceNotifyService.lambdaQuery().eq(BProviderServiceNotify::getProviderId, 3)
                .eq(BProviderServiceNotify::getFunCode, HuanYuApiEnum.FILE_PUSH_NOTIFY.getFunCode()).one();
       
        ReqFilePush vo = new ReqFilePush();
        vo.setFileName("11111");
        vo.setFilePath("11111");
        vo.setSatelliteCatlogNum(44444);
        vo.setMd5("12313213213210");
        vo.setFileSize(312L);
        
        Object ret =  SatHttpUtil.execute(service, vo, String.class);
        log.info(JacksonUtil.toJsonString(ret));
        return  CommonResponse.success();
    }

}
