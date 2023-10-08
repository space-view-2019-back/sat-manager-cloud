package com.ht.cloud.schedule;

import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.io.file.FileWriter;
import cn.hutool.crypto.SecureUtil;
import com.alibaba.fastjson.JSON;
import com.ht.cloud.model.entity.BDataTransmissionTask;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.BStation;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IDCustomizedEnumerate23Service;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.utils.CacheUtil;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.io.File;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-07-20
 **/

@Slf4j
@Component
public class TaskInfoGenerator {

    @Autowired
    public IDCustomizedEnumerate23Service customizedEnumerate23Service;

    @Autowired
    public IDEnumerateService enumerateService;

    @Autowired
    public IBSatelliteService satelliteService;

    /**
     * 每晚00：00生成数传任务规划文件（内容为：今天一天的数传任务）
     */
    @Scheduled(cron = "0 0 0 * * ?")
    public void generateTaskInfoFile() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime beginOfToady = DateUtil.beginOfDay(now);
        LocalDateTime endOfToady = DateUtil.endOfDay(now);
        List<BSatellite> satelliteIdList  = enumerateService.getSatelliteList();

        satelliteIdList.forEach(satellite -> {
            List<BDataTransmissionTask> transmissionTasks = ServiceUtil.serviceUtil.dataTransmissionTaskService.lambdaQuery()
                    .eq(BDataTransmissionTask::getSatelliteId, satellite.getId())
                    .between(BDataTransmissionTask::getScheduledStartTime, beginOfToady, endOfToady)
                    .orderByAsc(BDataTransmissionTask::getScheduledStartTime)
                    .list();
            Map<Long, BStation> idStationMap = ServiceUtil.serviceUtil.stationService.list().stream().collect(Collectors.toMap(BStation::getId, e -> e));
            TaskInfoFile taskInfoFile = new TaskInfoFile();
            List<TaskInfoFileContent> contents = new ArrayList<>();
            transmissionTasks.forEach(transmissionTask -> {
                TaskInfoFileContent taskInfoFileContent = new TaskInfoFileContent();
                taskInfoFileContent.setSatelliteId(transmissionTask.getSatelliteId());
                taskInfoFileContent.setCycleId(0L);
                BStation bStation = idStationMap.get(transmissionTask.getStationId());
                StationInfo stationInfo = new StationInfo();
                stationInfo.setName(bStation.getName());
                stationInfo.setLongitude(bStation.getLongitude());
                stationInfo.setLatitude(bStation.getLatitude());
                stationInfo.setAltitude(bStation.getAltitude());
                taskInfoFileContent.setStation(stationInfo);
                taskInfoFileContent.setStartTime(transmissionTask.getScheduledStartTime());
                taskInfoFileContent.setEndTime(transmissionTask.getScheduledEndTime());
                taskInfoFileContent.setDuration(new BigDecimal(transmissionTask.getScheduledDuration() / 60.0).setScale(2, BigDecimal.ROUND_HALF_DOWN).doubleValue());
                taskInfoFileContent.setFrameStartAddr("");
                taskInfoFileContent.setFrameEndAddr("");
                contents.add(taskInfoFileContent);
            });
            taskInfoFile.setCreateTime(now);
            taskInfoFile.setContents(contents);
            String taskInfoFilePath =  String.format( CacheUtil.getEnum23Value("TaskInfoFilePath"),satellite.getEnName(),DateUtil.format(now, "yyyyMMdd") );
            File outputFolder = new File(taskInfoFilePath);
            if (!outputFolder.exists()) {
                outputFolder.mkdirs();
            }
            String fileName = String.format("taskInfo_%s.json", DateUtil.format(now, "yyyyMMddHHmmss"));
            File file = new File(taskInfoFilePath + fileName);
            FileWriter fileWriter = new FileWriter(file, StandardCharsets.UTF_8);
            fileWriter.write(JacksonUtil.toJsonString(taskInfoFile));
            /* 发送文件到达通知 */
            this.sendTaskInfoArriveMsg(file);
        });
    }

    private void sendTaskInfoArriveMsg(File taskInfoFile) {
        RestTemplate restTemplate = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        MediaType type = MediaType.parseMediaType("application/json; charset=UTF-8");
        headers.setContentType(type);
        headers.add("Accept", MediaType.APPLICATION_JSON.toString());

        DataFile file = new DataFile();
        file.setFileName(taskInfoFile.getName());
        file.setFileSize(String.valueOf(taskInfoFile.length()));
        file.setFilePath(taskInfoFile.getAbsolutePath());
        file.setFileType("MCS_TASK_INFO");
        file.setMd5(SecureUtil.md5(taskInfoFile));
        file.setCreateTime(LocalDateTimeUtil.format(LocalDateTime.now(), "yyyy-MM-dd HH:mm:ss"));

        System.out.println("发送TaskInfo文件到达通知入参：" + JSON.toJSON(file));
        String arriveMsgInterfaceUrl = CacheUtil.getEnum23Value("ArriveMsgInterfaceUrl");
        String result = restTemplate.postForObject(arriveMsgInterfaceUrl, file, String.class);
        System.out.println("发送TaskInfo文件到达通知返回：" + result);
    }

    @Data
    public class DataFile {
        private String fileName;
        private String fileSize;
        private String filePath;
        private String fileType;
        private String md5;
        private String createTime;
    }


    @Data
    public class TaskInfoFile {
        private LocalDateTime createTime;
        private List<TaskInfoFileContent> contents;
    }

    @Data
    public class TaskInfoFileContent {
        private Long satelliteId;
        private Long cycleId;
        private StationInfo station;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private Double duration;
        private String frameStartAddr;
        private String frameEndAddr;
    }

    @Data
    public class StationInfo {
        private String name;
        private Double longitude;
        private Double latitude;
        private Double altitude;
    }
}
