package com.ht.cloud.schedule;

import cn.hutool.core.io.file.FileWriter;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IDCustomizedEnumerate23Service;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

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
 * @create: 2021-07-21
 **/

@Slf4j
@Component
public class TaskMetaInfoGenerator {
    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;

    @Autowired
    private IBStationService stationService;

    @Autowired
    private IDCustomizedEnumerate23Service customizedEnumerate23Service;

    /**
     * 每晚00：00生成前一天数传任务的数传任务元信息文件
     */
    @Scheduled(cron = "0 0 0 * * ? *")
    public void generateTaskInfoFile() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime yesterday = now.minusDays(1);
        LocalDateTime beginOfYesterday = DateUtil.beginOfDay(yesterday);
        LocalDateTime endOfYesterday = DateUtil.endOfDay(yesterday);
        List<BDataTransmissionTask> transmissionTasks = dataTransmissionTaskService.lambdaQuery()
                .eq(BDataTransmissionTask::getSatelliteId, 8L)
                .between(BDataTransmissionTask::getScheduledEndTime, beginOfYesterday, endOfYesterday)
                .list();

        Map<Long, BStation> idStationMap = this.stationService.list().stream().collect(Collectors.toMap(BStation::getId, e -> e));

        TaskMetaInfoFile taskMetaInfoFile = new TaskMetaInfoFile();
        List<TaskMetaInfoFileContent> contents = new ArrayList<>();
        transmissionTasks.forEach(transmissionTask -> {
            TaskMetaInfoFileContent taskMetaInfoFileContent = new TaskMetaInfoFileContent();
            taskMetaInfoFileContent.setSatelliteId(transmissionTask.getSatelliteId());
            taskMetaInfoFileContent.setCycleId(0L);
            BStation bStation = idStationMap.get(transmissionTask.getStationId());
            StationInfo stationInfo = new StationInfo();
            stationInfo.setName(bStation.getName());
            stationInfo.setLongitude(bStation.getLongitude());
            stationInfo.setLatitude(bStation.getLatitude());
            stationInfo.setAltitude(bStation.getAltitude());
            taskMetaInfoFileContent.setStation(stationInfo);
            taskMetaInfoFileContent.setStartTime(transmissionTask.getScheduledStartTime());
            taskMetaInfoFileContent.setEndTime(transmissionTask.getScheduledEndTime());
            taskMetaInfoFileContent.setDuration(transmissionTask.getScheduledDuration() / 60.0);
            taskMetaInfoFileContent.setFrameStartAddr("");
            taskMetaInfoFileContent.setFrameEndAddr("");
            String datFileQualityDetailJson = transmissionTask.getDatFileQualityDetail();
            Map<String, String> datFileQualityDetail = JacksonUtil.parseObject(datFileQualityDetailJson, Map.class);
            taskMetaInfoFileContent.setFrameTotalCount(Long.valueOf(datFileQualityDetail.get("totalCount")));
            taskMetaInfoFileContent.setFrameValidCount(Long.valueOf(datFileQualityDetail.get("rightCount")));
            taskMetaInfoFileContent.setFrameInvalidCount(Long.valueOf(datFileQualityDetail.get("errorCount")));
            contents.add(taskMetaInfoFileContent);
        });

        taskMetaInfoFile.setCreateTime(now);
        taskMetaInfoFile.setContents(contents);

        String taskInfoFilePath = customizedEnumerate23Service.getValue("TaskMetaInfoFilePath");
        String fileName = String.format("taskMetaInfo_%s.json", DateUtil.format(now, "yyyyMMddHHmmss"));
        FileWriter fileWriter = new FileWriter(taskInfoFilePath + fileName, StandardCharsets.UTF_8);
        fileWriter.write(JacksonUtil.toJsonString(taskMetaInfoFile));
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
