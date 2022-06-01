package com.ht.cloud.lifecycle;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.controller.DataTransmissionController;
import com.ht.cloud.dto.TaskDataHandleDTO;
import com.ht.cloud.dto.TaskDataHandleTypeDTO;
import com.ht.cloud.entity.BDataTransmissionFrameConfig;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.BTaskData;
import com.ht.cloud.entity.DEnumerate;
import com.ht.cloud.enums.FilePathTypeEnum;
import com.ht.cloud.enums.TaskDataStatusEnum;
import com.ht.cloud.enums.TaskDataTypeEnum;
import com.ht.cloud.enums.TaskTypeEnum;
import com.ht.cloud.netty.factory.NettyClientFactory;
import com.ht.cloud.service.IBDataTransmissionFrameConfigService;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IBTaskDataService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.thread.DataHandleInfo;
import com.ht.cloud.thread.DataHandleThread;
import com.ht.cloud.util.ServiceUtil;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.HWOBSUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.obs.services.model.ObsObject;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-07
 **/


@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {

    @Autowired
    IBDataTransmissionFrameConfigService dataTransmissionFrameConfigService;

    @Autowired
    private IBTaskDataService taskDataService;

    @Autowired
    private IRedisService redisService;

    @Autowired
    private IBStationService stationService;

    @Autowired
    private IDEnumerateService enumerateService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;

    @Autowired
    private DataTransmissionController dataTransmissionController;

    @Override
    public void run(ApplicationArguments args) {
        this.cacheSatIdBDataTransmissionFrameConfigsMap();
        NettyClientFactory.startTcpClient();
        this.initHandleQueue();
    }

    private void initHandleQueue() {
        Map<Object, Object> handleQueueMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_DATATRANSMISSION_QUEUE);
        if (CollectionUtil.isNotEmpty(handleQueueMap)) {
            handleQueueMap.values().forEach(queueVal -> {
                ServiceUtil.serviceUtil.newSingleThreadPool.execute(new DataHandleThread(JacksonUtil.parseObject(queueVal.toString(), DataHandleInfo.class)));
            });
        }
    }

    /**
     * key-satelliteId value-dataTransmissionFrameConfigs的Map
     */
    private void cacheSatIdBDataTransmissionFrameConfigsMap() {
        Map<String, String> satIdBDataTransmissionFrameConfigsMap = new HashMap<>();
        this.dataTransmissionFrameConfigService.lambdaQuery()
                .orderByAsc(BDataTransmissionFrameConfig::getSatelliteId, BDataTransmissionFrameConfig::getId)
                .list().stream().collect(Collectors.groupingBy(BDataTransmissionFrameConfig::getSatelliteId))
                .forEach((satId, bDataTransmissionFrameConfigs) -> {
                    satIdBDataTransmissionFrameConfigsMap.put(String.valueOf(satId), JacksonUtil.toJsonString(bDataTransmissionFrameConfigs));
                });
        ServiceUtil.serviceUtil.redisService.hSetAll(RedisGlobalConstant.HASH_SMC_DATATRANSMISSION_BDATATRANSMISSIONFRAMECONFIG, satIdBDataTransmissionFrameConfigsMap);
    }

    @Scheduled(cron = "0 0/1 * * * ?")
    public void scanObsFile() {
        List<ObsObject> obsObjList = HWOBSUtil.listObjects("data-transmission-raw-data");
        obsObjList.sort(Comparator.comparing(a -> a.getMetadata().getLastModified()));
        for (ObsObject obsObject : obsObjList) {
            // [0] 卫星名称 [1] 文件名
            String[] obsObjInfo = obsObject.getObjectKey().split("/");
            if (obsObjInfo.length < 2) {
                continue;
            }
            String datName = obsObjInfo[1], satName = obsObjInfo[0].toUpperCase();
            if (!datName.matches("[A-Za-z0-9]{3,8}_[A-Z0-9]{8}_SC_[0-9]{8}_[0-9]{6}_[0-9]{5}_[0-9]{4}.dat")) {
                continue;
            }
            String redisKey = "SMC:IMAGE:SCANOBS:" + satName;
            Object redisVal = redisService.get(redisKey);
            if (ObjectUtil.isNotEmpty(redisVal)) {
                Long obsTime = Long.valueOf(DateUtil.format(obsObject.getMetadata().getLastModified(), "yyyyMMddHHmmss"));
                // 缓存时间之前，不需要入库
                if (Long.valueOf(redisVal.toString()) >= obsTime) {
                    continue;
                }
            }
            List<BSatellite> querySatList = satelliteService.lambdaQuery().like(BSatellite::getEnName, satName).list();
            if (CollectionUtil.isNotEmpty(querySatList)) {
                BSatellite satInfo = querySatList.get(0);
                try {
                    generateDataTask(satInfo, obsObject, datName);
                } catch (Exception e) {
                    log.error(e.getMessage(), e);
                }
            }
            redisService.set(redisKey, DateUtil.format(obsObject.getMetadata().getLastModified(), "yyyyMMddHHmmss"));
        }
    }

    private void generateDataTask(BSatellite satellite, ObsObject obsObject, String fileName) {
        String[] fileInfo = fileName.split("_");
        String bitMark = fileInfo[1];
        LocalDateTime taskStartTime = DateUtil.parseLocalDateTime(fileInfo[3] + fileInfo[4], "yyyyMMddHHmmss");
        BStation station = null;
        log.info("检测到数传文件名中存在地面站标识{}..", bitMark);
        List<BStation> stations = this.stationService.lambdaQuery().eq(BStation::getBitMark, bitMark).list();
        if (CollectionUtil.isNotEmpty(stations)) {
            station = stations.get(0);
            log.info("数传文件中的地面站标识{}在数据库中存在，为{}", bitMark, station.getName());
        } else {
            log.info("数传文件中的地面站标识{}在数据库中不存在!!!", bitMark);
        }
        DEnumerate enumCfg = enumerateService.lambdaQuery().eq(DEnumerate::getLabel, "DataTransIntervalTime").one();
        Map<Long, Integer> cfgMap = JacksonUtil.parseObject(enumCfg.getValue(), new TypeReference<Map<Long, Integer>>() {
        });
        int threshold = 30;
        if (null != cfgMap.get(satellite.getId())) {
            threshold = cfgMap.get(satellite.getId());
        }
        LocalDateTime start = taskStartTime.minusMinutes(threshold), end = taskStartTime.plusMinutes(threshold);
        List<BDataTransmissionTask> transmissionTasks = this.dataTransmissionTaskService.lambdaQuery()
                .eq(BDataTransmissionTask::getSatelliteId, satellite.getId())
                .eq(ObjectUtil.isNotNull(station), BDataTransmissionTask::getStationId, station == null ? -1L : station.getId())
                .eq(BDataTransmissionTask::getDatFileParseFlag,0)
                .between(BDataTransmissionTask::getScheduledStartTime, start, end)
                .orderByDesc(BDataTransmissionTask::getScheduledStartTime)
                .list();
        if (CollectionUtil.isEmpty(transmissionTasks)) {
            log.error("{} 未匹配{}##{}到对应的数传记录", fileName, start, end);
            return;
        }
        try {
            List<TaskDataHandleTypeDTO> dbHandleTypes =  JacksonUtil.parseObject(satellite.getHandleDataConfig(),new TypeReference<List<TaskDataHandleTypeDTO>>() {} ); 
            dbHandleTypes.sort((a,b)->a.getHandleType().compareTo(b.getHandleType()));
            dbHandleTypes.remove(new TaskDataHandleTypeDTO(TaskDataTypeEnum.TELEMETRY_FRAME_FILE.getType()));
            /*任务数据入库*/
            BTaskData data = new BTaskData(
                TaskDataTypeEnum.DATA_TRANSMISSION_TASK_FILE,
                fileName, obsObject.getMetadata().getContentLength(),
                FilePathTypeEnum.OBS, "data-transmission-raw-data", obsObject.getObjectKey(),
                TaskDataStatusEnum.WAITING,
                LocalDateTime.now(), LocalDateTime.now(),
                TaskTypeEnum.DATA_TRANSMISSION_TASK, transmissionTasks.get(0).getId(),
                IdUtil.getSnowflake(0, 0).nextId());
            data.setHandleConfig(JacksonUtil.toJsonString(dbHandleTypes.get(0)));
            data.setSatelliteId(transmissionTasks.get(0).getSatelliteId());
            taskDataService.save(data);
            ServiceUtil.serviceUtil.taskDataService.updateTaskDataStatus(data.getId(),null, TaskDataStatusEnum.WAITING);
            log.info("{} 保存文件#{}至数据管理", satellite.getCnName(), fileName);
            TaskDataHandleTypeDTO dataTransCfg =  dbHandleTypes.get(0);
            dataTransCfg.setName(dataTransCfg.getName()+"_自动");
            dataTransCfg.setSelected(Arrays.asList(data.getId()));
            dataTransmissionController.manualHandle(new TaskDataHandleDTO(null, data.getGroupId(),data.getId(), dbHandleTypes));
        } catch (Exception e) {
            log.error(e.getMessage(), e);
        }
    }
}
