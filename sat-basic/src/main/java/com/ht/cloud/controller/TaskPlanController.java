package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.model.bo.CheckConflictPlanBO;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.PlanConflictResultBO;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.TaskTypeEnum;
import com.ht.cloud.model.vo.QueryTelemetryPlanVO;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.ExtendedStpUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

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
    private IBStationService stationService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private ISUserService userService;

    @Autowired
    private IBTelemetryPlanService telemetryPlanService;

    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;

    @Autowired
    private IBImagingTaskService imagingTaskService;

    @Resource
    private IRedisService redisService;

    /**
     * 查询数传、测控、成像等任务列表
     *
     * @param condition 查询条件
     */
    @ResponseBody
    @PostMapping("/list")
    @SaCheckPermission(value = {"missionPlanning:display", "dashboard:display","taskManagement:display"} ,mode = SaMode.OR)
    public CommonResponse<?> list(@RequestBody QueryTelemetryPlanVO condition) {
        SUser user = ExtendedStpUtil.getLoginInfo();
        Set<Long> satelliteIdSet = StrUtil.split(user.getSatellites(), ",").stream().map(item -> Long.valueOf(item)).collect(Collectors.toSet());

        if(CollectionUtil.isNotEmpty(condition.getSatelliteIds())){
            for (Long satelliteId : condition.getSatelliteIds()){
                if(!satelliteIdSet.contains(satelliteId)){
                    return CommonResponse.error("未授权的卫星ID："+satelliteId);
                }
            }
        }
        if(ObjectUtil.isNotNull(condition.getSatelliteId())){
            if(!satelliteIdSet.contains(condition.getSatelliteId())){
                return CommonResponse.error("未授权的卫星ID："+condition.getSatelliteId());
            }
        }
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
                    .eq(ObjectUtil.isNotNull(stationId), BTelemetryPlan::getSendStationId, stationId)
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
                item.setReceiveStation(stationService.getStation(item.getReceiveStationId()));
                item.setSendStation(stationService.getStation(item.getSendStationId()));
                /* 有地面站的同时设置地面站运营商信息 */
                if (null != item.getReceiveStationId()) {
                    Object providerJson = redisService.hGet(RedisGlobalConstant.HASH_SMC_TASK_STATION_PROVIDER, item.getReceiveStationId().toString());
                    try {
                        item.setProvider(JacksonUtil.parseObject(providerJson.toString(), BProvider.class));
                    } catch (Exception e) {
                        log.error(e.getMessage(), e);
                    }
                }
                result.add(item);
            });
        }

        if (resultMissionType.contains(TaskTypeEnum.DATA_TRANSMISSION_TASK.getType())) {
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
                    item.setStation(stationService.getStation(item.getStationId()));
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
    @SaCheckPermission(value = {"missionPlanning:display", "dashboard:display","taskManagement:display"} ,mode = SaMode.OR)
    public CommonResponse<Object> listPage(@RequestParam String queryCondition) {
        QueryTelemetryPlanVO query = JacksonUtil.parseObject(queryCondition, QueryTelemetryPlanVO.class);
        LocalDateTime now = LocalDateTime.now();
        if (ObjectUtil.isEmpty(query)
                || ObjectUtil.isEmpty(query.getSatelliteId())) {
            return CommonResponse.error("卫星ID必填");
        }
        if (ObjectUtil.isEmpty(query.getStartTime())) {
            query.setStartTime(now.minusDays(30));
        }
        if (ObjectUtil.isEmpty(query.getEndTime())) {
            query.setEndTime(now.plusDays(30));
        }
        Page<Object> page = query.getPage();
        if (null == page) {
            page = new Page<>();
            query.setPage(page);
        }
        if (ObjectUtil.isEmpty(query.getMissionType())) {
            query.setMissionType(0);
        }
        List<Object> dataList = new ArrayList<>();

        if (TaskTypeEnum.TELEMETRY_PLAN.getType().equals(query.getMissionType()) || query.getMissionType() == 0) {
            List<BTelemetryPlan> retList =
                    telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getSatelliteId, query.getSatelliteId())
                            .eq(null != query.getStationId(), BTelemetryPlan::getReceiveStationId, query.getStationId())
                            .between(BTelemetryPlan::getScheduledStartTime, query.getStartTime(), query.getEndTime())
                            .orderByDesc(BTelemetryPlan::getScheduledStartTime).list();
            if (CollectionUtil.isNotEmpty(retList)) {
                retList.forEach(item -> {
                    item.setReceiveStation(stationService.getStation(item.getReceiveStationId()));
                    item.setSendStation(stationService.getStation(item.getSendStationId()));
                    item.setSatellite(satelliteService.getSatellite(item.getSatelliteId()));
                    item.setCaretakerUser(userService.getUser(item.getCaretakerUserId()));
                });
                dataList.addAll(retList);
            }
        }
        if (TaskTypeEnum.DATA_TRANSMISSION_TASK.getType().equals(query.getMissionType()) || query.getMissionType() == 0) {
            List<BDataTransmissionTask> retList =
                    dataTransmissionTaskService.lambdaQuery().eq(BDataTransmissionTask::getSatelliteId, query.getSatelliteId())
                            .eq(null != query.getStationId(), BDataTransmissionTask::getStationId, query.getStationId())
                            .between(BDataTransmissionTask::getScheduledStartTime, query.getStartTime(), query.getEndTime())
                            .orderByDesc(BDataTransmissionTask::getScheduledStartTime).list();
            if (CollectionUtil.isNotEmpty(retList)) {
                retList.forEach(item -> {
                    item.setStation(stationService.getStation(item.getStationId()));
                    item.setSatellite(satelliteService.getSatellite(item.getSatelliteId()));
                });
                dataList.addAll(retList);
            }
        }
        dataList.sort((src, tar) -> getSortTime(tar).compareTo(getSortTime(src)));
        page.setTotal(dataList.size());
        page.setPages(dataList.size() % page.getSize() == 0 ? dataList.size() / page.getSize() : dataList.size() / page.getSize() + 1);
        Long startIndex = (query.getPage().getCurrent() - 1) * query.getPage().getSize();
        if (startIndex > dataList.size()) {
            return CommonResponse.success();
        }
        int count = 0;
        List<Object> retList = new ArrayList<>();
        for (int index = startIndex.intValue(); index < dataList.size(); index++) {
            if (count >= page.getSize()) {
                break;
            }
            count++;
            retList.add(dataList.get(index));
        }
        page.setRecords(retList);
        return CommonResponse.success(page);
    }

    private LocalDateTime getSortTime(Object obj) {
        if (obj instanceof BDataTransmissionTask) {
            return ((BDataTransmissionTask) obj).getScheduledStartTime();
        } else {
            return ((BTelemetryPlan) obj).getScheduledStartTime();
        }
    }

    /**
     * 任务冲突检测
     *
     * @param planList 待冲突检测圈次
     */
    @RequestMapping("/checkConflictBatch")
    @SaCheckPermission(value = "missionPlanning:display")
    public CommonResponse<?> checkConflictBatch(@RequestBody List<CheckConflictPlanBO> planList) {
        Map<String, PlanConflictResultBO> idResultMap = new HashMap<>();
        for (CheckConflictPlanBO plan : planList) {
            idResultMap.put(plan.getKey(), (PlanConflictResultBO) this.checkConflict(plan).getInfo());
        }
        return CommonResponse.success(idResultMap);
    }

    /**
     * 任务冲突检测
     *
     * @param plan 待冲突检测圈次
     */
    @RequestMapping("/checkConflict")
    @SaCheckPermission(value = "missionPlanning:display")
    public CommonResponse<?> checkConflict(@RequestBody CheckConflictPlanBO plan) {
        final int tolerantMin = 5; // 前后拓展时间
        Integer type = plan.getType();
        String planKey = plan.getKey();
        LocalDateTime planedStartTime = plan.getStartTime().minusMinutes(tolerantMin);
        LocalDateTime planedEndTime = plan.getEndTime().plusMinutes(tolerantMin);
        Long stationId = plan.getStationId();

        PlanConflictResultBO conflictResult = new PlanConflictResultBO();
        conflictResult.setKey(planKey);

        /* 若任务类型为成像任务 */
        if (type == 3) {
            // 检测是否存在冲突的成像任务
            List<BImagingTask> conflictingPlans = this.imagingTaskService.lambdaQuery()
                    .eq(BImagingTask::getSatelliteId, plan.getSatelliteId())
                    .and(i -> i.between(BImagingTask::getScheduledEndTime, planedStartTime, planedEndTime)
                            .or(i1 -> i1.between(BImagingTask::getScheduledStartTime, planedStartTime, planedEndTime))
                            .or(i2 -> i2.le(BImagingTask::getScheduledStartTime, planedStartTime).ge(BImagingTask::getScheduledEndTime, planedEndTime)))
                    .list();
            if (CollectionUtil.isNotEmpty(conflictingPlans)) {
                conflictResult.setIsConflicting(true);
                conflictResult.setImagingTasks(conflictingPlans);
                conflictResult.setConflictDescription("当前任务与其他任务存在冲突！");
            }
            return CommonResponse.success(conflictResult);
        }


        /* 同站点是否与测控圈次存在时间冲突 */
        List<BTelemetryPlan> conflictingPlans = new ArrayList<>();
        List<BTelemetryPlan> adjacentPlans = this.telemetryPlanService.lambdaQuery()
                .and(i -> i.between(BTelemetryPlan::getScheduledEndTime, planedStartTime, planedEndTime)
                        .or(i1 -> i1.between(BTelemetryPlan::getScheduledStartTime, planedStartTime, planedEndTime))
                        .or(i2 -> i2.le(BTelemetryPlan::getScheduledStartTime, planedStartTime).ge(BTelemetryPlan::getScheduledEndTime, planedEndTime)))
                .list();
        adjacentPlans.forEach(telemetryPlan -> {
            String mergeDetail = telemetryPlan.getMergeDetail();
            if (ObjectUtil.isNull(mergeDetail)) {
                // 普通任务
                if (stationId.equals(telemetryPlan.getSendStationId()) ||
                        stationId.equals(telemetryPlan.getReceiveStationId())) {
                    conflictingPlans.add(telemetryPlan);
                }
            } else {
                // 合并圈次任务
                List<BTelemetryPlan> mergePlans = JacksonUtil.jsonToList(mergeDetail, BTelemetryPlan.class);
                mergePlans.forEach(mergePlan -> {
                    if (stationId.equals(mergePlan.getSendStationId()) ||
                            stationId.equals(mergePlan.getReceiveStationId())) {
                        conflictingPlans.add(telemetryPlan);
                    }
                });
            }
        });
        if (CollectionUtil.isNotEmpty(conflictingPlans)) {
            conflictResult.setIsConflicting(true);
            conflictResult.setTelemetryPlans(conflictingPlans);
            conflictResult.setConflictDescription("当前任务与其他任务存在冲突！");
        }
        /* 同站点与其他数传任务是否存在冲突 */
        List<BDataTransmissionTask> conflictingTasks = this.dataTransmissionTaskService.lambdaQuery()
                .eq(BDataTransmissionTask::getStationId, stationId)
                .and(i -> i.between(BDataTransmissionTask::getScheduledEndTime, planedStartTime, planedEndTime)
                        .or(i1 -> i1.between(BDataTransmissionTask::getScheduledStartTime, planedStartTime, planedEndTime))
                        .or(i2 -> i2.le(BDataTransmissionTask::getScheduledStartTime, planedStartTime).ge(BDataTransmissionTask::getScheduledEndTime, planedEndTime)))
                .list();
        if (CollectionUtil.isNotEmpty(conflictingTasks)) {
            conflictResult.setIsConflicting(true);
            conflictResult.setDataTransmissionTasks(conflictingTasks);
            conflictResult.setConflictDescription("当前任务与其他任务存在冲突！");
        }

        /* 如果任务类型为测控任务或已经存在任务冲突了，直接返回任务冲突，不再继续往后判断了 */
        if (type == 1 || conflictResult.getIsConflicting()) {
            return CommonResponse.success(conflictResult);
        }

        /* 能到这的是数传任务 */
        Long satelliteId = plan.getSatelliteId();
        BSatellite satellite = this.satelliteService.getById(satelliteId);
        if (type == 2) {
            /* 对数传任务进行使用限制判断 */
            Long bootTimeLimit = satellite.getDataTransmitBootTimeLimit();
            // 判断数传开机时间
            if (ObjectUtil.isNotNull(bootTimeLimit)) {
                long seconds = Duration.between(planedStartTime, planedEndTime).getSeconds();
                if (seconds > bootTimeLimit) {
                    conflictResult.setIsConflicting(true);
                    conflictResult.setConflictDescription(String.format("当前数传任务超出数传最大开始时间%s秒", bootTimeLimit));
                    return CommonResponse.success(conflictResult);
                }
            }
        }

        return CommonResponse.success(conflictResult);
    }
}
