package com.ht.cloud.schedule;

import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.io.file.FileWriter;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.crypto.SecureUtil;
import com.alibaba.fastjson.JSON;
import com.ht.cloud.model.entity.BDataTransmissionTask;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.BStation;
import com.ht.cloud.service.IDCustomizedEnumerate23Service;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.utils.CacheUtil;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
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
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-07-21
 **/

@Slf4j
@Component
public class TaskMetaInfoGenerator {

    @Autowired
    public IDCustomizedEnumerate23Service customizedEnumerate23Service;

    @Autowired
    public IDEnumerateService enumerateService;

    /**
     * 每晚00：00生成前一天数传任务的数传任务元信息文件
     */
    @Scheduled(cron = "0 0 0 * * ?")
    public void generateTaskMetaInfoFile() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime beginOfToday = DateUtil.beginOfDay(now);
        LocalDateTime endOfToday = DateUtil.endOfDay(now);
        List<BSatellite> satelliteIdList  = enumerateService.getSatelliteList();

        satelliteIdList.forEach(satellite -> {
            List<BDataTransmissionTask> transmissionTasks = ServiceUtil.serviceUtil.dataTransmissionTaskService.lambdaQuery()
                    .eq(BDataTransmissionTask::getSatelliteId, satellite.getId())
                    .between(BDataTransmissionTask::getScheduledEndTime, beginOfToday, endOfToday)
                    .list();

            Map<Long, BStation> idStationMap = ServiceUtil.serviceUtil.stationService.list().stream().collect(Collectors.toMap(BStation::getId, e -> e));

            TaskMetaInfoFile taskMetaInfoFile = new TaskMetaInfoFile();
            List<TaskMetaInfoFileContent> contents = new ArrayList<>();
            Consumer<BDataTransmissionTask> bDataTransmissionTaskConsumer = transmissionTask -> {
                TaskMetaInfoFileContent taskMetaInfoFileContent = new TaskMetaInfoFileContent();
                taskMetaInfoFileContent.setSatelliteId(transmissionTask.getSatelliteId());
                taskMetaInfoFileContent.setCycleId(0L);
                Long stationId = transmissionTask.getStationId();
                /* 设置地面站信息 */
                if (ObjectUtil.isNotNull(stationId)) {
                    BStation bStation = idStationMap.get(stationId);
                    StationInfo stationInfo = new StationInfo();
                    stationInfo.setName(bStation.getName());
                    stationInfo.setLongitude(bStation.getLongitude());
                    stationInfo.setLatitude(bStation.getLatitude());
                    stationInfo.setAltitude(bStation.getAltitude());
                    taskMetaInfoFileContent.setStation(stationInfo);
                }
                taskMetaInfoFileContent.setStartTime(transmissionTask.getScheduledStartTime());
                taskMetaInfoFileContent.setEndTime(transmissionTask.getScheduledEndTime());
                taskMetaInfoFileContent.setDuration(new BigDecimal(transmissionTask.getScheduledDuration() / 60.0).setScale(2, BigDecimal.ROUND_HALF_DOWN).doubleValue());
                taskMetaInfoFileContent.setFrameStartAddr("");
                taskMetaInfoFileContent.setFrameEndAddr("");
                /* 设置数传帧质量信息 */
                String datFileQualityDetailJson = transmissionTask.getDatFileQualityDetail();
                if (StringUtils.isNotEmpty(datFileQualityDetailJson)) {
                    Map<String, String> datFileQualityDetail = JacksonUtil.parseObject(datFileQualityDetailJson, Map.class);
                    taskMetaInfoFileContent.setFrameTotalCount(Long.valueOf(datFileQualityDetail.get("totalCount")));
                    taskMetaInfoFileContent.setFrameValidCount(Long.valueOf(datFileQualityDetail.get("rightCount")));
                    taskMetaInfoFileContent.setFrameInvalidCount(Long.valueOf(datFileQualityDetail.get("errorCount")));
                }
                contents.add(taskMetaInfoFileContent);
            };
            transmissionTasks.forEach(bDataTransmissionTaskConsumer);

            taskMetaInfoFile.setCreateTime(now);
            taskMetaInfoFile.setContents(contents);
            String taskInfoFilePath =  String.format( CacheUtil.getEnum23Value("TaskMetaInfoFilePath"),satellite.getEnName(),DateUtil.format(now, "yyyyMMdd") );
            File outputFolder = new File(taskInfoFilePath);
            if (!outputFolder.exists()) {
                outputFolder.mkdirs();
            }
            String fileName = String.format("taskMetaInfo_%s.json", DateUtil.format(now, "yyyyMMddHHmmss"));
            File file = new File(taskInfoFilePath + fileName);
            FileWriter fileWriter = new FileWriter(file, StandardCharsets.UTF_8);
            fileWriter.write(JacksonUtil.toJsonString(taskMetaInfoFile));
            /* 发送文件到达通知 */
            this.sendTaskMetaInfoArriveMsg(file);
        });
    }

    private void sendTaskMetaInfoArriveMsg(File taskMetaInfoFile) {
        RestTemplate restTemplate = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        MediaType type = MediaType.parseMediaType("application/json; charset=UTF-8");
        headers.setContentType(type);
        headers.add("Accept", MediaType.APPLICATION_JSON.toString());

        DataFile file = new DataFile();
        file.setFileName(taskMetaInfoFile.getName());
        file.setFileSize(String.valueOf(taskMetaInfoFile.length()));
        file.setFilePath(taskMetaInfoFile.getAbsolutePath());
        file.setFileType("MCS_TASK_META_INFO");
        file.setMd5(SecureUtil.md5(taskMetaInfoFile));
        file.setCreateTime(LocalDateTimeUtil.format(LocalDateTime.now(), "yyyy-MM-dd HH:mm:ss"));

        System.out.println("发送TaskMetaInfo文件到达通知入参：" + JSON.toJSON(file));
        String arriveMsgInterfaceUrl = CacheUtil.getEnum23Value("ArriveMsgInterfaceUrl");
        String result = restTemplate.postForObject(arriveMsgInterfaceUrl, file, String.class);
        System.out.println("发送TaskMetaInfo文件到达通知返回：" + result);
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
    public class TaskMetaInfoFile {
        private LocalDateTime createTime;
        private List<TaskMetaInfoFileContent> contents;
    }

    @Data
    public class TaskMetaInfoFileContent {
        private Long satelliteId;
        private Long cycleId;
        private StationInfo station;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private Double duration;
        private String frameStartAddr;
        private String frameEndAddr;
        private Long frameTotalCount;
        private Long frameValidCount;
        private Long frameInvalidCount;
    }

    @Data
    public class StationInfo {
        private String name;
        private Double longitude;
        private Double latitude;
        private Double altitude;
    }
}
