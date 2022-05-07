package com.ht.cloud.thread;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.pinyin.PinyinUtil;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.DataTransFileInfo;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTaskData;
import com.ht.cloud.enums.FilePathTypeEnum;
import com.ht.cloud.enums.TaskDataStatusEnum;
import com.ht.cloud.enums.TaskDataTypeEnum;
import com.ht.cloud.enums.TaskTypeEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.util.ServiceUtil;
import com.ht.cloud.utils.HWOBSUtil;
import com.ht.cloud.utils.JacksonUtil;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@NoArgsConstructor
public class DataHandleThread extends Thread {

    private DataHandleInfo handleInfo;

    private String threadId;

    public DataHandleThread(DataHandleInfo handleInfo) {
        super();
        this.handleInfo = handleInfo;
        this.threadId = handleInfo.getTaskData().getId().toString();
        String handleJson = JacksonUtil.toJsonString(handleInfo);
        log.info("@@{}添加至队列，等待分包，待处理", JacksonUtil.toJsonString(handleInfo));
        ServiceUtil.serviceUtil.redisService.hSet(RedisGlobalConstant.HASH_SMC_DATATRANSMISSION_QUEUE, threadId, handleJson);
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

    private void startHandle() {
        log.info("Thread{}开始处理", threadId);
        BSatellite satellite = ServiceUtil.serviceUtil.satelliteService.getById(handleInfo.getTaskData().getSatelliteId());
        String datPath = ServiceUtil.getRootPath() + satellite.getEnName() + File.separator;
        String downloadPath = datPath + handleInfo.getTaskData().getName();
        String outPath = downloadPath.substring(0, downloadPath.length() - 4) + File.separator;
        log.info("开始从OBS下载文件 {}", handleInfo.getTaskData().getPath(), downloadPath);
        //统一从OBS上下载
        HWOBSUtil.multipartDownload("data-transmission-raw-data", handleInfo.getTaskData().getPath(), downloadPath);
        ServiceUtil.serviceUtil.redisService.set(handleInfo.getRedisKey(), handleInfo.getRedisKey());
        log.info("{} 开始处理 {}", handleInfo.getTaskData().getSatelliteId(), handleInfo.getTaskData().getPath());
        CommonResponse<Object> handleRet = CommonResponse.error("");
        try {
            handleRet = ServiceUtil.serviceUtil.dataTransmissionController.handleDataTransmissionFile(handleInfo.getTaskData().getSatelliteId(), null, downloadPath, outPath);
        } catch (Exception e) {
            log.error(e.getMessage(), e);
        } finally {
            ServiceUtil.serviceUtil.redisService.del(handleInfo.getRedisKey());
        }
        log.info("{} 完成处理 {}", handleInfo.getTaskData().getSatelliteId(), handleInfo.getTaskData().getPath());
        boolean isSuccess = handleRet.isStatus();
        if (!isSuccess) {
            return;
        }
        Map<String, Object> retMap = (Map<String, Object>) handleRet.getInfo();
        Long taskId = Long.valueOf(retMap.get("dataId").toString());
        Long stationId = ObjectUtil.isEmpty(retMap.get("stationId")) ? null : Long.valueOf(retMap.get("stationId").toString());
        Long fTaskId = taskId;
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            ServiceUtil.serviceUtil.satInformationService.dataTransmissionEndNotify(fTaskId);
        });
        ServiceUtil.serviceUtil.taskDataService.lambdaUpdate().set(BTaskData::getStatus, isSuccess ? 3 : 4).eq(BTaskData::getId, handleInfo.getTaskData().getId()).update();
        //源文件删除
        new File(downloadPath).delete();
        List<String> imageChannel = handleInfo.getHandleChannels().stream().filter(fileInfo -> fileInfo.indexOf("载荷") > -1).collect(Collectors.toList());
        List<String> aisChannel = handleInfo.getHandleChannels().stream().filter(fileInfo -> fileInfo.indexOf("AIS") > -1).collect(Collectors.toList());
        channelDatHandly(imageChannel, datPath, outPath, satellite, handleInfo.getTaskData(), stationId, 1);
        channelDatHandly(aisChannel, datPath, outPath, satellite, handleInfo.getTaskData(), stationId, 0);
    }

    private void endHandle() {
        log.info("Thread{}处理完成", threadId);
        ServiceUtil.serviceUtil.redisService.hDel(RedisGlobalConstant.HASH_SMC_DATATRANSMISSION_QUEUE, threadId);
    }

    private void channelDatHandly(List<String> dataChannels, String datPath, String outPath, BSatellite satellite, BTaskData taskData, Long stationId, int type) {
        if (CollectionUtil.isNotEmpty(dataChannels)) {
            dataChannels.forEach(channelName -> {
                String filePath = outPath + channelName + ".dat";
                File chekFile = new File(filePath);
                if (FileUtil.size(chekFile) > 0) {
                    log.info("{} 推送至MQ {}", satellite.getEnName(), filePath);
                    String subPath = PinyinUtil.getFirstLetter(channelName, "").toUpperCase();
                    DataTransFileInfo pushInfo = new DataTransFileInfo(satellite.getId(), filePath, chekFile.getName(), outPath + subPath, taskData.getId().toString());
                    if (type == 1) {
                        pushInfo.setDownloadPath(datPath);
                        pushInfo.setStationId(stationId);
                        ServiceUtil.serviceUtil.satImageProcessorServices.handleImageData(pushInfo);
                    } else {
                        //HN0101_13300301_SC_20220409_224040_00000_0001_AIS.dat
                        String aisFileName = taskData.getName().substring(0, taskData.getName().length() - 4) + "_AIS.dat";
                        String bucketFilePath = satellite.getEnName() + "/" + aisFileName;
                        HWOBSUtil.multipartUpload("data-transmission-raw-data", bucketFilePath, chekFile);
                        pushInfo.setSroucePath(bucketFilePath);
                        pushInfo.setOutPath(filePath);
                        ServiceUtil.serviceUtil.rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_RELEASE_AIS_MSG, pushInfo);
                        chekFile.delete();
                        BTaskData data = new BTaskData(
                                TaskDataTypeEnum.AIS_FILE,
                                aisFileName, chekFile.length(),
                                FilePathTypeEnum.OBS, "data-transmission-raw-data",
                                bucketFilePath, TaskDataStatusEnum.HANDLE_SUCCESS,
                                LocalDateTime.now(), LocalDateTime.now(),
                                TaskTypeEnum.DATA_TRANSMISSION_TASK, taskData.getTaskId());
                        data.setSatelliteId(satellite.getId());
                        ServiceUtil.serviceUtil.taskDataService.save(data);
                    }
                } else {
                    log.info("{} #{}文件大小为0，跳过", satellite.getEnName(), filePath);
                }
            });
        }
    }

}
