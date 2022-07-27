package com.ht.cloud.controller;

import java.io.File;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.DataTransFileInfo;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.dataHandler.DataTransmissionDataHandler;
import com.ht.cloud.dto.TaskDataHandleDTO;
import com.ht.cloud.dto.TaskDataHandleTypeDTO;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.BTaskData;
import com.ht.cloud.enums.TaskDataStatusEnum;
import com.ht.cloud.enums.TaskDataSubTypeEnum;
import com.ht.cloud.enums.TaskDataTypeEnum;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IBTaskDataService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.thread.DataHandleInfo;
import com.ht.cloud.thread.DataHandleThread;
import com.ht.cloud.util.ServiceUtil;
import com.ht.cloud.utils.CommonUtil;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.HWOBSUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.RegexUtil;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-07-20
 **/

@RestController
@Slf4j
@RequestMapping("/dataTransmission")
public class DataTransmissionController {
    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;

    @Autowired
    private IBStationService stationService;

    @Autowired
    private IRedisService redisService;

    @Autowired
    private IBTaskDataService taskDataService;

    @Autowired
    private IBSatelliteService satelliteService;

    /**
     * 处理数传数据
     */
    @RequestMapping(value = "/handleDataTransmissionFile")
    public CommonResponse<Object> handleDataTransmissionFile(Long satelliteId, Long taskId, String sourceFilePath, String outputFolderPath) {
        Matcher matcher = RegexUtil.getMatcher("20[0-9]{6}_[0-9]{6}", sourceFilePath);
        if (!matcher.find()) {
            return CommonResponse.error(String.format("数传文件%s中不存在数传任务实际开始时间!", sourceFilePath));
        }
        LocalDateTime taskStartTime = DateUtil.toLocalDateTime(matcher.group(), "yyyyMMdd_HHmmss");

        File outputFolder = new File(outputFolderPath);
        if (!outputFolder.exists()) {
            outputFolder.mkdirs();
        }
        /* 获取站点信息 */
        matcher = RegexUtil.getMatcher("_(.*)_SC", new File(sourceFilePath).getName());
        BStation station = null;
        if (matcher.find()) {
            /* 若文件名中存在站点标识 */
            String bitMark = matcher.group(1);
            log.info("检测到数传文件名中存在地面站标识{}..", bitMark);
            List<BStation> stations = this.stationService.lambdaQuery().eq(BStation::getBitMark, bitMark).list();
            if (CollectionUtil.isNotEmpty(stations)) {
                station = stations.get(0);
                log.info("数传文件中的地面站标识{}在数据库中存在，为{}", bitMark, station.getName());
            } else {
                log.info("数传文件中的地面站标识{}在数据库中不存在!!!", bitMark);
            }
        }

        /* 获取对应的数传任务 */
        BDataTransmissionTask transmissionTask;
        int threshold = 30;
        if (taskId == null) {
            /* taskId为空的情况是解文件数传 */
            List<BDataTransmissionTask> transmissionTasks = this.dataTransmissionTaskService.lambdaQuery()
                    .eq(BDataTransmissionTask::getSatelliteId, satelliteId)
                    .eq(ObjectUtil.isNotNull(station), BDataTransmissionTask::getStationId, station == null ? -1L : station.getId())
                    .between(BDataTransmissionTask::getScheduledStartTime, taskStartTime.minusMinutes(threshold), taskStartTime.plusMinutes(threshold))
                    .list();

            if (CollectionUtil.isEmpty(transmissionTasks)) {
                LocalDateTime taskEndTime = taskStartTime.plusMinutes(30);
                LocalDateTime now = LocalDateTime.now();
                BSatellite satellite = this.satelliteService.getById(satelliteId);
                BDataTransmissionTask dataTransmissionTask = new BDataTransmissionTask();
                taskId = IdUtil.getSnowflake(1, 1).nextId();
                dataTransmissionTask.setId(taskId);
                dataTransmissionTask.setCode(satellite.getEnName().toUpperCase() + "_" + DateUtil.format(taskStartTime, "yyMMddHHmm"));
                dataTransmissionTask.setScheduledStartTime(taskStartTime);
                dataTransmissionTask.setScheduledEndTime(taskEndTime);
                dataTransmissionTask.setScheduledDuration(1800);
                dataTransmissionTask.setActualStartTime(taskStartTime);
                dataTransmissionTask.setActualEndTime(taskEndTime);
                dataTransmissionTask.setActualDuration(1800);
                dataTransmissionTask.setMaxElevation(0.0F);
                dataTransmissionTask.setMinElevation(0.0F);
                dataTransmissionTask.setDescription("数传文件解析自动创建的圈次");
                dataTransmissionTask.setSatelliteId(satelliteId);
                dataTransmissionTask.setUpdateTime(now);
                dataTransmissionTask.setCreateTime(now);
                dataTransmissionTask.setDatFileParseFlag(0);
                dataTransmissionTask.setInstructionSendFlag(0);
                dataTransmissionTask.setDatFilePath(sourceFilePath);
                if (ObjectUtil.isNotNull(station)) {
                    dataTransmissionTask.setStationId(station.getId());
                }
                this.dataTransmissionTaskService.save(dataTransmissionTask);
                String errorInfo = "获取不到数传文件" + sourceFilePath + "对应的数传任务，已自动创建对应任务";
                log.info(errorInfo);
                transmissionTask = dataTransmissionTask;
            } else {
                transmissionTask = transmissionTasks.get(0);
                taskId = transmissionTask.getId();
                transmissionTask.setActualStartTime(taskStartTime);
                updateDataTaskTime(taskId, taskStartTime);
            }
        } else {
            /* 这种情况是解实时数传帧 */
            transmissionTask = this.dataTransmissionTaskService.getById(taskId);
            updateDataTaskTime(taskId, taskStartTime);
        }

        /* 将datFile状态置为解析中 */
        this.dataTransmissionTaskService.lambdaUpdate()
                .eq(BDataTransmissionTask::getId, taskId)
                .set(BDataTransmissionTask::getDatFilePath, sourceFilePath)
                .set(BDataTransmissionTask::getDatFileParseFlag, 1)
                .set(BDataTransmissionTask::getUpdateTime, LocalDateTime.now())
                .set(BDataTransmissionTask::getDatFileSize, new File(sourceFilePath).length())
                .update();

        DataTransmissionDataHandler dataHandler = new DataTransmissionDataHandler(satelliteId, taskId, sourceFilePath, outputFolderPath);
        /* 数传文件解析 */
        try {
            dataHandler.handleFile();
            /* 将datFile状态置为解析成功 */
            this.dataTransmissionTaskService.lambdaUpdate()
                    .eq(BDataTransmissionTask::getId, taskId)
                    .set(BDataTransmissionTask::getDatFileParseFlag, 2)
                    .set(BDataTransmissionTask::getUpdateTime, LocalDateTime.now())
                    .update();
        } catch (Exception e) {
            e.printStackTrace();
            /* 将datFile状态置为解析失败 */
            this.dataTransmissionTaskService.lambdaUpdate()
                    .eq(BDataTransmissionTask::getId, taskId)
                    .set(BDataTransmissionTask::getDatFileParseFlag, 3)
                    .set(BDataTransmissionTask::getUpdateTime, LocalDateTime.now())
                    .update();
            log.error("数传文件{}解析失败", sourceFilePath);
            return CommonResponse.error(e.getMessage());
        }

        /* 文件名中获取不到地面站，尝试从任务中获取地面站 */
        if (ObjectUtil.isNull(station)) {
            /* 若文件名中无站点标识 */
            log.info("检测到数传文件名中不存在地面站标识！");
            Long stationId = transmissionTask.getStationId();
            station = this.stationService.getById(stationId);
        }

        /* 文件名与任务中均无地面站，设地面站为未知 */
        if (ObjectUtil.isNull(station)) {
            station = new BStation();
            station.setName("未知");
            station.setEnName("unknown");
            station.setLongitude(0.0D);
            station.setLatitude(0.0D);
        }

        Map<String, Object> retMap = new HashMap<>();
        retMap.put("dataId", transmissionTask.getId());
        retMap.put("stationId", station.getId());
        return CommonResponse.success(retMap);
    }
    
    private void updateDataTaskTime(Long taskId,LocalDateTime taskStartTime){
        this.dataTransmissionTaskService.lambdaUpdate()
                .eq(BDataTransmissionTask::getId, taskId)
                .set(BDataTransmissionTask::getActualStartTime, taskStartTime)
                .set(BDataTransmissionTask::getActualEndTime, taskStartTime.plusMinutes(30))
                .set(BDataTransmissionTask::getActualDuration, 1800)
                .set(BDataTransmissionTask::getUpdateTime, LocalDateTime.now())
                .update();
    }

    /**
     * 手动分包，处理逻辑
     * @param handleConfig
     * @return
     */
    @RequestMapping(value = "/manualHandle")
    public CommonResponse<Object> manualHandle(@RequestBody TaskDataHandleDTO handleConfig) {
        List<TaskDataHandleTypeDTO> handleInfos = handleConfig.getHandleDetail();
        handleInfos.sort((a,b)->a.getHandleType().compareTo(b.getHandleType()));
        //多个请求，第一个为分包，其他的为对应处理类型
        TaskDataHandleTypeDTO handleInfo = handleInfos.get(0);
        Long dataId = Long.valueOf(handleInfo.getSelected().get(0).toString());
        BTaskData taskData = taskDataService.getById(dataId);
        TaskDataTypeEnum taskTypeEnum = TaskDataTypeEnum.getEnumByType(handleInfo.getHandleType());
        if (ObjectUtil.isEmpty(taskData) 
                || ObjectUtil.isEmpty(taskTypeEnum)) {
            return CommonResponse.error("ID 错误");
        }
        taskDataService.updateGroupId(dataId,handleConfig.getGroupId());
        TaskDataHandleTypeDTO aisConfig = CommonUtil.getTaskDataHandleType(handleInfos, TaskDataTypeEnum.AIS_FILE.getType());
        if (ObjectUtil.isNotEmpty(aisConfig)
            && !Boolean.valueOf(CommonUtil.getOptionVal(aisConfig.getOptions(), TaskDataSubTypeEnum.AIS_OVERRIDE)) ) {
            log.info("AIS回放 {} ", taskData.getPath());
            BTaskData aisData = taskDataService.lambdaQuery().eq(BTaskData::getParentId,handleConfig.getDataId()).eq(BTaskData::getType,TaskDataTypeEnum.AIS_FILE).one();
            if(ObjectUtil.isNotEmpty(aisData) &&  HWOBSUtil.hasObjectMetadata(aisData.getPathConfig(),aisData.getPath())) {
                DataTransFileInfo pushInfo = new DataTransFileInfo(aisData.getId(), aisData.getPath(), aisData.getName(), ServiceUtil.getRootPath() + aisData.getPath(), aisData.getTaskId().toString());
                ServiceUtil.serviceUtil.rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_RELEASE_AIS_MSG, pushInfo);
                return CommonResponse.success();
            }
            log.info("OBS不存在数据 {} ",taskData.getPath());
            return CommonResponse.error("OBS不存在数据,请先分包或选择覆盖");
        }
        
        String reidsKey = "manualHandle:" + dataId;
        if (redisService.hasKey(reidsKey)) {
            return CommonResponse.success("正在处理");
        }
        ServiceUtil.serviceUtil.newSingleThreadPool.execute(new DataHandleThread(new DataHandleInfo(taskData, reidsKey,taskTypeEnum, handleConfig)));
        return CommonResponse.success();
    }

    /**
     * 手动处理渠道dat
     * @param channelDatPath
     * @param taskDataId
     * @return
     */
    @RequestMapping(value = "/manualHandleChannelDat")
    public CommonResponse<Object> autoHandleChannelDat(@RequestParam  String channelDatPath,@RequestParam  Long taskDataId) {
        BTaskData taskData =  taskDataService.getById(taskDataId);
        if(ObjectUtil.isEmpty(taskData)) {
            return CommonResponse.error("卫星ID错误");
        }
        BSatellite satellite = satelliteService.getById(taskData.getSatelliteId());
        if(ObjectUtil.isEmpty(satellite)) {
            return CommonResponse.error("卫星ID错误");
        }
        
        String reidsKey = "manualHandleChannelDat:" + taskDataId;
        if (redisService.hasKey(reidsKey)) {
            return CommonResponse.success("正在处理");
        }
        List<TaskDataHandleTypeDTO> dbHandleTypes =  JacksonUtil.parseObject(satellite.getHandleDataConfig(),new TypeReference<List<TaskDataHandleTypeDTO>>() {} ); 
        dbHandleTypes.sort((a,b)->a.getHandleType().compareTo(b.getHandleType()));
        dbHandleTypes.remove(new TaskDataHandleTypeDTO(TaskDataTypeEnum.TELEMETRY_FRAME_FILE.getType()));
        taskData.setHandleConfig(JacksonUtil.toJsonString(dbHandleTypes.get(0)));
        ServiceUtil.serviceUtil.taskDataService.updateTaskDataStatus(taskData.getId(),null, TaskDataStatusEnum.HANDLE_SUCCESS);
        TaskDataHandleTypeDTO dataTransCfg =  dbHandleTypes.get(0);
        dataTransCfg.setName(dataTransCfg.getName()+"_实时数传");
        dataTransCfg.setSelected(Arrays.asList(taskData.getId()));
        TaskDataHandleDTO handleDto =  new TaskDataHandleDTO(null, taskData.getGroupId(),taskData.getId(), dbHandleTypes);
        DataHandleInfo  handleInfo = new DataHandleInfo(taskData, reidsKey,TaskDataTypeEnum.DATA_TRANSMISSION_TASK_FILE, handleDto);
        handleInfo.setChannelDatPath(channelDatPath);
        handleInfo.setStationId(dataTransmissionTaskService.getById(taskData.getTaskId()).getStationId());
        ServiceUtil.serviceUtil.newSingleThreadPool.execute(new DataHandleThread(handleInfo));
        return CommonResponse.success();
    }

}
