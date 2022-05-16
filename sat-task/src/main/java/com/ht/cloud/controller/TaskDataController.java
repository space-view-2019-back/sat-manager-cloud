package com.ht.cloud.controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.dto.TaskDataHandleDTO;
import com.ht.cloud.dto.TaskDataHandleTypeDTO;
import com.ht.cloud.dto.TaskDataQueryDTO;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.BTaskData;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.enums.TaskDataStatusEnum;
import com.ht.cloud.enums.TaskDataTypeEnum;
import com.ht.cloud.enums.TaskTypeEnum;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IBTaskDataService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.ISServiceLogService;
import com.ht.cloud.service.ISUserService;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.SelectVo;
import com.ht.cloud.vo.TaskDataLogVo;
import com.ht.cloud.vo.TaskDataDtlVo;
import com.ht.cloud.vo.TaskDataMainVo;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;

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
    private IBSatelliteService satelliteService;

    @Autowired
    private IBTelemetryPlanService telemetryPlanService;
    
    @Autowired
    private ISServiceLogService serviceLogService;

    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;
    
    @Autowired
    private IBStationService stationService;
    
    @Autowired
    private ISUserService userService;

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
        .eq(ObjectUtil.isNotNull(queryDTO.getTaskDataStatus()), BTaskData::getStatus, queryDTO.getTaskDataStatus())
                .orderByDesc(BTaskData::getInsertTime);
        
        boolean queryChildren = false;
        if (ObjectUtil.isNotNull(taskDataType)) {
            queryWrapper.eq(BTaskData::getType, taskDataType);
            if(TaskDataTypeEnum.TELEMETRY_FRAME_FILE.equals(queryDTO.getTaskDataType())|| TaskDataTypeEnum.DATA_TRANSMISSION_TASK_FILE.equals(queryDTO.getTaskDataType())) {
                queryWrapper.isNull(BTaskData::getParentId);
                queryChildren = true;
            }
        }else {
            queryChildren = true;
            queryWrapper.in(BTaskData::getType,Arrays.asList(TaskDataTypeEnum.TELEMETRY_FRAME_FILE,TaskDataTypeEnum.DATA_TRANSMISSION_TASK_FILE));
        }
        if (ArrayUtil.isNotEmpty(timeRange)) {
            queryWrapper.between(BTaskData::getInsertTime, timeRange[0], timeRange[1]);
        }
       
        IPage<BTaskData> taskDataIPage = this.taskDataService.listPaging(page, queryWrapper);
        List<BTaskData> taskDataList = taskDataIPage.getRecords();

        Set<Long> stationIds = new HashSet<>();
        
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
            stationIds.addAll(idPlanMap.values().stream().map(BTelemetryPlan::getSendStationId).collect(Collectors.toSet()));
            stationIds.addAll(idPlanMap.values().stream().map(BTelemetryPlan::getReceiveStationId).collect(Collectors.toSet()));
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
            stationIds.addAll(idTaskMap.values().stream().map(BDataTransmissionTask::getStationId).collect(Collectors.toSet()));
        }

        Map<Long, BStation> idStaionMap = new HashMap<>();
        if(CollectionUtil.isNotEmpty(stationIds)) {
            idStaionMap =  stationService.lambdaQuery().in(BStation::getId, stationIds).list().stream()
                      .collect(Collectors.toMap(BStation::getId, e -> e));
        }
        
        /* 任务与任务数据关联 */
        for (BTaskData data : taskDataList) {
            TaskTypeEnum taskType = data.getTaskType();
            Long taskId = data.getTaskId();
            if (taskType.equals(TaskTypeEnum.TELEMETRY_PLAN)) {
                BTelemetryPlan planData = idPlanMap.get(taskId);
                planData.setSendStation(idStaionMap.get(planData.getSendStationId()));
                planData.setReceiveStation(idStaionMap.get(planData.getReceiveStationId()));
                data.setTelemetryPlan(planData);
            } else if (taskType.equals(TaskTypeEnum.DATA_TRANSMISSION_TASK)) {
                BDataTransmissionTask dataTrasn =  idTaskMap.get(taskId);
                dataTrasn.setStation(idStaionMap.get(dataTrasn.getStationId()));
                data.setDataTransmissionTask(idTaskMap.get(taskId));
            }
        }
        
        if (queryChildren) {
            /* 子节点*/
            Set<Long> parentIds =
                taskDataList.stream().filter(e -> TaskTypeEnum.DATA_TRANSMISSION_TASK.equals(e.getTaskType()))
                    .map(BTaskData::getId).collect(Collectors.toSet());
            if (CollectionUtil.isNotEmpty(parentIds)) {
                List<BTaskData> qeuryList =  taskDataService.lambdaQuery().in(BTaskData::getParentId, parentIds)
                    .orderByDesc(BTaskData::getInsertTime).list();
                if(CollectionUtil.isNotEmpty(qeuryList)) {
                    Map<Long, List<BTaskData>> childrenTaskMap =  qeuryList.stream()
                        .collect(Collectors.groupingBy(BTaskData::getParentId));
                    for (BTaskData data : taskDataList) {
                        List<BTaskData> childrenList = childrenTaskMap.get(data.getId());
                        if(CollectionUtil.isNotEmpty(childrenList)) {
                            data.setChildrenData(childrenList);
                        }
                    }
                    taskDataList.addAll(qeuryList);
                }
            }
        }
        taskDataIPage.setRecords(taskDataList);
        return CommonResponse.success(taskDataIPage);
    }

    /**
     * 处理任务数据
     */
    @PostMapping("/handleTaskData")
    public CommonResponse<?> handleTaskData(HttpServletRequest request, @Validated @RequestBody TaskDataHandleTypeDTO handleInfo) {
        List<Object> parentSelect = handleInfo.getSelected();
        if(ObjectUtil.isEmpty(parentSelect)) {
            return CommonResponse.error("请选择参数ID");
        }
        TaskDataTypeEnum parentEnum =  TaskDataTypeEnum.getEnumByType(handleInfo.getHandleType());
        if(ObjectUtil.isEmpty(parentEnum)) {
            return CommonResponse.error("请选择操作类型"); 
        }
        BTaskData taskData = taskDataService.getById(Long.valueOf(parentSelect.get(0).toString()));
        if(ObjectUtil.isEmpty(taskData)) {
            return CommonResponse.error("参数ID错误"); 
        }
        //不是数传类型的源数据，操作类型必须和文件类型一致
        if(!TaskDataTypeEnum.DATA_TRANSMISSION_TASK_FILE.equals(taskData.getType())
            && !taskData.getType().equals(parentEnum)) {
            return CommonResponse.error("当前文件只支持@"+taskData.getType().getDesc()); 
        }
        BSatellite satellite = satelliteService.lambdaQuery().select(BSatellite::getHandleDataConfig).eq(BSatellite::getId,taskData.getSatelliteId()).one(); 
        List<TaskDataHandleTypeDTO> dbHandleTypes =  JacksonUtil.parseObject(satellite.getHandleDataConfig(),new TypeReference<List<TaskDataHandleTypeDTO>>() {} ); 
        TaskDataHandleTypeDTO dbHandleInfo = null;
        for(TaskDataHandleTypeDTO dbHandleType:dbHandleTypes) {
            if(dbHandleType.equals(new TaskDataHandleTypeDTO(handleInfo.getHandleType()))) {
                dbHandleInfo = dbHandleType;
                break;
            }
        }
        if(ObjectUtil.isEmpty(dbHandleInfo) ) {
            return CommonResponse.error("该星不支持@ "+handleInfo.getHandleType()); 
        }
        //主配置，含有虚拟通道
        if(StrUtil.isNotBlank(dbHandleInfo.getChannel())
            && !dbHandleInfo.getChannel().equals(handleInfo.getChannel())) {
            return CommonResponse.error("类型【"+parentEnum.getDesc()+"】不支持虚拟通道 "+handleInfo.getChannel()); 
        }
        //子类型校验
        List<TaskDataHandleTypeDTO> dbOptions = dbHandleInfo.getOptions();
        if(CollectionUtil.isNotEmpty(dbOptions)) {
            List<TaskDataHandleTypeDTO> options  = handleInfo.getOptions();
            //双向遍历，
            //1.多参情况
            for(TaskDataHandleTypeDTO subHandel: options) {
                if(!dbOptions.contains(subHandel)){
                    return CommonResponse.error("类型【"+parentEnum.getDesc()+"】不支持选项@"+subHandel.getHandleType()); 
                }
            }
            //2.少参情况
            for(TaskDataHandleTypeDTO subHandel: dbOptions) {
                if(!options.contains(subHandel)) {
                    return CommonResponse.error("类型【"+parentEnum.getDesc()+"】缺失选项@"+subHandel.getHandleType()); 
                }
            }
            //图像处理..虚拟通道校验
            if(TaskDataTypeEnum.IMAGING_TASK_FILE.getType().equals(handleInfo.getHandleType())) {
                List<String> channels = handleInfo.getOptions().get(0).getSelected().stream().map(item->item.toString()).collect(Collectors.toList());
                List<String> dbChannels = dbHandleInfo.getOptions().get(0).getOptions().stream().map(item->item.getValue()).collect(Collectors.toList());
                if(!dbChannels.containsAll(channels)) {
                    return CommonResponse.error("类型【"+parentEnum.getDesc()+"】存在不支持的虚拟通道"); 
                }
            }
        }else {
            handleInfo.setOptions(null);
        }
        return taskDataService.handleTaskData(taskData,new TaskDataHandleDTO(AuthUtil.getUserInfo(request).getId(),IdUtil.getSnowflake(0, 0).nextId(),taskData.getId(), Arrays.asList(handleInfo)),parentEnum);
    }
    
    /**
     * 获取卫星文件处理类型
     */
    @PostMapping("/getHandleConfig")
    public CommonResponse<?> getHandleConfig(@RequestParam Long satelliteId) {
        BSatellite sat = satelliteService.lambdaQuery().select(BSatellite::getHandleDataConfig).eq(BSatellite::getId,satelliteId).one(); 
        return CommonResponse.success(sat.getHandleDataConfig());
    }
    
    
    @PostMapping("/getHistoryLog")
    public CommonResponse<?> getHistoryLog(@RequestParam Long id) {
        BTaskData taskData = taskDataService.getById(id);
        if (ObjectUtil.isNotEmpty(taskData)) {
            Set<Long> queryIds = new HashSet<>();
            queryIds = taskDataService.lambdaQuery()
                .eq(ObjectUtil.isNotEmpty(taskData.getParentId()),BTaskData::getId,taskData.getId())
                .eq(ObjectUtil.isEmpty(taskData.getParentId()),BTaskData::getParentId,taskData.getId()).list()
                .stream().map(item -> item.getId()).collect(Collectors.toSet());
            queryIds.add(id);
            ServiceLogTypeEnum typeEnum = ServiceLogTypeEnum.DATA_TRANSMISSION_PARSE;
            List<SServiceLog> serviceLogs = serviceLogService.lambdaQuery()
                .eq(SServiceLog::getService, typeEnum.getService()).eq(SServiceLog::getType, typeEnum.getType())
                .in(SServiceLog::getTypeInfo, queryIds).orderByDesc(SServiceLog::getInsertTime).list();
            if(CollectionUtil.isNotEmpty(serviceLogs)) {
                List<TaskDataLogVo> taskDataList = new ArrayList<>();
                final Map<Long, SUser> userGroupList = new HashMap<>();
                Set<Long> userIds = serviceLogs.stream().filter(item-> null != item.getOperateUserId()).map(SServiceLog::getOperateUserId).collect(Collectors.toSet());
                if(CollectionUtil.isNotEmpty(userIds)) {
                    userGroupList.putAll(userService.lambdaQuery().in(SUser::getId,userIds).list().stream().collect(Collectors.toMap(SUser::getId,item->item)));
                }
                serviceLogs.forEach(item->{
                    TaskDataLogVo logVo =  JacksonUtil.parseObject(item.getContent(), TaskDataLogVo.class);
                    if(TaskDataTypeEnum.DATA_TRANSMISSION_TASK_FILE.equals(logVo.getType())) {
                        logVo.setFileName(TaskDataTypeEnum.DATA_TRANSMISSION_TASK_FILE.getDesc());
                    }else {
                        logVo.setFileName(logVo.getName().substring(0, logVo.getName().length()-4));
                    }
                    logVo.setKey(logVo.getGroupId()+logVo.getFileName()+logVo.getStatus().getDesc());
                    taskDataList.add(logVo);
                    SUser operUser =  userGroupList.get(item.getOperateUserId());
                    if(ObjectUtil.isNotEmpty(operUser)) {
                        logVo.setOperateUser(operUser.getNickname());
                    }
                });
                Map<String, TaskDataLogVo> taskKeyMap =  taskDataList.stream().collect(Collectors.toMap(TaskDataLogVo::getKey, item -> item,(k1, k2)->k1));
                Map<Long, List<TaskDataLogVo>> taskDataGroupList = taskDataList.stream().sorted(Comparator.comparing(TaskDataLogVo::getUpdateTime))
                    .collect(Collectors.groupingBy(TaskDataLogVo::getGroupId));
                TaskDataStatusEnum[] logEnums = {TaskDataStatusEnum.WAITING,TaskDataStatusEnum.HANDLING,TaskDataStatusEnum.HANDLE_SUCCESS};
                List<TaskDataMainVo> retDataList = new ArrayList<>();
                taskDataGroupList.values().stream().forEach(item->{
                    if(CollectionUtil.isNotEmpty(item)) {
                        TaskDataLogVo curData = item.get(0);
                        TaskDataMainVo mainVo = new TaskDataMainVo(curData.getHandleConfig(), curData.getOperateUser());
                        List<String> fileNames =  taskDataGroupList.get(curData.getGroupId()).stream().map(TaskDataLogVo::getFileName).distinct().collect(Collectors.toList());
                        List<TaskDataDtlVo> retDtls = new ArrayList<>();
                        fileNames.stream().forEach(fileItem->{
                            for(TaskDataStatusEnum curEnum:logEnums) {
                                TaskDataDtlVo dtlVo = new TaskDataDtlVo(fileItem +""+ curEnum.getDesc(), TaskDataStatusEnum.WAITING.getStepType());
                                TaskDataLogVo  taskLog = taskKeyMap.get(curData.getGroupId()+dtlVo.getTitle());
                                if(ObjectUtil.isNotEmpty(taskLog)) {
                                    if(!taskLog.getStatusDesc().equals(taskLog.getStatus().getDesc())) {
                                        dtlVo.setDescription(taskLog.getStatusDesc());
                                    }
                                    dtlVo.setUpdateTime(taskLog.getUpdateTime());
                                    mainVo.setUpdateTime(dtlVo.getUpdateTime());
                                    if(TaskDataStatusEnum.WAITING.equals(taskLog.getStatus())) {
                                        dtlVo.setStatus(TaskDataStatusEnum.HANDLING.getStepType());
                                    }else {
                                        dtlVo.setStatus(taskLog.getStatus().getStepType());
                                    }
                                }
                                retDtls.add(dtlVo);
                            }
                        });
                        mainVo.setChildrenData(retDtls);
                        retDataList.add(mainVo);
                    }
                });
                retDataList.sort((a,b)->a.getUpdateTime().compareTo(b.getUpdateTime()));
                return CommonResponse.success(retDataList);
            }
            return CommonResponse.success();
        }
        return CommonResponse.success();
    }
    
    /**
     * 获取任务文件类型接口
     */
    @PostMapping("/getTaskDataType")
    public CommonResponse<?> getTaskDataType() {
        List<SelectVo> ret = new ArrayList<>();
        for(TaskDataTypeEnum temp:TaskDataTypeEnum.values()) {
            ret.add(new SelectVo(temp.getDesc(), temp.getType().toString()));
        }
        return CommonResponse.success(ret);
    }
}
