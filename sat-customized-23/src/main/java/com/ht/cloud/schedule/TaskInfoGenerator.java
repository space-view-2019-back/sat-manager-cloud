package com.ht.cloud.schedule;

import cn.hutool.core.io.file.FileWriter;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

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

    /**
     * 每晚00：00生成数传任务规划文件（内容为：今天一天的数传任务）
     */
    @Scheduled(cron = "0 0 0 * * ?")
    public void generateTaskInfoFile() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime beginOfToady = DateUtil.beginOfDay(now);
        LocalDateTime endOfToady = DateUtil.endOfDay(now);
        List<BDataTransmissionTask> transmissionTasks = ServiceUtil.serviceUtil.dataTransmissionTaskService.lambdaQuery()
                .eq(BDataTransmissionTask::getSatelliteId, 8L)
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

        String taskInfoFilePath = ServiceUtil.serviceUtil.customizedEnumerate23Service.getValue("TaskInfoFilePath") + DateUtil.format(now, "yyyyMMdd") + "/";
        File outputFolder = new File(taskInfoFilePath);
        if (!outputFolder.exists()) {
            outputFolder.mkdirs();
        }
        String fileName = String.format("taskInfo_%s.json", DateUtil.format(now, "yyyyMMddHHmmss"));
        FileWriter fileWriter = new FileWriter(taskInfoFilePath + fileName, StandardCharsets.UTF_8);
        fileWriter.write(JacksonUtil.toJsonString(taskInfoFile));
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
