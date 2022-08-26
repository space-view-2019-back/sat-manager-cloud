package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.io.file.FileWriter;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.crypto.SecureUtil;
import cn.hutool.extra.ftp.AbstractFtp;
import cn.hutool.extra.ftp.FtpMode;
import com.alibaba.fastjson.JSON;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.FramePlayBackConfig;
import com.ht.cloud.dataHandler.DataTransmissionDataHandler;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BFtpConfig;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBFtpConfigService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IDCustomizedEnumerate23Service;
import com.ht.cloud.utils.*;
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.io.FileUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.regex.Matcher;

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
    IBDataTransmissionTaskService dataTransmissionTaskService;

    @Autowired
    IBStationService stationService;

    @Autowired
    private IDCustomizedEnumerate23Service customizedEnumerate23Service;

    @Autowired
    private IBFtpConfigService ftpConfigService;

    /**
     * 处理数传数据
     */
    @RequestMapping(value = "/handleDataTransmissionFile")
    public CommonResponse<Object> handleDataTransmissionFile(Long satelliteId, Long taskId, String sourceFilePath) {
        Matcher matcher = RegexUtil.getMatcher("20[0-9]{6}_[0-9]{6}", sourceFilePath);
        if (!matcher.find()) {
            return CommonResponse.error(String.format("数传文件%s中不存在数传任务实际开始时间!", sourceFilePath));
        }
        LocalDateTime taskStartTime = DateUtil.toLocalDateTime(matcher.group(), "yyyyMMdd_HHmmss");

        String outputFolderPath = customizedEnumerate23Service.getValue("DataTransmissionOutputFolderPath") + DateUtil.format(taskStartTime, "yyyyMMdd") + "/";
        File outputFolder = new File(outputFolderPath);
        if (!outputFolder.exists()) {
            outputFolder.mkdirs();
        }

        /* 获取卫星信息 */
        BSatellite satellite = ServiceUtil.serviceUtil.satelliteService.getById(satelliteId);

        /* 获取站点信息 */
        matcher = RegexUtil.getMatcher("_(.*)_SC", sourceFilePath);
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
        int threshold = Integer.parseInt(customizedEnumerate23Service.getValue("HandleDataTransmissionFileTaskTimeThreshold"));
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

        /* 获取过境时间信息 */
        LocalDateTime scheduledStartTime = transmissionTask.getScheduledStartTime();
        LocalDateTime scheduledEndTime = transmissionTask.getScheduledEndTime();

        /* 获取各虚拟信道质量 */
        String virtualChannelQualityDetailJson = this.dataTransmissionTaskService.getById(taskId).getVirtualChannelQualityDetail();
        HashMap<String, LinkedHashMap> virtualChannelQualityDetail = JacksonUtil.parseObject(virtualChannelQualityDetailJson, HashMap.class);

        /* 生成定位数据 */
        LocalDateTime podStartTime = scheduledStartTime;
        LocalDateTime podEndTime = scheduledEndTime;
        int podQQ = 0;
        File posFile = new File(outputFolderPath + "定位数据.dat");
        LocalDateTime[] podTimes = new LocalDateTime[0];
        try {
            podTimes = this.getPodTimes(posFile);
        } catch (Exception e) {
            log.error("定位数据时间获取失败", e);
        }
        if (podTimes[0] != null) {
            podStartTime = podTimes[0];
            podEndTime = podTimes[1];
            podQQ = Integer.parseInt(virtualChannelQualityDetail.get("定位数据").get("rightCount").toString()) * 100
                    / Integer.parseInt(virtualChannelQualityDetail.get("定位数据").get("totalCount").toString());
        }
        long podDuration = Duration.between(podStartTime, podEndTime).getSeconds();
        String newPosName = String.format("gnosLv0_001_POD_%s.%s.%s.%s.dat",
                DateUtil.format(podStartTime, "yyyyMMddHHmmss"), podDuration, station.getEnName(), podQQ);
        File newPosFile = new File(outputFolderPath + newPosName);
        try {
            FileUtils.copyFile(posFile, newPosFile);
        } catch (IOException e) {
            e.printStackTrace();
        }
        if (posFile.exists()) {
            posFile.delete();
        }

        /* 生成载荷原始探测数据 */
        LocalDateTime occStartTime = scheduledStartTime;
        LocalDateTime occEndTime = scheduledEndTime;
        int occQQ = 0;
        File occFile = new File(outputFolderPath + "科学数据.dat");
        LocalDateTime[] occTimes = new LocalDateTime[0];
        try {
            occTimes = this.getOccTimes(occFile);
        } catch (Exception e) {
            log.error("科学数据时间获取失败", e);
        }
        if (occTimes[0] != null) {
            occStartTime = occTimes[0];
            occEndTime = occTimes[1];
            occQQ = Integer.parseInt(virtualChannelQualityDetail.get("科学数据").get("rightCount").toString()) * 100
                    / Integer.parseInt(virtualChannelQualityDetail.get("科学数据").get("totalCount").toString());
        }
        long occDuration = Duration.between(occStartTime, occEndTime).getSeconds();
        String newOccName = String.format("gnosLv0_001_OCC_%s.%s.%s.%s.dat",
                DateUtil.format(occStartTime, "yyyyMMddHHmmss"), occDuration, station.getEnName(), occQQ);
        File newOccFile = new File(outputFolderPath + newOccName);
        try {
            FileUtils.copyFile(occFile, newOccFile);
        } catch (IOException e) {
            e.printStackTrace();
        }
        if (occFile.exists()) {
            occFile.delete();
        }

        /* 生成掩星探测仪工程参数 */
        int tMxxQQ = 0;
        int rightCount = Integer.parseInt(virtualChannelQualityDetail.get("CAN数据").get("rightCount").toString());
        int totalCount = Integer.parseInt(virtualChannelQualityDetail.get("CAN数据").get("totalCount").toString());
        if (totalCount != 0) {
            tMxxQQ = rightCount * 100 / totalCount;
        }
        String newTMxxName = String.format("gnosLv0_001_TMxx_%s.%s.%s.%s.dat",
                DateUtil.format(podStartTime, "yyyyMMddHHmmss"), podDuration, station.getEnName(), tMxxQQ);
        File tMxxFile = new File(outputFolderPath + "CAN数据.dat");
        File newTMxxFile = new File(outputFolderPath + newTMxxName);
        /* 从CAN数据中获取遥测帧数据 */
        try {
            String bucketName = "data-transmission-output-data";
            List<String> frames = this.getTelemetryFramesFromCanData(satellite, tMxxFile);
            File tmxxFrameDatFile = this.generateTMxxTelemetryDatFile(satellite, frames, transmissionTask);
            String tmxxFrameDatFileName = tmxxFrameDatFile.getName();
            String bucketFilePath = String.format("%s/CAN数据/telemetry_frame/%s", satellite.getEnName().toUpperCase(), tmxxFrameDatFileName);
            HWOBSUtil.multipartUpload(bucketName, bucketFilePath, tmxxFrameDatFile);

            FramePlayBackConfig config = new FramePlayBackConfig();
            TelemetryParseConfig parseConfig = new TelemetryParseConfig(taskId, transmissionTask.getActualStartTime(), true, false, false, true);
            config.setSatelliteId(satelliteId);
            config.setBucketName(bucketName);
            config.setObsFilePath(bucketFilePath);
            config.setParseConfig(parseConfig);
            config.setInterval(30);
            ServiceUtil.serviceUtil.gateWayService.playBackObsDat(config);
            tmxxFrameDatFile.delete();
        } catch (Exception e) {
            log.info("获取CAN数据文件中的遥测帧失败！", e);
        }
        try {
            FileUtils.copyFile(tMxxFile, newTMxxFile);
        } catch (IOException e) {
            e.printStackTrace();
        }
        if (tMxxFile.exists()) {
            tMxxFile.delete();
        }

        /* 生成数传数据元数据文件 */
        List<File> files = new ArrayList<File>() {
            {
                add(newPosFile);
                add(newOccFile);
                add(newTMxxFile);
            }
        };

        try {
            this.generateDataMetaInfoFile(transmissionTask, station, files);
        } catch (Exception e) {
            log.error("发送DataMetaInfo文件到达通知失败");
        }

        /* 发送文件到达通知 */
        try {
            this.sendOccArriveMsg(newOccFile);
        } catch (Exception e) {
            log.error("发送Occ文件到达通知失败");
        }
        try {
            this.sendPosArriveMsg(newPosFile);
        } catch (Exception e) {
            log.error("发送Pos文件到达通知失败");
        }
        try {
            this.sendTMxxArriveMsg(newTMxxFile);
        } catch (Exception e) {
            log.error("发送TMxx文件到达通知失败");
        }

        /* 处理DCS数据、空帧、实时遥测数据 */
        File dcsFile = new File(outputFolderPath + "DCS数据.dat");
        if (dcsFile.exists()) {
            String newDcsName = String.format("DCS_%s.%s.dat", DateUtil.format(scheduledStartTime, "yyyyMMddHHmmss"), station.getEnName());
            File newDcsFile = new File(outputFolderPath + newDcsName);
            try {
                FileUtils.copyFile(dcsFile, newDcsFile);
            } catch (Exception e) {
                log.error("DCS文件重命名异常", e);
            }

            /* 上传FTP和OBS */
            BFtpConfig ftpConfig = ftpConfigService.lambdaQuery().eq(BFtpConfig::getName, "气象DCS文件上传").one();
            // 上传数据到FTP
            AbstractFtp ftp = FtpUtil.createFtp(ftpConfig, FtpMode.Passive);
            ftp.upload(ftpConfig.getUploadPath(), newDcsFile);
            FtpUtil.close(ftp);
            // 上传数据到OBS
            String bucketName = "data-transmission-output-data";
            String bucketFilePath = String.format("%s/DCS数据测/%s", satellite.getEnName().toUpperCase(), newDcsName);
            HWOBSUtil.multipartUpload(bucketName, bucketFilePath, newDcsFile);
            dcsFile.delete();
            newDcsFile.delete();
        }

        File emptyFile = new File(outputFolderPath + "空帧.dat");
        if (emptyFile.exists()) {
            emptyFile.delete();
        }

        File telemetryFile = new File(outputFolderPath + "实时遥测数据.dat");
        if (telemetryFile.exists()) {
            telemetryFile.delete();
        }

        return CommonResponse.success();
    }

    /**
     * 生成TMxx中的遥测帧dat
     */
    private File generateTMxxTelemetryDatFile(BSatellite satellite, List<String> frames, BDataTransmissionTask task) {
        Long taskId = task.getId();
        LocalDateTime actualStartTime = task.getActualStartTime();

        String prefix = String.format("canTelemetryFrame_%s_%s", taskId, DateUtil.format(actualStartTime, "yyyyMMddHHmmss"));
        String pathPrefix = String.format("%s/CAN数据/telemetry_frame/%s", satellite.getEnName().toUpperCase(), prefix);
        int dataSize = HWOBSUtil.listByPrefix("data-transmission-output-data", pathPrefix, 100).size();
        String fileIndex = StrUtil.padPre(String.valueOf((dataSize + 1)), 2, '0');
        File datFile = new File(System.getProperty("java.io.tmpdir") + File.separator + String.format("%s_%s.dat", prefix, fileIndex));

        try {
            datFile.createNewFile();
            BufferedOutputStream outputStream = new BufferedOutputStream(new FileOutputStream(datFile, true));
            for (String frame : frames) {
                outputStream.write(HexUtil.hexToBytes(frame));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return datFile;
    }

    /**
     * 从Can数据中获取遥测帧
     */
    private List<String> getTelemetryFramesFromCanData(BSatellite satellite, File canDataFile) throws Exception {
        BufferedInputStream posBIS = new BufferedInputStream(new FileInputStream(canDataFile));
        byte[] buf = new byte[16];
        List<String> frames = new ArrayList<>();
        StringBuilder frameData = new StringBuilder();

        String regex = "1ACFFC1D" + satellite.getSignCode() + "\\w{1012}";

        while (posBIS.read(buf) != -1) {
            String temp = HexUtil.bytesToHex(buf);

            if (temp.startsWith("03C0000000")) {
                frameData = new StringBuilder();
            }

            frameData.append(StrUtil.subWithLength(temp, 10, 14));

            if (temp.startsWith("03C0000049")) {
                Matcher matcher = RegexUtil.getMatcher(regex, frameData.toString());
                if (matcher.find()) {
                    frames.add(matcher.group());
                }
            }
        }

        return frames;
    }

    /**
     * 处理数传数据
     */
    @RequestMapping(value = "/changeNameAndNotify")
    public CommonResponse<Object> changeNameAndNotify(Long satelliteId, Long taskId) {
        BStation station;
        BDataTransmissionTask transmissionTask = this.dataTransmissionTaskService.getById(taskId);

        String outputFolderPath = customizedEnumerate23Service.getValue("DataTransmissionOutputFolderPath") + DateUtil.format(transmissionTask.getActualStartTime(), "yyyyMMdd") + "/";
        File outputFolder = new File(outputFolderPath);
        if (!outputFolder.exists()) {
            outputFolder.mkdirs();
        }

        /* 将datFile状态置为解析成功 */
        this.dataTransmissionTaskService.lambdaUpdate()
                .eq(BDataTransmissionTask::getId, taskId)
                .set(BDataTransmissionTask::getDatFileParseFlag, 2)
                .set(BDataTransmissionTask::getUpdateTime, LocalDateTime.now())
                .update();

        Long stationId = transmissionTask.getStationId();
        station = this.stationService.getById(stationId);

        /* 文件名与任务中均无地面站，设地面站为未知 */
        if (ObjectUtil.isNull(station)) {
            station = new BStation();
            station.setName("未知");
            station.setEnName("unknown");
            station.setLongitude(0.0D);
            station.setLatitude(0.0D);
        }

        /* 获取卫星信息 */
        BSatellite satellite = ServiceUtil.serviceUtil.satelliteService.getById(satelliteId);

        /* 获取过境时间信息 */
        LocalDateTime scheduledStartTime = transmissionTask.getScheduledStartTime();
        LocalDateTime scheduledEndTime = transmissionTask.getScheduledEndTime();

        /* 获取各虚拟信道质量 */
        String virtualChannelQualityDetailJson = this.dataTransmissionTaskService.getById(taskId).getVirtualChannelQualityDetail();
        HashMap<String, LinkedHashMap> virtualChannelQualityDetail = JacksonUtil.parseObject(virtualChannelQualityDetailJson, HashMap.class);

        /* 生成定位数据 */
        LocalDateTime podStartTime = scheduledStartTime;
        LocalDateTime podEndTime = scheduledEndTime;
        int podQQ = 0;
        File posFile = new File(outputFolderPath + "定位数据.dat");
        LocalDateTime[] podTimes = new LocalDateTime[0];
        try {
            podTimes = this.getPodTimes(posFile);
        } catch (Exception e) {
            log.error("定位数据时间获取失败", e);
        }
        if (podTimes[0] != null) {
            podStartTime = podTimes[0];
            podEndTime = podTimes[1];
            podQQ = Integer.parseInt(virtualChannelQualityDetail.get("定位数据").get("rightCount").toString()) * 100
                    / Integer.parseInt(virtualChannelQualityDetail.get("定位数据").get("totalCount").toString());
        }
        long podDuration = Duration.between(podStartTime, podEndTime).getSeconds();
        String newPosName = String.format("gnosLv0_001_POD_%s.%s.%s.%s.dat",
                DateUtil.format(podStartTime, "yyyyMMddHHmmss"), podDuration, station.getEnName(), podQQ);
        File newPosFile = new File(outputFolderPath + newPosName);
        try {
            FileUtils.copyFile(posFile, newPosFile);
        } catch (IOException e) {
            e.printStackTrace();
        }
        if (posFile.exists()) {
            posFile.delete();
        }

        /* 生成载荷原始探测数据 */
        LocalDateTime occStartTime = scheduledStartTime;
        LocalDateTime occEndTime = scheduledEndTime;
        int occQQ = 0;
        File occFile = new File(outputFolderPath + "科学数据.dat");
        LocalDateTime[] occTimes = new LocalDateTime[0];
        try {
            occTimes = this.getOccTimes(occFile);
        } catch (Exception e) {
            log.error("科学数据时间获取失败", e);
        }
        if (occTimes[0] != null) {
            occStartTime = occTimes[0];
            occEndTime = occTimes[1];
            occQQ = Integer.parseInt(virtualChannelQualityDetail.get("科学数据").get("rightCount").toString()) * 100
                    / Integer.parseInt(virtualChannelQualityDetail.get("科学数据").get("totalCount").toString());
        }
        long occDuration = Duration.between(occStartTime, occEndTime).getSeconds();
        String newOccName = String.format("gnosLv0_001_OCC_%s.%s.%s.%s.dat",
                DateUtil.format(occStartTime, "yyyyMMddHHmmss"), occDuration, station.getEnName(), occQQ);
        File newOccFile = new File(outputFolderPath + newOccName);
        try {
            FileUtils.copyFile(occFile, newOccFile);
        } catch (IOException e) {
            e.printStackTrace();
        }
        if (occFile.exists()) {
            occFile.delete();
        }

        /* 生成掩星探测仪工程参数 */
        int tMxxQQ = 0;
        int rightCount = Integer.parseInt(virtualChannelQualityDetail.get("CAN数据").get("rightCount").toString());
        int totalCount = Integer.parseInt(virtualChannelQualityDetail.get("CAN数据").get("totalCount").toString());
        if (totalCount != 0) {
            tMxxQQ = rightCount * 100 / totalCount;
        }
        String newTMxxName = String.format("gnosLv0_001_TMxx_%s.%s.%s.%s.dat",
                DateUtil.format(podStartTime, "yyyyMMddHHmmss"), podDuration, station.getEnName(), tMxxQQ);
        File tMxxFile = new File(outputFolderPath + "CAN数据.dat");
        File newTMxxFile = new File(outputFolderPath + newTMxxName);
        /* 从CAN数据中获取遥测帧数据 */
        try {
            String bucketName = "data-transmission-output-data";
            List<String> frames = this.getTelemetryFramesFromCanData(satellite, tMxxFile);
            File tmxxFrameDatFile = this.generateTMxxTelemetryDatFile(satellite, frames, transmissionTask);
            String tmxxFrameDatFileName = tmxxFrameDatFile.getName();
            String bucketFilePath = String.format("%s/CAN数据/telemetry_frame/%s", satellite.getEnName().toUpperCase(), tmxxFrameDatFileName);
            HWOBSUtil.multipartUpload(bucketName, bucketFilePath, tmxxFrameDatFile);

            FramePlayBackConfig config = new FramePlayBackConfig();
            TelemetryParseConfig parseConfig = new TelemetryParseConfig(taskId, transmissionTask.getActualStartTime(), true, false, false, true);
            config.setSatelliteId(satelliteId);
            config.setBucketName(bucketName);
            config.setObsFilePath(bucketFilePath);
            config.setParseConfig(parseConfig);
            config.setInterval(30);
            ServiceUtil.serviceUtil.gateWayService.playBackObsDat(config);
            tmxxFrameDatFile.delete();
        } catch (Exception e) {
            log.info("获取CAN数据文件中的遥测帧失败！", e);
        }
        try {
            FileUtils.copyFile(tMxxFile, newTMxxFile);
        } catch (IOException e) {
            e.printStackTrace();
        }
        if (tMxxFile.exists()) {
            tMxxFile.delete();
        }

        /* 生成数传数据元数据文件 */
        List<File> files = new ArrayList<File>() {
            {
                add(newPosFile);
                add(newOccFile);
                add(newTMxxFile);
            }
        };

        try {
            this.generateDataMetaInfoFile(transmissionTask, station, files);
        } catch (Exception e) {
            log.error("发送DataMetaInfo文件到达通知失败");
        }

        /* 发送文件到达通知 */
        try {
            this.sendOccArriveMsg(newOccFile);
        } catch (Exception e) {
            log.error("发送Occ文件到达通知失败");
        }
        try {
            this.sendPosArriveMsg(newPosFile);
        } catch (Exception e) {
            log.error("发送Pos文件到达通知失败");
        }
        try {
            this.sendTMxxArriveMsg(newTMxxFile);
        } catch (Exception e) {
            log.error("发送TMxx文件到达通知失败");
        }

        /* 处理DCS数据、空帧、实时遥测数据 */
        File dcsFile = new File(outputFolderPath + "DCS数据.dat");
        if (dcsFile.exists()) {
            String newDcsName = String.format("DCS_%s.%s.dat", DateUtil.format(scheduledStartTime, "yyyyMMddHHmmss"), station.getEnName());
            File newDcsFile = new File(outputFolderPath + newDcsName);
            try {
                FileUtils.copyFile(dcsFile, newDcsFile);
            } catch (Exception e) {
                log.error("DCS文件重命名异常", e);
            }
            /* 上传FTP和OBS */
            BFtpConfig ftpConfig = ftpConfigService.lambdaQuery().eq(BFtpConfig::getName, "气象DCS文件上传").one();
            // 上传数据到FTP
            AbstractFtp ftp = FtpUtil.createFtp(ftpConfig, FtpMode.Passive);
            ftp.upload(ftpConfig.getUploadPath(), newDcsFile);
            FtpUtil.close(ftp);
            // 上传数据到OBS
            String bucketName = "data-transmission-output-data";
            String bucketFilePath = String.format("%s/DCS数据测/%s", satellite.getEnName().toUpperCase(), newDcsName);
            HWOBSUtil.multipartUpload(bucketName, bucketFilePath, newDcsFile);
            dcsFile.delete();
            newDcsFile.delete();
        }

        File emptyFile = new File(outputFolderPath + "空帧.dat");
        if (emptyFile.exists()) {
            emptyFile.delete();
        }
        File telemetryFile = new File(outputFolderPath + "实时遥测数据.dat");
        if (telemetryFile.exists()) {
            telemetryFile.delete();
        }

        return CommonResponse.success();
    }

    /**
     * 生成数传数据元数据信息文件
     */
    private void generateDataMetaInfoFile(BDataTransmissionTask task, BStation station, List<File> dataFiles) {
        DataMetaInfoFile dataMetaInfoFile = new DataMetaInfoFile();
        dataMetaInfoFile.setSatelliteId(8L);
        dataMetaInfoFile.setCycleId(0L);
        StationInfo stationInfo = new StationInfo();
        stationInfo.setName(station.getName());
        stationInfo.setLongitude(station.getLongitude());
        stationInfo.setLatitude(station.getLatitude());
        stationInfo.setAltitude(station.getAltitude());
        dataMetaInfoFile.setStation(stationInfo);
        dataMetaInfoFile.setIsUrgent(false);

        List<DataMetaInfoFileContent> fileContents = new ArrayList<>();
        LocalDateTime scheduledStartTime = task.getScheduledStartTime();
        dataFiles.forEach(file -> {
            DataMetaInfoFileContent fileContent = new DataMetaInfoFileContent();
            fileContent.setName(file.getName());
            fileContent.setSize(file.length());
            fileContent.setPath(file.getAbsolutePath());
            try {
                fileContent.setMd5(DigestUtils.md5Hex(new FileInputStream(file)));
            } catch (IOException e) {
                e.printStackTrace();
            }
            fileContent.setCreateTime(scheduledStartTime);
            fileContents.add(fileContent);
        });
        dataMetaInfoFile.setDataInfo(fileContents);

        String dataMetaInfoFilePath = customizedEnumerate23Service.getValue("DataMetaInfoFilePath") + DateUtil.format(scheduledStartTime, "yyyyMMdd") + "/";
        File outputFolder = new File(dataMetaInfoFilePath);
        if (!outputFolder.exists()) {
            outputFolder.mkdirs();
        }
        String fileName = String.format("dataMetaInfo_%s.json", DateUtil.format(LocalDateTime.now(), "yyyyMMddHHmmss"));
        File dataMetaInfo = new File(dataMetaInfoFilePath + fileName);
        FileWriter fileWriter = new FileWriter(dataMetaInfo, StandardCharsets.UTF_8);
        fileWriter.write(JacksonUtil.toJsonString(dataMetaInfoFile));
        /* 发送文件到达通知 */
        this.sendDataMetaInfoArriveMsg(dataMetaInfo);
    }

    private void sendDataMetaInfoArriveMsg(File metaInfoFile) {
        RestTemplate restTemplate = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        MediaType type = MediaType.parseMediaType("application/json; charset=UTF-8");
        headers.setContentType(type);
        headers.add("Accept", MediaType.APPLICATION_JSON.toString());

        DataFile file = new DataFile();
        file.setFileName(metaInfoFile.getName());
        file.setFileSize(String.valueOf(metaInfoFile.length()));
        file.setFilePath(metaInfoFile.getAbsolutePath());
        file.setFileType("MCS_DATA_META_INFO");
        file.setMd5(SecureUtil.md5(metaInfoFile));
        file.setCreateTime(LocalDateTimeUtil.format(LocalDateTime.now(), "yyyy-MM-dd HH:mm:ss"));

        System.out.println("发送DataMetaInfo文件到达通知入参：" + JSON.toJSON(file));
        String arriveMsgInterfaceUrl = customizedEnumerate23Service.getValue("ArriveMsgInterfaceUrl");
        String result = restTemplate.postForObject(arriveMsgInterfaceUrl, file, String.class);
        System.out.println("发送DataMetaInfo文件到达通知返回：" + result);
    }

    private void sendPosArriveMsg(File posFile) {
        RestTemplate restTemplate = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        MediaType type = MediaType.parseMediaType("application/json; charset=UTF-8");
        headers.setContentType(type);
        headers.add("Accept", MediaType.APPLICATION_JSON.toString());

        DataFile file = new DataFile();
        file.setFileName(posFile.getName());
        file.setFileSize(String.valueOf(posFile.length()));
        file.setFilePath(posFile.getAbsolutePath());
        file.setFileType("MCS_GNOGNSS");
        file.setMd5(SecureUtil.md5(posFile));
        file.setCreateTime(LocalDateTimeUtil.format(LocalDateTime.now(), "yyyy-MM-dd HH:mm:ss"));

        System.out.println("发送Pos文件到达通知入参：" + JSON.toJSON(file));
        String arriveMsgInterfaceUrl = customizedEnumerate23Service.getValue("ArriveMsgInterfaceUrl");
        String result = restTemplate.postForObject(arriveMsgInterfaceUrl, file, String.class);
        System.out.println("发送Pos文件到达通知返回：" + result);
    }

    private void sendOccArriveMsg(File occFile) {
        RestTemplate restTemplate = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        MediaType type = MediaType.parseMediaType("application/json; charset=UTF-8");
        headers.setContentType(type);
        headers.add("Accept", MediaType.APPLICATION_JSON.toString());

        DataFile file = new DataFile();
        file.setFileName(occFile.getName());
        file.setFileSize(String.valueOf(occFile.length()));
        file.setFilePath(occFile.getAbsolutePath());
        file.setFileType("MCS_GNOSLV0");
        file.setMd5(SecureUtil.md5(occFile));
        file.setCreateTime(LocalDateTimeUtil.format(LocalDateTime.now(), "yyyy-MM-dd HH:mm:ss"));

        System.out.println("发送Occ文件到达通知入参：" + JSON.toJSON(file));
        String arriveMsgInterfaceUrl = customizedEnumerate23Service.getValue("ArriveMsgInterfaceUrl");
        String result = restTemplate.postForObject(arriveMsgInterfaceUrl, file, String.class);
        System.out.println("发送Occ文件到达通知返回：" + result);
    }

    private void sendTMxxArriveMsg(File tMxxFile) {
        RestTemplate restTemplate = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        MediaType type = MediaType.parseMediaType("application/json; charset=UTF-8");
        headers.setContentType(type);
        headers.add("Accept", MediaType.APPLICATION_JSON.toString());

        DataFile file = new DataFile();
        file.setFileName(tMxxFile.getName());
        file.setFileSize(String.valueOf(tMxxFile.length()));
        file.setFilePath(tMxxFile.getAbsolutePath());
        file.setFileType("MCS_GNOSTM");
        file.setMd5(SecureUtil.md5(tMxxFile));
        file.setCreateTime(LocalDateTimeUtil.format(LocalDateTime.now(), "yyyy-MM-dd HH:mm:ss"));

        System.out.println("发送TMxx文件到达通知入参：" + JSON.toJSON(file));
        String arriveMsgInterfaceUrl = customizedEnumerate23Service.getValue("ArriveMsgInterfaceUrl");
        String result = restTemplate.postForObject(arriveMsgInterfaceUrl, file, String.class);
        System.out.println("发送TMxx文件到达通知返回：" + result);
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
    public class DataMetaInfoFile {
        private Long satelliteId;
        private Long cycleId;
        private StationInfo station;
        private List<DataMetaInfoFileContent> dataInfo;
        private Boolean isUrgent;
    }

    @Data
    public class DataMetaInfoFileContent {
        private String name;
        private Long size;
        private String path;
        private String md5;
        private LocalDateTime createTime;
    }

    @Data
    public class StationInfo {
        private String name;
        private Double longitude;
        private Double latitude;
        private Double altitude;
    }

    private LocalDateTime[] getPodTimes(File podFile) throws Exception {
        LocalDateTime[] gpsTimeArr = new LocalDateTime[2];
        String cache = "";
        BufferedInputStream posBIS = new BufferedInputStream(new FileInputStream(podFile));
        byte[] buf = new byte[400];
        while (posBIS.read(buf) != -1) {
            String temp = HexUtil.bytesToHex(buf);
            cache += temp;
            Matcher matcher = RegexUtil.getMatcher("0802C0110D40.{88}(.{4})(.{8})(.*?)FAFAFAFA1111", cache);
            if (matcher.find()) {
                String gpsWeek = matcher.group(1);
                String gpsSecond = matcher.group(2);
                LocalDateTime gpsTime = DateUtil.getGPSTime(Integer.parseInt(gpsWeek, 16), Long.parseLong(gpsSecond, 16));
                List<String> errorGpsWeeks = new ArrayList<String>() {{
                    add("0000");
                    add("FFFF");
                }};
                if (gpsTimeArr[0] == null && !errorGpsWeeks.contains(gpsWeek)) {
                    gpsTimeArr[0] = gpsTime;
                } else if (gpsTimeArr[0] != null && !errorGpsWeeks.contains(gpsWeek)) {
                    gpsTimeArr[1] = gpsTime;
                }
                cache = "";
            }
            buf = new byte[400];
        }

        if (gpsTimeArr[1] == null) {
            gpsTimeArr[1] = gpsTimeArr[0];
        }
        return gpsTimeArr;
    }

    private LocalDateTime[] getOccTimes(File occFile) throws Exception {
        LocalDateTime[] gpsTimeArr = new LocalDateTime[2];
        String cache = "";
        BufferedInputStream posBIS = new BufferedInputStream(new FileInputStream(occFile));
        byte[] buf = new byte[400];
        while (posBIS.read(buf) != -1) {
            String temp = HexUtil.bytesToHex(buf);
            cache += temp;
            Matcher matcher = RegexUtil.getMatcher("0802C0(4401F0|3302A0){1}.{4}(.{4}).{4}(.{8})(.*?)FAFAFAFA(3333|4444){1}", cache);
            if (matcher.find()) {
                String gpsWeek = matcher.group(2);
                String gpsSecond = matcher.group(3);
                LocalDateTime gpsTime = DateUtil.getGPSTime(Integer.parseInt(gpsWeek, 16), Long.parseLong(gpsSecond, 16));
                List<String> errorGpsWeeks = new ArrayList<String>() {{
                    add("0000");
                    add("FFFF");
                }};
                if (gpsTimeArr[0] == null && !errorGpsWeeks.contains(gpsWeek)) {
                    gpsTimeArr[0] = gpsTime;
                } else if (gpsTimeArr[0] != null && !errorGpsWeeks.contains(gpsWeek)) {
                    gpsTimeArr[1] = gpsTime;
                }
                cache = "";
            }
            buf = new byte[400];
        }

        if (gpsTimeArr[1] == null) {
            gpsTimeArr[1] = gpsTimeArr[0];
        }
        return gpsTimeArr;
    }
}
