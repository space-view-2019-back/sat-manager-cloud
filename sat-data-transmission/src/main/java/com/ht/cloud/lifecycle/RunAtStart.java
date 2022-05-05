package com.ht.cloud.lifecycle;

import java.time.LocalDateTime;
import java.util.ArrayList;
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
import com.ht.cloud.entity.BDataTransmissionFrameConfig;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.BTaskData;
import com.ht.cloud.entity.DEnumerate;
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
    private  IBTaskDataService taskDataService;
    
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
       Map<Object, Object> handleQueueMap =  redisService.hGetAll(RedisGlobalConstant.HASH_SMC_DATATRANSMISSION_QUEUE);
       if(CollectionUtil.isNotEmpty(handleQueueMap)) {
           handleQueueMap.values().forEach(queueVal->{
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
        obsObjList.sort((a,b)->a.getMetadata().getLastModified().compareTo(b.getMetadata().getLastModified()));
        for (ObsObject obsObject : obsObjList) {
            // [0] 卫星名称 [1] 文件名
            String[] obsObjInfo = obsObject.getObjectKey().split("/");
            if(obsObjInfo.length < 2) {
                continue;
            }
            String datName = obsObjInfo[1],satName = obsObjInfo[0].toUpperCase();
            if(!datName.matches("[A-Za-z0-9]{3,8}_[A-Z0-9]{8}_SC_[0-9]{8}_[0-9]{6}_[0-9]{5}_[0-9]{4}.dat")) {
                continue;
            }
            String redisKey = "SMC:IMAGE:SCANOBS:" + satName;
            Object redisVal = redisService.get(redisKey);
            if (ObjectUtil.isNotEmpty(redisVal)) {
                Long obsTime = Long.valueOf(DateUtil.format(obsObject.getMetadata().getLastModified(),"yyyyMMddHHmmss"));
                // 缓存时间之前，不需要入库
                if (Long.valueOf(redisVal.toString()) >= obsTime) {
                    continue;
                }
            }
            List<BSatellite> querySatList  = satelliteService.lambdaQuery().like(BSatellite::getEnName, satName).list();
            if(CollectionUtil.isNotEmpty(querySatList)) {
                BSatellite satInfo = querySatList.get(0);
                try {
                    generateDataTask(satInfo, obsObject, datName);
                }catch (Exception e) {
                    log.error(e.getMessage(),e);
                }
            }
            redisService.set(redisKey, DateUtil.format(obsObject.getMetadata().getLastModified(),"yyyyMMddHHmmss"));
        }
    }
    
    private  void generateDataTask(BSatellite satellite,ObsObject obsObject,String fileName){
        String[] fileInfo =   fileName.split("_");
        String bitMark = fileInfo[1];
        LocalDateTime taskStartTime = DateUtil.parseLocalDateTime(fileInfo[3]+fileInfo[4], "yyyyMMddHHmmss");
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
        Map<Long,Integer> cfgMap = JacksonUtil.parseObject(enumCfg.getValue(), new TypeReference<Map<Long,Integer>>() {});
        int threshold = 30;
        if(null != cfgMap.get(satellite.getId())) {
            threshold = cfgMap.get(satellite.getId());
        }
        LocalDateTime start = taskStartTime.minusMinutes(threshold),end=taskStartTime.plusMinutes(threshold);
        List<BDataTransmissionTask> transmissionTasks = this.dataTransmissionTaskService.lambdaQuery()
            .eq(BDataTransmissionTask::getSatelliteId,satellite.getId())
            .eq(ObjectUtil.isNotNull(station), BDataTransmissionTask::getStationId, station == null ? -1L : station.getId())
            .between(BDataTransmissionTask::getScheduledStartTime, start, end)
            .orderByDesc(BDataTransmissionTask::getScheduledStartTime)
            .list();
        if(CollectionUtil.isEmpty(transmissionTasks)) {
            log.error("{} 未匹配{}##{}到对应的数传记录",fileName,start,end);
            return;
        }
        BTaskData data = new BTaskData(2, fileName,
            obsObject.getMetadata().getContentLength() ,2, "data-transmission-raw-data", obsObject.getObjectKey(), 0, LocalDateTime.now(),  LocalDateTime.now(), TaskTypeEnum.DATA_TRANSMISSION_TASK.getType(), transmissionTasks.get(0).getId());
        data.setSatelliteId(transmissionTasks.get(0).getSatelliteId());
        taskDataService.save(data);
        log.info("{} 保存文件#{}至数据管理",satellite.getCnName(),fileName);
        try {
            List<BDataTransmissionFrameConfig> configs =   dataTransmissionFrameConfigService.lambdaQuery()
                .eq(BDataTransmissionFrameConfig::getSatelliteId, data.getSatelliteId()).eq(BDataTransmissionFrameConfig::getHandleType, 2). list();
            Map<String,String> configDetl = JacksonUtil.parseObject( configs.get(0).getHandleDetail(), new TypeReference<Map<String,String>>() {});
            if(CollectionUtil.isEmpty(configDetl)) {
                log.error("未找到虚拟信道标识 #{}",data.getSatelliteId());
                return;
            }
            log.info("{} 开始自动处理...",data.getId());
            List<String> channels = new ArrayList<>(configDetl.keySet());
            dataTransmissionController.manualHandle(data.getId(), channels);
        }catch (Exception e) {
            log.error(e.getMessage(),e);
        }
    }
}
