package com.ht.cloud.controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Resource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.ObjectUtils;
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
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.enums.TaskTypeEnum;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBStationService;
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
    private IBStationService stationService;
    
    @Autowired
    private IBSatelliteService satelliteService;
    
    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;

    @Resource
    private IRedisService redisService;
    
    private Map<Long,BStation> staMap =  Collections.synchronizedMap(new HashMap<>());
    
    private Map<Long,BSatellite> satMap =Collections.synchronizedMap(new HashMap<>());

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
        LocalDateTime now = LocalDateTime.now();
        if(ObjectUtil.isEmpty(query)
            || ObjectUtil.isEmpty(query.getSatelliteId())) {
            return CommonResponse.error("卫星ID必填");
        }
        if(ObjectUtil.isEmpty(query.getStartTime())) {
            query.setStartTime(now.minusDays(30));
        }
        if(ObjectUtil.isEmpty(query.getEndTime())) {
            query.setEndTime(now.plusDays(30));
        }
        Page<Object> page = query.getPage();
        if (null == page) {
            page = new Page<>();
            query.setPage(page);
        }
        if(ObjectUtil.isEmpty(query.getMissionType())) {
            query.setMissionType(0);
        }
        List<Object> dataList =  new ArrayList<>();
        
        if (TaskTypeEnum.TELEMETRY_PLAN.getType().equals(query.getMissionType()) || query.getMissionType() == 0) {
            List<BTelemetryPlan> retList =
                telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getSatelliteId, query.getSatelliteId())
                .eq(null != query.getStationId() ,BTelemetryPlan::getStationId, query.getStationId())
                    .between(BTelemetryPlan::getScheduledStartTime, query.getStartTime(), query.getEndTime())
                    .orderByDesc(BTelemetryPlan::getScheduledStartTime).list();
            if (CollectionUtil.isNotEmpty(retList)) {
                //补全记录
                BTelemetryPlan lastPlan = retList.get(retList.size()-1);
                if(!ObjectUtils.isEmpty(retList.get(retList.size()-1).getMergeId())) {
                    List<BTelemetryPlan> addList =
                        telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getMergeId, lastPlan.getMergeId()).orderByDesc(BTelemetryPlan::getScheduledStartTime).list();
                    if (CollectionUtil.isNotEmpty(addList)) {
                        retList.addAll(addList);
                    }
                }
                retList.forEach(item->{
                    item.setStationInfo(getStation(item.getStationId()));
                    item.setSatellite(getSatellite(item.getSatelliteId()));
                });
                dataList.addAll(retList);
            }
        }
        if (TaskTypeEnum.DATA_TRANSMISSION_TASK.getType().equals(query.getMissionType()) || query.getMissionType() == 0) {
            List<BDataTransmissionTask> retList =
                dataTransmissionTaskService.lambdaQuery().eq(BDataTransmissionTask::getSatelliteId, query.getSatelliteId())
                .eq(null != query.getStationId() ,BDataTransmissionTask::getStationId, query.getStationId())    
                .between(BDataTransmissionTask::getScheduledStartTime, query.getStartTime(), query.getEndTime())
                .orderByDesc(BDataTransmissionTask::getScheduledStartTime).list();
            if (CollectionUtil.isNotEmpty(retList)) {
                retList.forEach(item->{
                    item.setStation(getStation(item.getStationId()));
                    item.setSatellite(getSatellite(item.getSatelliteId()));
                });
                dataList.addAll(retList);
            }
        }
        dataList.sort((src, tar) -> {
            return getSortTime(tar).compareTo(getSortTime(src));
        });
        page.setTotal(dataList.size());
        page.setPages(dataList.size()%page.getSize() == 0 ? dataList.size()/page.getSize() : dataList.size()/page.getSize()+1);
        Long startIndex = (query.getPage().getCurrent() -1) * query.getPage().getSize();
        if(startIndex > dataList.size()) {
            return CommonResponse.success();
        }
        int count = 0;
        List<Object> retList = new ArrayList<>();
        for (int index = startIndex.intValue(); index < dataList.size(); index++) {
            if(count >= page.getSize()) {
                break;
            }
            count++;
            retList.add(dataList.get(index));
        }
        page.setRecords(retList);
        return CommonResponse.success(page);
    }
    
    private LocalDateTime getSortTime(Object obj) {
        if(obj instanceof BDataTransmissionTask) {
            return ((BDataTransmissionTask) obj).getScheduledStartTime();
        }else {
            return ((BTelemetryPlan) obj).getScheduledStartTime();
        }
    }
    
    private BSatellite getSatellite(Long id) {
        if(ObjectUtil.isEmpty(id)) 
            return null;
        BSatellite ety = satMap.get(id) ;
        if(ObjectUtil.isEmpty(ety)) {
            ety = satelliteService.getById(id);
            satMap.put(id, ety);
            return ety;
        }
        return ety;
    }
    
    private BStation getStation(Long id) {
        BStation ety = staMap.get(id) ;
        if(ObjectUtil.isEmpty(ety)) {
            ety = stationService.getById(id);
            staMap.put(id, ety);
            return ety;
        }
        return ety;
    }
}
