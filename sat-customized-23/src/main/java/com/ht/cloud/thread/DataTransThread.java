package com.ht.cloud.thread;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.io.file.FileWriter;
import cn.hutool.core.util.CharsetUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.crypto.SecureUtil;
import cn.hutool.extra.ftp.Ftp;
import cn.hutool.extra.ssh.Sftp;
import cn.hutool.http.Header;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import com.alibaba.fastjson.JSON;
import com.ht.cloud.config.SftpMonitor;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.dataHandler.DataTransmissionDataHandler;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.DataTransThreadBO;
import com.ht.cloud.model.bo.DingTalkMessage;
import com.ht.cloud.model.bo.FramePlaybackConfig;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.*;
import com.ht.cloud.model.vo.TelemetryParseConfig;
import com.ht.cloud.utils.*;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.io.FileUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestTemplate;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.regex.Matcher;


@Slf4j
public class DataTransThread extends Thread {

    private String srcPath;

    private String copyPath;

    private BFtpConfig ftpConfig;

    private BSatellite satellite;

    private DataTransThreadBO transThreadBO;

    private BDataTransmissionTask transmissionTask;

    public DataTransThread(DataTransThreadBO transThreadBO) {
        this.srcPath = transThreadBO.getSrcPath();
        this.copyPath = transThreadBO.getCopyPath();
        this.ftpConfig = transThreadBO.getFtpConfig();
        this.satellite = transThreadBO.getSatellite();
        this.transThreadBO = transThreadBO;
        String handleJson = JacksonUtil.toJsonString(transThreadBO);
        log.info("@@{}添加至队列，等待分包，待处理", JacksonUtil.toJsonString(transThreadBO));
        ServiceUtil.serviceUtil.redisService.hSet(RedisGlobalConstant.HASH_SMC_2CUSTOMIZED23_DATA_PKG_QUEUE, copyPath, handleJson);
        setName(satellite.getCnName());
    }

    @Override
    public void run() {
        try {
            startHandle();
        } catch (Exception e) {
            log.error(e.getMessage(), e);
        }
        endHandle();
    }

    private void endHandle() {
        log.info("{} 處理完成,清除緩存信息", copyPath);
        ServiceUtil.serviceUtil.redisService.hDel(RedisGlobalConstant.HASH_SMC_2CUSTOMIZED23_DATA_PKG_QUEUE, copyPath);
    }

    private void startHandle() throws Exception {
        Map<Long, BSatellite> satelliteMap = ServiceUtil.serviceUtil.enumerateService.getSatelliteMap();
        BSatellite pathSatellite = satelliteMap.get(satellite.getId());
        if (ObjectUtil.isNull(pathSatellite)) {
            log.error(String.format("卫星ID%s不接受处理!", satellite.getEnName()));
            return;
        }
        this.satellite = pathSatellite;
        File downFile = cn.hutool.core.io.FileUtil.file(copyPath);
        FileUtil.copy(new File(srcPath), downFile, true);
        BFileHistory fileHistory = generateFileHistory(downFile);
        // 数传的立即处理下载
        if (FileTypeEnum.DATA_TRANS_DOWNLOAD.getType().equals(ftpConfig.getType())) {
            try {
                handleDataTransDownload(fileHistory, copyPath);
                fileHistory.setStatus(fileHistory.getStatus() + 1);
            } catch (Exception e) {
                // 处理失败...
                fileHistory.setStatus(99);
                log.error("处理数传文件出错");
                e.printStackTrace();
            }
            fileHistory.setUpdateTime(LocalDateTime.now());
        }
        ServiceUtil.serviceUtil.getFileHistoryService().save(fileHistory);
    }


    private void sendErrorMsg(String dingMsg) {
        try {
            DingTalkMessage dingTalkMsg = new DingTalkMessage(satellite.getId(), satellite.getCnName() + " " + DingTalkLogEnum.DATA_TRANS_MATCH_ERROR.getDesc(),
                    dingMsg, DingTalkLogEnum.DATA_TRANS_MATCH_ERROR.getValue());
            ServiceUtil.serviceUtil.rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(dingTalkMsg.getSatelliteId())), dingTalkMsg);
        } catch (Exception e) {
            log.info("信息推送失败{}", dingMsg, e);
        }
    }

    private void handleDataTransDownload(BFileHistory ety, String sourceFilePath) {
        Matcher matcher = RegexUtil.getMatcher("20[0-9]{6}_[0-9]{6}", sourceFilePath);
        if (!matcher.find()) {
            log.error(String.format("数传文件%s中不存在数传任务实际开始时间!", sourceFilePath));
            sendErrorMsg("文件格式命名错误=>> " + sourceFilePath);
            return;
        }
        LocalDateTime taskStartTime = DateUtil.toLocalDateTime(matcher.group(), "yyyyMMdd_HHmmss");
        String outputFolderPath = String.format(CacheUtil.getEnum23Value("DataTransmissionOutputFolderPath"), satellite.getEnName(), DateUtil.format(taskStartTime, "yyyyMMdd"));
        File outputFolder = new File(outputFolderPath);
        if (!outputFolder.exists()) {
            outputFolder.mkdirs();
        }
        /* 获取站点信息 */
        matcher = RegexUtil.getMatcher("_(.*?)_SC", sourceFilePath);
        BStation station = null;
        if (matcher.find()) {
            /* 若文件名中存在站点标识 */
            String bitMark = matcher.group(1);
            log.info("检测到数传文件名中存在地面站标识{}..", bitMark);
            List<BStation> stations = ServiceUtil.serviceUtil.getStationService().lambdaQuery().eq(BStation::getBitMark, bitMark).list();
            if (CollectionUtil.isNotEmpty(stations)) {
                station = stations.get(0);
                log.info("数传文件中的地面站标识{}在数据库中存在，为{}", bitMark, station.getName());
            } else {
                log.info("数传文件中的地面站标识{}在数据库中不存在!!!", bitMark);
                sendErrorMsg("未知地面站标识=>> " + bitMark);
            }
        }
        /* 获取对应的数传任务 */
        int threshold = Integer.parseInt(CacheUtil.getEnum23Value("HandleDataTransmissionFileTaskTimeThreshold"));
        /* taskId为空的情况是解文件数传 */
        Long taskId = null, satelliteId = satellite.getId();
        List<BDataTransmissionTask> transmissionTasks = ServiceUtil.serviceUtil.getDataTransmissionTaskService().lambdaQuery()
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
            dataTransmissionTask.setDescription("23所-数传文件解析自动创建的圈次");
            dataTransmissionTask.setSatelliteId(satelliteId);
            dataTransmissionTask.setUpdateTime(now);
            dataTransmissionTask.setCreateTime(now);
            dataTransmissionTask.setDatFileParseFlag(0);
            dataTransmissionTask.setInstructionSendFlag(0);
            dataTransmissionTask.setDatFilePath(sourceFilePath);
            if (ObjectUtil.isNotNull(station)) {
                dataTransmissionTask.setStationId(station.getId());
            }
            ServiceUtil.serviceUtil.getDataTransmissionTaskService().save(dataTransmissionTask);
            String errorInfo = "获取不到数传文件" + sourceFilePath + "对应的数传任务，已自动创建对应任务";
            log.info(errorInfo);
            transmissionTask = dataTransmissionTask;
            sendErrorMsg(errorInfo + "，任务代号>>> " + dataTransmissionTask.getCode());
        } else {
            transmissionTask = transmissionTasks.get(0);
            taskId = transmissionTask.getId();
            transmissionTask.setActualStartTime(taskStartTime);
            ServiceUtil.serviceUtil.getDataTransmissionTaskService().lambdaUpdate()
                    .eq(BDataTransmissionTask::getId, taskId)
                    .set(BDataTransmissionTask::getActualStartTime, taskStartTime)
                    .set(BDataTransmissionTask::getActualEndTime, taskStartTime.plusMinutes(30))
                    .set(BDataTransmissionTask::getActualDuration, 1800)
                    .set(BDataTransmissionTask::getUpdateTime, LocalDateTime.now())
                    .update();
        }
        /* 将datFile状态置为解析中 */
        ServiceUtil.serviceUtil.getDataTransmissionTaskService().lambdaUpdate()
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
            ServiceUtil.serviceUtil.getDataTransmissionTaskService().lambdaUpdate()
                    .eq(BDataTransmissionTask::getId, taskId)
                    .set(BDataTransmissionTask::getDatFileParseFlag, 2)
                    .set(BDataTransmissionTask::getUpdateTime, LocalDateTime.now())
                    .update();
        } catch (Exception e) {
            e.printStackTrace();
            /* 将datFile状态置为解析失败 */
            ServiceUtil.serviceUtil.getDataTransmissionTaskService().lambdaUpdate()
                    .eq(BDataTransmissionTask::getId, taskId)
                    .set(BDataTransmissionTask::getDatFileParseFlag, 3)
                    .set(BDataTransmissionTask::getUpdateTime, LocalDateTime.now())
                    .update();
            log.error("数传文件{}解析失败", sourceFilePath);
            sendErrorMsg("数传文件" + transmissionTask.getCode() + "解析失败");
            return;
        }
        transmissionTask = ServiceUtil.serviceUtil.getDataTransmissionTaskService().getById(taskId);
        /* 文件名中获取不到地面站，尝试从任务中获取地面站 */
        if (ObjectUtil.isNull(station)) {
            /* 若文件名中无站点标识 */
            log.info("检测到数传文件名中不存在地面站标识！");
            Long stationId = transmissionTask.getStationId();
            station = ServiceUtil.serviceUtil.getStationService().getById(stationId);
        }
        /* 文件名与任务中均无地面站，设地面站为未知 */
        if (ObjectUtil.isNull(station)) {
            station = new BStation();
            station.setName("未知");
            station.setEnName("unknown");
            station.setLongitude(0.0D);
            station.setLatitude(0.0D);
        }
        File[] channelDatFiles = com.ht.cloud.utils.FileUtil.ls(outputFolderPath);
        try {
            pushDcsData(channelDatFiles);
        } catch (Exception e) {
            log.error("思北图推送DCS数据失败", e);
        }
        try {
            pushCanData(channelDatFiles);
        } catch (Exception e) {
            log.error("推送CAN数据失败", e);
        }
        if (!transThreadBO.isOnlyHandleAis()) {
            channelHandle(outputFolderPath, station);
        }
        channelHandleAis(outputFolderPath);
        /* 处理DCS数据、空帧、实时遥测数据 */
        FileUtil.del(outputFolderPath + "DCS数据.dat");
        FileUtil.del(outputFolderPath + "空帧.dat");
        FileUtil.del(outputFolderPath + "实时遥测数据.dat");
        /* 薛子悦要求：同一颗星解析间隔大于5分钟的限制 */
        log.info("处理完毕，等待休眠5分钟");
        ThreadUtil.safeSleep(1000 * 60 * 5);
        log.info("休眠完毕");
    }

    private void channelHandleAis(String outputFolderPath) {
        File canFile = new File(outputFolderPath + "CAN数据.dat");
        /* 生成从CAN中提取的AIS参数 */
        List<Long> analysisCanAisList = JacksonUtil.jsonToList(ServiceUtil.serviceUtil.enumerateService.getValue("CAN_ANALYSIS_AIS_LIST"), Long.class);
        if (analysisCanAisList.contains(satellite.getId())) {
            getAisData(canFile);
        }
        if (canFile.exists()) {
            boolean remove = canFile.delete();
            if (!remove) {
                canFile.deleteOnExit();
                log.info("CAN刪除失敗");
            }
        }
    }

    private static final String QX01 = "QX01";

    private void channelHandle(String outputFolderPath, BStation station) {
        String curPeriodNum = StrUtil.EMPTY;
        boolean isQx01 = satellite.getEnName().equals(QX01);
        if (!isQx01) {
            curPeriodNum = "." + String.format("%04d", ObjectUtil.isNotNull(transmissionTask.getPeriodNum()) ? transmissionTask.getPeriodNum() : 1);
        }
        /* 获取卫星信息 */
        BSatellite srcSatellite = ServiceUtil.serviceUtil.satelliteService.getById(transmissionTask.getSatelliteId());
        /* 获取过境时间信息 */
        LocalDateTime scheduledStartTime = transmissionTask.getScheduledStartTime();
        LocalDateTime scheduledEndTime = transmissionTask.getScheduledEndTime();
        /* 获取各虚拟信道质量 */
        String virtualChannelQualityDetailJson = ServiceUtil.serviceUtil.getDataTransmissionTaskService().getById(transmissionTask.getId()).getVirtualChannelQualityDetail();
        HashMap<String, LinkedHashMap> virtualChannelQualityDetail = JacksonUtil.parseObject(virtualChannelQualityDetailJson, HashMap.class);
        /* 生成定位数据 */
        LocalDateTime podStartTime = scheduledStartTime;
        LocalDateTime podEndTime = scheduledEndTime;
        int podQQ = 0;
        File posFile = new File(outputFolderPath + "定位数据.dat");
        LocalDateTime[] podTimes = new LocalDateTime[0];
        try {
            if (isQx01) {
                podTimes = this.getPodTimes(posFile);
            } else {
                podTimes = new LocalDateTime[]{scheduledStartTime, scheduledEndTime};
            }
        } catch (Exception e) {
            log.error("定位数据时间获取失败", e);
            podTimes = new LocalDateTime[]{scheduledStartTime, scheduledEndTime};
        }
        if (podTimes[0] != null) {
            podStartTime = podTimes[0];
            podEndTime = podTimes[1];
            try {
                podQQ = Integer.parseInt(virtualChannelQualityDetail.get("定位数据").get("rightCount").toString()) * 100
                        / Integer.parseInt(virtualChannelQualityDetail.get("定位数据").get("totalCount").toString());
            } catch (Exception e) {
                log.info("无效的数据 {}", posFile.getName());
            }
        }
        long podDuration = Duration.between(podStartTime, podEndTime).getSeconds();
        String newPosName = String.format("gnosLv0_%s_POD_%s.%s.%s.%s%s.dat", satellite.getAlias(),
                DateUtil.format(podStartTime, "yyyyMMddHHmmss"), podDuration, station.getEnName(), podQQ, curPeriodNum);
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
            if (isQx01) {
                occTimes = this.getOccTimes(occFile);
            } else {
                occTimes = new LocalDateTime[]{scheduledStartTime, scheduledEndTime};
            }
        } catch (Exception e) {
            log.error("科学数据时间获取失败", e);
            occTimes = new LocalDateTime[]{scheduledStartTime, scheduledEndTime};
        }
        if (occTimes[0] != null) {
            occStartTime = occTimes[0];
            occEndTime = occTimes[1];
            try {
                occQQ = Integer.parseInt(virtualChannelQualityDetail.get("科学数据").get("rightCount").toString()) * 100
                        / Integer.parseInt(virtualChannelQualityDetail.get("科学数据").get("totalCount").toString());
            } catch (Exception e) {
                log.info("无效的数据 {}", occFile.getName());
            }
        }
        long occDuration = Duration.between(occStartTime, occEndTime).getSeconds();
        String newOccName = String.format("gnosLv0_%s_OCC_%s.%s.%s.%s%s.dat", satellite.getAlias(),
                DateUtil.format(occStartTime, "yyyyMMddHHmmss"), occDuration, station.getEnName(), occQQ, curPeriodNum);
        File newOccFile = new File(outputFolderPath + newOccName);
        try {
            FileUtils.copyFile(occFile, newOccFile);
        } catch (IOException e) {
            e.printStackTrace();
        }
        if (occFile.exists()) {
            occFile.delete();
        }
        /* 发送文件到达通知 */
        // 生成数传数据元数据文件
        List<File> files = new ArrayList<File>() {
        };
        files.add(newPosFile);
        files.add(newOccFile);

        File newMdFile = null;
        /* 生成从CAN中提取的密度参数 */
        if (!isQx01) {
            int mdQQ = 100;
            long mdDuration = Duration.between(scheduledStartTime, scheduledEndTime).getSeconds();
            String newMdName = String.format("gnosLv0_%s_MD_%s.%s.%s.%s%s.dat", satellite.getAlias(),
                    DateUtil.format(scheduledStartTime, "yyyyMMddHHmmss"), mdDuration, station.getEnName(), mdQQ, curPeriodNum);
            File mdFile = new File(outputFolderPath + "CAN数据.dat");
            newMdFile = this.getMdData(mdFile, outputFolderPath + newMdName);
            files.add(newMdFile);
        }

        /* 生成掩星探测仪工程参数（can） */
        int tMxxQQ = 0;
        int rightCount = Integer.parseInt(virtualChannelQualityDetail.get("CAN数据").get("rightCount").toString());
        int totalCount = Integer.parseInt(virtualChannelQualityDetail.get("CAN数据").get("totalCount").toString());
        if (totalCount != 0) {
            tMxxQQ = rightCount * 100 / totalCount;
        }
        String tmxxFileName = String.format("gnosLv0_%s_TMxx_%s.%s.%s.%s%s.dat", satellite.getAlias(),
                DateUtil.format(podStartTime, "yyyyMMddHHmmss"), podDuration, station.getEnName(), tMxxQQ, curPeriodNum);
        File canFile = new File(outputFolderPath + "CAN数据.dat");
        File tmxxFile = new File(outputFolderPath + tmxxFileName);
        try {
            FileUtils.copyFile(canFile, tmxxFile);
        } catch (IOException e) {
            e.printStackTrace();
        }
        files.add(tmxxFile);
        try {
            this.generateDataMetaInfoFile(transmissionTask, station, files);
        } catch (Exception e) {
            log.error("发送DataMetaInfo文件到达通知失败", e);
        }
        sendDataMetaInfoArriveMsg(newOccFile, "MCS_GNOSLV0");
        sendDataMetaInfoArriveMsg(newPosFile, "MCS_GNOGNSS");
        sendDataMetaInfoArriveMsg(tmxxFile, "MCS_GNOSTM");
        if (!isQx01) {
            sendDataMetaInfoArriveMsg(newMdFile, "MCS_MDLV0");
        }
        /* 从CAN数据中获取遥测帧数据 */
        try {
            String bucketName = "data-transmission-output-data";
            List<String> frames = this.getTelemetryFramesFromCanData(srcSatellite, canFile);
            File canFrameDatFile = this.generateCanTelemetryDatFile(srcSatellite, frames, transmissionTask);
            String bucketFilePath = String.format("%s/CAN数据/telemetry_frame/%s", srcSatellite.getEnName().toUpperCase(), canFrameDatFile.getName());
            HWOBSUtil.multipartUpload(bucketName, bucketFilePath, canFrameDatFile);

            /* 放到数传任务管理 */
            BTaskData taskData = new BTaskData(
                    TaskDataTypeEnum.CAN_TELEMETRY_FRAME_FILE,
                    canFrameDatFile.getName(), FileUtil.size(canFrameDatFile),
                    FilePathTypeEnum.OBS, bucketName, bucketFilePath,
                    TaskDataStatusEnum.HANDLE_SUCCESS,
                    LocalDateTime.now(), LocalDateTime.now(),
                    TaskTypeEnum.DATA_TRANSMISSION_TASK, transmissionTask.getId(),
                    IdUtil.getSnowflake(0, 0).nextId());
            taskData.setSatelliteId(satellite.getId());
            ServiceUtil.serviceUtil.getTaskDataService().save(taskData);

            /* 判断是否回放CAN数据 */
            List<Long> analysisCanList = JacksonUtil.jsonToList(ServiceUtil.serviceUtil.enumerateService.getValue("CAN_ANALYSIS_LIST"), Long.class);
            if (analysisCanList.contains(transmissionTask.getSatelliteId())) {
                log.info("{} 开始回放CAN数据", transmissionTask.getSatelliteId());
                TelemetryParseConfig parseConfig = new TelemetryParseConfig(
                        transmissionTask.getId(),
                        DateUtil.toTimestamp(transmissionTask.getActualStartTime()),
                        TelemetryParseConfig.DataTypeEnum.CAN,
                        true);
                FramePlaybackConfig config = FramePlaybackConfig.makeOBSDatConfig(
                        transmissionTask.getSatelliteId(),
                        bucketName, bucketFilePath,
                        30, parseConfig);
                ServiceUtil.serviceUtil.gateWayService.playBackObsDat(config);
            }
            canFrameDatFile.delete();
        } catch (Exception e) {
            log.info("获取CAN数据文件中的遥测帧失败！", e);
        }
    }

    private void getAisData(File aisSrcFile) {
        log.info("{} 提取AIS数据", satellite.getEnName());
        String hexData = ByteUtil.toHex(FileUtil.readBytes(aisSrcFile)), reg = "0EAF000E[0-9A-Z]{16}";
        List<String> aisDataList = RegexUtil.getAll(reg, hexData);
        String aisFileName = FileUtil.getName(transmissionTask.getDatFilePath()).replaceAll(".dat", "_AIS.dat").replaceAll("TM", "YT");
        File aisFile = new File(aisSrcFile.getParent() + File.separator + aisFileName);
        try {
            aisFile.createNewFile();
            BufferedOutputStream outputStream = new BufferedOutputStream(new FileOutputStream(aisFile, true));
            for (String data : aisDataList) {
                if (data.startsWith("0EAF000E49")) {
                    outputStream.write(HexUtil.hexToBytes(data.substring(10, 16)));
                } else if (data.startsWith("0EAF000E00")) {
                    outputStream.write(HexUtil.hexToBytes(data.substring(14)));
                } else {
                    outputStream.write(HexUtil.hexToBytes(data.substring(10)));
                }
            }
            outputStream.close();
        } catch (Exception e) {
            log.error("AIS文件创建失败！", e);
        }
        log.info("{} 提取AIS完成上传至OBS", satellite.getEnName());
        String bucketFilePath = satellite.getEnName() + "/" + aisFileName;
        HWOBSUtil.multipartUpload("data-transmission-raw-data", bucketFilePath, aisFile);
        pushAis(aisFile, aisFileName);
        log.info("通知数据平台处理AIS数据");
        try {
            DataPlatformUtil.playAis(bucketFilePath, satellite.getId());
        } catch (Exception e) {
            log.info("通知数据平台处理AIS数据失败！！！", e);
        }

    }

    private void pushAis(File channeDatFile, String aisFileName) {
        long limitLength = 1024 * 100;
        if (channeDatFile.length() < limitLength) {
            log.error("{} 数据小于 {} Kb ,暂不推送至【瓯海星】", aisFileName, limitLength / 1024);
            channeDatFile.delete();
            ServiceUtil.serviceUtil.serviceLogService.save(ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.DATA_TRANSMISSION_AIS_OHX_PUSH, aisFileName + "，数据过小，不推送至瓯海星 " + channeDatFile.length(), transmissionTask.getId(), satellite.getId()));
            return;
        }
        log.info("{} 推送至【瓯海星】", aisFileName);
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            try {
                BFtpConfig ftpConfig = ServiceUtil.serviceUtil.ftpConfigService.lambdaQuery().eq(BFtpConfig::getType, FileTypeEnum.AIS_PUSH.getType()).last(SystemGlobalConstant.LAST_ONE).one();
                if (ObjectUtil.isNotNull(ftpConfig)) {
                    Sftp ftp = new Sftp(ftpConfig.getHost(), ftpConfig.getPort(), ftpConfig.getFtpUser(), ftpConfig.getFtpPwd(), CharsetUtil.CHARSET_UTF_8);
                    ftp.put(channeDatFile.getPath(), ftpConfig.getUploadPath() + "/" + aisFileName, new SftpMonitor(channeDatFile.length(), aisFileName), Sftp.Mode.APPEND);
                    channeDatFile.delete();
                    ftp.close();
                    ServiceUtil.serviceUtil.serviceLogService.save(ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.DATA_TRANSMISSION_AIS_OHX_PUSH, aisFileName + "推送至瓯海星【成功】 ", transmissionTask.getId(), satellite.getId()));
                }
            } catch (Exception e) {
                log.error("{} 推送至【瓯海星】失敗", aisFileName, e);
                ServiceUtil.serviceUtil.serviceLogService.save(ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.DATA_TRANSMISSION_AIS_OHX_PUSH, aisFileName + "推送至瓯海星【失败】 ", transmissionTask.getId(), satellite.getId()));
            } finally {
                channeDatFile.delete();
            }
        });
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
            String temp = ByteUtil.toHex(buf);
            if (temp.startsWith("03C0000000") ||
                    temp.startsWith("83C0000000")) {
                frameData = new StringBuilder();
            }
            frameData.append(StrUtil.subWithLength(temp, 10, 14));
            if (temp.startsWith("03C0000049")
                    || temp.startsWith("83C0000049")) {
                Matcher matcher = RegexUtil.getMatcher(regex, frameData.toString());
                if (matcher.find()) {
                    frames.add(matcher.group());
                }
            }
        }
        posBIS.close();
        return frames;
    }

    /**
     * 生成Can中的遥测帧dat
     */
    private File generateCanTelemetryDatFile(BSatellite satellite, List<String> frames, BDataTransmissionTask task) {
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
            outputStream.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
        return datFile;
    }

    /**
     * 生成数传数据元数据信息文件
     */
    private void generateDataMetaInfoFile(BDataTransmissionTask task, BStation station, List<File> dataFiles) {
        DataMetaInfoFile dataMetaInfoFile = new DataMetaInfoFile();
        dataMetaInfoFile.setSatelliteId(task.getSatelliteId());
        dataMetaInfoFile.setCycleId(0L);
        StationInfo stationInfo = new StationInfo();
        stationInfo.setName(station.getName());
        stationInfo.setLongitude(station.getLongitude());
        stationInfo.setLatitude(station.getLatitude());
        stationInfo.setAltitude(station.getAltitude());
        dataMetaInfoFile.setStation(stationInfo);
        dataMetaInfoFile.setIsUrgent(false);
        dataMetaInfoFile.setQuality(task.getDatFileQuality().doubleValue());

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
        Map<Long, BSatellite> satelliteMap = ServiceUtil.serviceUtil.enumerateService.getSatelliteMap();
        BSatellite satellite = satelliteMap.get(task.getSatelliteId());
        String dataMetaInfoFilePath = String.format(CacheUtil.getEnum23Value("DataMetaInfoFilePath"), satellite.getEnName(), DateUtil.format(scheduledStartTime, "yyyyMMdd"));
        File outputFolder = new File(dataMetaInfoFilePath);
        if (!outputFolder.exists()) {
            outputFolder.mkdirs();
        }
        String fileName = String.format("dataMetaInfo_%s.json", DateUtil.format(LocalDateTime.now(), "yyyyMMddHHmmss"));
        File dataMetaInfo = new File(dataMetaInfoFilePath + fileName);
        FileWriter fileWriter = new FileWriter(dataMetaInfo, StandardCharsets.UTF_8);
        fileWriter.write(JacksonUtil.toJsonString(dataMetaInfoFile));
        /* 发送文件到达通知 */
        this.sendDataMetaInfoArriveMsg(dataMetaInfo, "MCS_DATA_META_INFO");
    }

    private void sendDataMetaInfoArriveMsg(File metaInfoFile, String fileType) {
        try {
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = new HttpHeaders();
            MediaType type = MediaType.parseMediaType("application/json; charset=UTF-8");
            headers.setContentType(type);
            headers.add("Accept", MediaType.APPLICATION_JSON.toString());
            DataFile file = new DataFile();
            file.setFileName(metaInfoFile.getName());
            file.setFileSize(String.valueOf(metaInfoFile.length()));
            file.setFilePath(metaInfoFile.getAbsolutePath());
            file.setFileType(fileType);
            file.setMd5(SecureUtil.md5(metaInfoFile));
            file.setCreateTime(LocalDateTimeUtil.format(LocalDateTime.now(), "yyyy-MM-dd HH:mm:ss"));
            log.info("发送" + fileType + "文件到达通知入参：" + JSON.toJSON(file));
            String arriveMsgInterfaceUrl = CacheUtil.getEnum23Value("ArriveMsgInterfaceUrl");
            String result = restTemplate.postForObject(arriveMsgInterfaceUrl, file, String.class);
            log.info("发送" + fileType + "文件到达通知返回：" + result);
        } catch (Exception e) {
            log.error("发送文件【%s】到达通知失败", fileType, e);
        }
    }

    private File getMdData(File canFile, String outPath) {
        log.info("提取MD数据");
        String hexData = ByteUtil.toHex(com.ht.cloud.utils.FileUtil.readBytes(canFile)), reg = "0B9F000B[0-9A-Z]{24}";
        List<String> mdData = RegexUtil.getAll(reg, hexData);
        File mdFile = new File(outPath);
        try {
            mdFile.createNewFile();
        } catch (Exception e) {
            log.error("MD文件创建失败！");
        }
        mdData.forEach(data -> {
            try {
                FileUtils.writeByteArrayToFile(mdFile, HexUtil.hexToBytes(data), true);
            } catch (IOException e) {
                e.printStackTrace();
            }
        });
        return mdFile;
    }

    private LocalDateTime[] getOccTimes(File occFile) throws Exception {
        LocalDateTime[] gpsTimeArr = new LocalDateTime[2];
        String cache = "";
        BufferedInputStream posBIS = new BufferedInputStream(new FileInputStream(occFile));
        byte[] buf = new byte[400];
        while (posBIS.read(buf) != -1) {
            String temp = ByteUtil.toHex(buf);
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

    private LocalDateTime[] getPodTimes(File podFile) throws Exception {
        LocalDateTime[] gpsTimeArr = new LocalDateTime[2];
        String cache = "";
        BufferedInputStream posBIS = new BufferedInputStream(new FileInputStream(podFile));
        byte[] buf = new byte[400];
        while (posBIS.read(buf) != -1) {
            String temp = ByteUtil.toHex(buf);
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

    public String hmacsha256(String data, String key) throws Exception {
        Mac sha256_HMAC = Mac.getInstance("HmacSHA256");
        SecretKeySpec secret_key = new SecretKeySpec(key.getBytes("UTF-8"), "HmacSHA256");
        sha256_HMAC.init(secret_key);
        byte[] array = sha256_HMAC.doFinal(data.getBytes("UTF-8"));
        StringBuilder sb = new StringBuilder();
        for (byte item : array) {
            sb.append(Integer.toHexString((item & 0xFF) | 0x100).substring(1, 3));
        }
        return sb.toString();
    }

    private void pushCanData(File[] channelDatFiles) {
        BFtpConfig canFtpConfig = ServiceUtil.serviceUtil.ftpConfigService.lambdaQuery().eq(BFtpConfig::getType, FileTypeEnum.CAN_JOB_PUSH.getType()).last(SystemGlobalConstant.LAST_ONE).one();
        if (ObjectUtil.isNull(canFtpConfig)) {
            return;
        }
        LocalDateTime endTime = LocalDateTimeUtil.parse(canFtpConfig.getCopyPath(), DatePattern.PURE_DATETIME_MS_PATTERN), now = LocalDateTime.now();
        if (now.isBefore(endTime)) {
            for (File channelDatFile : channelDatFiles) {
                String fileName = channelDatFile.getName(), canName = "CAN数据";
                if (canFtpConfig.getDownloadPath().contains(satellite.getLabelName()) && fileName.contains(canName)) {
                    File outFile = new File(channelDatFile.getPath().replaceAll(canName, String.format("%s_CAN", LocalDateTimeUtil.format(transmissionTask.getScheduledStartTime(), DatePattern.PURE_DATETIME_MS_PATTERN))));
                    com.ht.cloud.utils.FileUtil.copy(channelDatFile, outFile, true);
                    CachedThreadPoolSingleton.getInstance().execute(() -> {
                        Ftp ftp = new Ftp(canFtpConfig.getHost(), canFtpConfig.getPort(), canFtpConfig.getFtpUser(), canFtpConfig.getFtpPwd(), CharsetUtil.CHARSET_UTF_8);
                        String ftpPath = String.format("%s/%s", canFtpConfig.getUploadPath(), satellite.getLabelName());
                        log.info("{}##{} CAN数据推送{}", canFtpConfig.getName(), satellite.getCnName(), outFile.getPath());
                        ftp.upload(ftpPath, outFile);
                        try {
                            ftp.close();
                            outFile.delete();
                        } catch (IOException e) {
                            e.printStackTrace();
                        }
                    });
                }
            }
        }
    }

    private void pushDcsData(File... channelDatFiles) {
        String dcsName = "DCS数据", secret = "SNKmJ8kNcBlPCibYwEMX4sHVfvKuYODOf", reqUrl = "https://api.wstaiot.com/apis/api-dfh/aiot/thing/hub/dcs/dfh/v1", uuid = IdUtil.simpleUUID();
        for (File channelDatFile : channelDatFiles) {
            if (channelDatFile.getName().contains(dcsName)) {
                List<Long> pushList = JacksonUtil.jsonToList(ServiceUtil.serviceUtil.enumerateService.getValue("DCS_PUSH_LIST"), Long.class);
                if (pushList.contains(satellite.getId())) {
                    String srcName = com.ht.cloud.utils.FileUtil.getName(srcPath);
                    File outFile = new File(channelDatFile.getPath().replaceAll(dcsName, String.format("%s_DCS", srcName.replaceAll("\\.dat", StrUtil.EMPTY).replaceAll("TM", "YT"))));
                    FileUtil.copy(channelDatFile, outFile, true);
                    CachedThreadPoolSingleton.getInstance().execute(() -> {
                        log.info("开始推送 {} 至斯北图", outFile.getPath());
                        String pushUrl = HWOBSUtil.multipartUploadByFileName("sbt-dcs-data", satellite.getEnName(), outFile).getObjectUrl();
                        Map<String, Object> formMap = new HashMap<>();
                        formMap.put("uri", pushUrl);
                        formMap.put("id", uuid);
                        String lf = "\\n";
                        Map<String, String> headerMap = new HashMap<>();
                        headerMap.put("appKey", "eastred");
                        headerMap.put("timestamp", "" + LocalDateTime.now().toInstant(ZoneOffset.ofHours(8)).toEpochMilli() / 1000);
                        StringBuffer signBuffer = new StringBuffer(reqUrl).append(lf).append("POST").append(lf);
                        headerMap.keySet().stream().sorted().forEach(item -> {
                            signBuffer.append(item).append(StrUtil.COLON).append(headerMap.get(item)).append(lf);
                        });
                        signBuffer.append(lf);
                        formMap.keySet().stream().sorted().forEach(item -> {
                            signBuffer.append(item).append(StrUtil.COLON).append(formMap.get(item)).append(lf);
                        });
                        try {
                            String signInfo = signBuffer.substring(0, signBuffer.length() - lf.length());
                            String sign = hmacsha256(signInfo, secret);
                            log.info("{} 加密信息：{}", signInfo, sign);
                            headerMap.put("sign", sign);
                        } catch (Exception e) {
                            log.info("加密错误");
                        }
                        headerMap.put("id", uuid);
                        headerMap.put(Header.CONTENT_TYPE.getValue(), "application/json");
                        HttpResponse ret = HttpRequest.post(reqUrl)
                                .addHeaders(headerMap)
                                .timeout(3000)
                                .body(JacksonUtil.toJsonString(formMap), "application/json").execute();
                        log.info("思北图返回==》》{}", ret.body());
                        outFile.delete();
                    });
                }
            }
        }
    }

    private BFileHistory generateFileHistory(File downFile) throws Exception {
        BFileHistory fileHistory = new BFileHistory();
        fileHistory.setFileName(downFile.getName());
        fileHistory.setTarFilePath(copyPath);
        fileHistory.setSrcFilePath(srcPath);
        fileHistory.setFtpId(ftpConfig.getId());
        fileHistory.setSatelliteCatlogNum(satellite.getId().toString());
        fileHistory.setFileSize(FileUtil.size(downFile));
        fileHistory.setInsertTime(LocalDateTime.now());
        fileHistory.setStatus(3);
        fileHistory.setType(ftpConfig.getType());
        log.info("文件#{}下载完成", copyPath);
        return fileHistory;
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
        private Double quality;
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

    public static void main(String[] args) {
        String path = "E:\\test_data\\frame\\地面站\\", aisSrcFile = path + "ais数据D星";
        String hexData = ByteUtil.toHex(FileUtil.readBytes(aisSrcFile)), reg = "0EAF000E[0-9A-Z]{16}";
        List<String> aisDataList = RegexUtil.getAll(reg, hexData);
        String aisFileName = path + "OUT_AIS.dat";
        File aisFile = new File(aisFileName);
        try {
            aisFile.createNewFile();
            BufferedOutputStream outputStream = new BufferedOutputStream(new FileOutputStream(aisFile, true));
            for (String data : aisDataList) {
                if (data.startsWith("0EAF000E49")) {
                    outputStream.write(HexUtil.hexToBytes(data.substring(10, 16)));
                } else if (data.startsWith("0EAF000E00")) {
                    outputStream.write(HexUtil.hexToBytes(data.substring(14)));
                } else {
                    outputStream.write(HexUtil.hexToBytes(data.substring(10)));
                }
            }
            outputStream.close();
        } catch (Exception e) {
            log.error("AIS文件创建失败！", e);
        }
        System.out.println("11111111111111");
    }
}
