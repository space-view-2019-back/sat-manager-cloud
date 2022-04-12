package com.ht.cloud.controller;

import java.io.File;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.DataTransFileInfo;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.dataHandler.DataTransmissionDataHandler;
import com.ht.cloud.entity.BDataTransmissionFrameConfig;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.BTaskData;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBDataTransmissionFrameConfigService;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IBTaskDataService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.service.feign.SatImageProcessorService;
import com.ht.cloud.service.feign.SatInformationService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.HWOBSUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.RegexUtil;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.pinyin.PinyinUtil;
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
    public  SatInformationService satInformationService;

    @Autowired
    private IBStationService stationService;
    
    @Autowired
    private SatImageProcessorService satImageProcessorServices;
    
    @Autowired 
    private IBDataTransmissionFrameConfigService dataTransmissionFrameConfigService;
    
    @Autowired
    private IRedisService redisService;
    
    @Autowired
    private IBTaskDataService taskDataService;
    
    @Autowired
    private IBSatelliteService satelliteService;
    
    @Autowired
    private RocketMQService rocketMQService;
    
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
                BDataTransmissionTask dataTransmissionTask = new BDataTransmissionTask();
                taskId = IdUtil.getSnowflake(1, 1).nextId();
                dataTransmissionTask.setId(taskId);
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
                this.dataTransmissionTaskService.lambdaUpdate()
                        .eq(BDataTransmissionTask::getId, taskId)
                        .set(BDataTransmissionTask::getActualStartTime, taskStartTime)
                        .set(BDataTransmissionTask::getActualEndTime, taskStartTime.plusMinutes(30))
                        .set(BDataTransmissionTask::getActualDuration, 1800)
                        .set(BDataTransmissionTask::getUpdateTime, LocalDateTime.now())
                        .update();
            }
        } else {
            /* 这种情况是解实时数传帧 */
            transmissionTask = this.dataTransmissionTaskService.getById(taskId);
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

        Map<String,Object> retMap = new HashMap<>();
        retMap.put("dataId", transmissionTask.getId());
        retMap.put("stationId", station.getId());
        return CommonResponse.success(retMap);
    }
    
    /**
     * @param dataId
     * @param channels
     * @return
     */
    @RequestMapping(value = "/manualHandle")
    public CommonResponse<Object> manualHandle(@RequestParam("dataId") Long dataId,@RequestParam("channels")  List<String> channels) {
        BTaskData taskData =  taskDataService.getById(dataId);
        if(ObjectUtil.isEmpty(taskData) 
            || taskData.getType() != 2 
            || taskData.getTaskType() != 2) {
            return CommonResponse.error("ID 错误");
        }
        if(CollectionUtil.isEmpty(channels)) {
            return CommonResponse.error("请选择渠道号");
        }
        String reidsKey = "manualHandle:"+dataId;
        if( redisService.hasKey(reidsKey)) {
            return CommonResponse.success("正在处理");  
        }
        BSatellite satellite = satelliteService.getById(taskData.getSatelliteId());
        String datPath = File.separator+"sat_data"+ File.separator+satellite.getEnName()+ File.separator;
        String downloadPath = datPath+taskData.getName();
        String outPath = downloadPath.substring(0,downloadPath.length()-4)+File.separator;
        
        List<BDataTransmissionFrameConfig> configs =   dataTransmissionFrameConfigService.lambdaQuery()
            .eq(BDataTransmissionFrameConfig::getSatelliteId, taskData.getSatelliteId()).eq(BDataTransmissionFrameConfig::getHandleType, 2). list();
        if(CollectionUtil.isEmpty(configs)) {
            log.error("未找到虚拟信道标识 #{}",taskData.getSatelliteId());
            return CommonResponse.error("未找到虚拟信道标识");
        }
        Map<String,String> configDetl = JacksonUtil.parseObject( configs.get(0).getHandleDetail(), new TypeReference<Map<String,String>>() {});
        if(CollectionUtil.isEmpty(configDetl)) {
            log.error("未找到虚拟信道标识 #{}",taskData.getSatelliteId());
            return CommonResponse.error("未找到虚拟信道标识");
        }
       
        List<String> handleChannels = new ArrayList<>();
        for (String channel: configDetl.keySet()) {
            if(channels.contains(channel)) {
                handleChannels.add(configDetl.get(channel));
            }
        }
        if(CollectionUtil.isEmpty(handleChannels)) {
            return CommonResponse.success();
        }
        CachedThreadPoolSingleton.getInstance().execute(()->{
            Long stationId = null,taskId = null;
            boolean isSuccess = false;
            //已经完成分包
            if(taskData.getStatus() == 3) {
                isSuccess = true;
                taskId = taskData.getTaskId();
                BDataTransmissionTask taskEty =  dataTransmissionTaskService.getById(taskId);
                if(ObjectUtil.isEmpty(taskEty)) {
                    log.error("未匹配到数传任务{}",taskId);
                    return;
                }
                stationId = taskEty.getStationId();
            }else {
                log.info("开始从OBS下载文件 {}",taskData.getPath(), downloadPath);
                //统一从OBS上下载
                HWOBSUtil.multipartDownload("data-transmission-raw-data", taskData.getPath(), downloadPath);
                redisService.set(reidsKey, reidsKey);
                log.info("{} 开始处理 {}",taskData.getSatelliteId(),taskData.getPath());
                CommonResponse<Object> handleRet = CommonResponse.error("");
                try {
                    handleRet = handleDataTransmissionFile(taskData.getSatelliteId(), null, downloadPath, outPath);
                }catch (Exception e) {
                    log.error(e.getMessage(),e);
                }finally {
                    redisService.del(reidsKey);
                }
                log.info("{} 完成处理 {}",taskData.getSatelliteId(),taskData.getPath());
                isSuccess = handleRet.isStatus();
                if(!isSuccess) {
                    return;
                }
                Map<String,Object> retMap = (Map<String, Object>)handleRet.getInfo();
                taskId = Long.valueOf(retMap.get("dataId").toString());
                stationId = ObjectUtil.isEmpty(retMap.get("stationId"))?null: Long.valueOf(retMap.get("stationId").toString());
                Long fTaskId = taskId;
                CachedThreadPoolSingleton.getInstance().execute(()->{
                    satInformationService.dataTransmissionEndNotify(fTaskId);
                });
                taskDataService.lambdaUpdate().set(BTaskData::getStatus, isSuccess?3:4).eq(BTaskData::getId, taskData.getId()).update();
                //源文件删除
                new File(downloadPath).delete();
            }
            List<String> imageChannel =  handleChannels.stream().filter(fileInfo -> fileInfo.indexOf("载荷") > -1).collect(Collectors.toList());
            List<String> aisChannel =  handleChannels.stream().filter(fileInfo -> fileInfo.indexOf("AIS") > -1).collect(Collectors.toList());
            channelDatHandly(imageChannel, datPath, outPath, satellite, taskData, stationId, 1);
            channelDatHandly(aisChannel, datPath, outPath, satellite, taskData, stationId, 0);
        });
        return CommonResponse.success();  
    }
    
    private void channelDatHandly(List<String> dataChannels,String datPath,String outPath,BSatellite satellite,BTaskData taskData,Long stationId, int type) {
        if(CollectionUtil.isNotEmpty(dataChannels)) {
            dataChannels.forEach(channelName->{
                String filePath = outPath+channelName+".dat";
                File chekFile = new File(filePath);
                if(FileUtil.size(chekFile) > 0) {
                    log.info("{} 推送至MQ {}",satellite.getEnName(),filePath);
                    String subPath = PinyinUtil.getFirstLetter(channelName,"").toUpperCase();
                    DataTransFileInfo pushInfo = new DataTransFileInfo(satellite.getId(),filePath,chekFile.getName(),outPath+subPath,taskData.getId().toString());
                    if(type ==1 ) {
                        pushInfo.setDownloadPath(datPath);
                        pushInfo.setStationId(stationId);
                        satImageProcessorServices.handleImageData(pushInfo);
                    }else {
                        String bucketFilePath = filePath.substring(8).replaceAll("\\\\", "/");
                        HWOBSUtil.multipartUpload("data-transmission-raw-data", bucketFilePath, chekFile);
                        pushInfo.setSroucePath(bucketFilePath);
                        pushInfo.setOutPath(filePath);
                        rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_RELEASE_AIS_MSG, pushInfo);
                        chekFile.delete();
                    }
                }else {
                    log.info("{} #{}文件大小为0，跳过",satellite.getEnName(),filePath);
                }
            });
        }
    }
}
