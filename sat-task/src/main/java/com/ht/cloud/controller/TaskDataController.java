package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.dto.TaskDataQueryDTO;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BTaskData;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.enums.TaskDataTypeEnum;
import com.ht.cloud.enums.TaskTypeEnum;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBTaskDataService;
import com.ht.cloud.service.IBTelemetryPlanService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2022-03-16
 **/
@Slf4j
@RestController
@RequestMapping("/taskData")
public class TaskDataController {

    @Autowired
    private IBTaskDataService taskDataService;

    @Autowired
    private IBTelemetryPlanService telemetryPlanService;

    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;

    /**
     * 查询任务数据列表（分页）
     */
    @PostMapping("/listPaging")
    public CommonResponse<?> listPaging(@RequestBody TaskDataQueryDTO queryDTO) {
        Long satelliteId = queryDTO.getSatelliteId();
        TaskDataTypeEnum taskDataType = queryDTO.getTaskDataType();
        LocalDateTime[] timeRange = queryDTO.getTimeRange();
        Page<BTaskData> page = queryDTO.getPage();

        /* 数据校验 */
        if (ObjectUtil.isNull(satelliteId)) {
            return CommonResponse.error("传入的卫星id为空！");
        }

        /* 查询任务数据 */
        LambdaQueryWrapper<BTaskData> queryWrapper = Wrappers.lambdaQuery(BTaskData.class);
        queryWrapper.eq(ObjectUtil.isNotNull(satelliteId), BTaskData::getSatelliteId, satelliteId)
                .orderByAsc(BTaskData::getInsertTime);
        if (ObjectUtil.isNotNull(taskDataType)) {
            queryWrapper.eq(BTaskData::getType, taskDataType.getType());
        }
        if (ArrayUtil.isNotEmpty(timeRange)) {
            queryWrapper.between(BTaskData::getInsertTime, timeRange[0], timeRange[1]);
        }
        IPage<BTaskData> taskDataIPage = this.taskDataService.listPaging(page, queryWrapper);
        List<BTaskData> taskDataList = taskDataIPage.getRecords();

        /* 测控圈次圈次查询 */
        Set<Long> telemetryPlanIds = taskDataList.stream()
                .filter(e -> TaskTypeEnum.TELEMETRY_PLAN.equals(e.getTaskType()))
                .map(BTaskData::getTaskId)
                .collect(Collectors.toSet());
        Map<Long, BTelemetryPlan> idPlanMap = new HashMap<>();
        if (CollectionUtil.isNotEmpty(telemetryPlanIds)) {
            idPlanMap = telemetryPlanService.lambdaQuery()
                    .in(BTelemetryPlan::getId, telemetryPlanIds)
                    .list()
                    .stream()
                    .collect(Collectors.toMap(BTelemetryPlan::getId, e -> e));
        }

        /* 数传圈次圈次查询 */
        Set<Long> dataTransmissionTaskIds = taskDataList.stream()
                .filter(e -> TaskTypeEnum.DATA_TRANSMISSION_TASK.equals(e.getTaskType()))
                .map(BTaskData::getTaskId)
                .collect(Collectors.toSet());
        Map<Long, BDataTransmissionTask> idTaskMap = new HashMap<>();
        if (CollectionUtil.isNotEmpty(dataTransmissionTaskIds)) {
            idTaskMap = dataTransmissionTaskService.lambdaQuery()
                    .in(BDataTransmissionTask::getId, dataTransmissionTaskIds)
                    .list()
                    .stream()
                    .collect(Collectors.toMap(BDataTransmissionTask::getId, e -> e));
        }

        /* 任务与任务数据关联 */
        for (BTaskData data : taskDataList) {
            TaskTypeEnum taskType = data.getTaskType();
            Long taskId = data.getTaskId();
            if (taskType.equals(TaskTypeEnum.TELEMETRY_PLAN)) {
                data.setTelemetryPlan(idPlanMap.get(taskId));
            } else if (taskType.equals(TaskTypeEnum.DATA_TRANSMISSION_TASK)) {
                data.setDataTransmissionTask(idTaskMap.get(taskId));
            }
        }

        taskDataIPage.setRecords(taskDataList);
        return CommonResponse.success(taskDataIPage);
    }

    /**
     * 处理任务数据
     */
    @PostMapping("/handle")
    public CommonResponse<?> handle(@RequestBody BTaskData taskData) {
        // Integer type = taskData.getType();

        return null;
    }
}
