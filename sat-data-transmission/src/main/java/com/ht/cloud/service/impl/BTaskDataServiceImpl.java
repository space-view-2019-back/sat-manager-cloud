package com.ht.cloud.service.impl;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.CharsetUtil;
import cn.hutool.extra.ftp.Ftp;
import cn.hutool.extra.ssh.Sftp;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.ChannelDatPushInfo;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.FileTypeEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.thread.SftpMonitor;
import com.ht.cloud.util.ServiceUtil;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.dao.mapper.BTaskDataMapper;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.enums.TaskDataStatusEnum;
import com.ht.cloud.service.IBTaskDataService;
import com.ht.cloud.service.RocketMQService;

import cn.hutool.core.util.ObjectUtil;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author wh
 * @since 2022-03-24
 */
@Slf4j
@Service
public class BTaskDataServiceImpl extends ServiceImpl<BTaskDataMapper, BTaskData> implements IBTaskDataService {

    @Autowired
    public RocketMQService rocketMQService;
    
    @Override
    public void updateTaskDataStatus(Long id,Long userId, TaskDataStatusEnum statusEnum) {
        updateTaskDataStatus(id,userId, statusEnum,statusEnum.getDesc());
    }

    @Override
    public void updateTaskDataStatus(Long id,Long userId, TaskDataStatusEnum statusEnum,String desc) {
        lambdaUpdate().set(BTaskData::getUpdateTime, LocalDateTime.now())
                      .set(BTaskData::getStatus, statusEnum)
                      .set(BTaskData::getStatusDesc, desc)
                      .eq(BTaskData::getId, id)
                      .update();
        sendOrderlyLog(id,userId);
    }
    
    private void sendOrderlyLog(Long id,Long userId) {
        BTaskData data = getById(id);
        if(ObjectUtil.isNotEmpty(data)) {
            SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.DATA_TRANSMISSION_PARSE, data, id, data.getSatelliteId()); 
            if(ObjectUtil.isNotNull(userId)) {
                log.setOperateUserId(userId);
            }
            rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        }
    }

    @Override
    public void removeTaskData(Long id) {
        lambdaUpdate().set(BTaskData::getIsDeleted, true)
                      .eq(BTaskData::getId, id)
                      .update();
    }

    @Override
    public void updateGroupId(Long id, Long groupId) {
        boolean isSuccess = lambdaUpdate().set(BTaskData::getGroupId, groupId).eq(BTaskData::getId, id)
            .ne(BTaskData::getGroupId, groupId).update();
        if (isSuccess) {
            lambdaUpdate().set(BTaskData::getGroupId, groupId).eq(BTaskData::getParentId, id).update();
        }
    }

    @Override
    public void pushChannelDat(BDataTransmissionTask dataTransmissionTask, BSatellite satellite, File... channelDatFiles) {
        if(StrUtil.isNotEmpty(satellite.getDatNotifyUrl())){
            satellite =   JacksonUtil.parseObject(ServiceUtil.serviceUtil.enumerateService.getValue("SatelliteList"), new TypeReference<List<BSatellite>>() {
            }).stream().collect(Collectors.toMap(item->item.getId(), sat->sat)).get(satellite.getId());
            /* 推送至中心FTP */
            BFtpConfig ftpConfig = ServiceUtil.serviceUtil.ftpConfigService.lambdaQuery().eq(BFtpConfig::getType, FileTypeEnum.DAT_CACHE_PUSH.getType()).last(SystemGlobalConstant.LAST_ONE).one();
            String fileDomain = ServiceUtil.serviceUtil.enumerateService.getValue("FILE_SER_HOST");
            BFtpConfig canFtpConfig = ServiceUtil.serviceUtil.ftpConfigService.lambdaQuery().eq(BFtpConfig::getType, FileTypeEnum.CAN_JOB_PUSH.getType()).last(SystemGlobalConstant.LAST_ONE).one();

            //            Sftp ftp = new Sftp(ftpConfig.getHost(), ftpConfig.getPort(), ftpConfig.getFtpUser(), ftpConfig.getFtpPwd(), CharsetUtil.CHARSET_UTF_8);
            if(ObjectUtil.isNotNull(ftpConfig)){
                log.info("配置推送信息，准备推送至SFTP");
                String filePath= String.format("%s/%s",satellite.getEnName(), LocalDateTimeUtil.format(LocalDateTime.now(), DatePattern.PURE_DATETIME_MS_PATTERN)),
                        ftpPath = String.format("%s/%s",ftpConfig.getUploadPath()+"/channel",filePath);
//                ftp.mkDirs(ftpPath);

                List<String> pushPathList = new ArrayList<>();
                for(File channelDatFile: channelDatFiles){
                    String  pushPath = ftpPath+"/"+channelDatFile.getName();
                    String retUrl =  HWOBSUtil.multipartUploadByFileName("qxsj-temp",pushPath,channelDatFile).getObjectUrl();
                    pushPathList.add(retUrl);
                    try{
                        pushCanData(canFtpConfig,dataTransmissionTask,satellite,channelDatFile);
                    }catch (Exception e){
                        log.error(e.getMessage(),e);
                    }
//                    ftp.put(channelDatFile.getPath(),pushPath, new SftpMonitor(channelDatFile.length(),channelDatFile.getName()), Sftp.Mode.APPEND);
//                    pushPathList.add(String.format("%s%s",fileDomain,pushPath));
                }
//                ftp.close();
                /* 推送通知 */
                ChannelDatPushInfo pushInfo =  new ChannelDatPushInfo(pushPathList,satellite.getEnName(),dataTransmissionTask.getScheduledStartTime(),satellite.getId(),dataTransmissionTask.getId());
                log.info("推送虚拟信道文件到达通知{} ",JacksonUtil.toJsonString(pushInfo));
                //由于23所这不能通讯，所以走MQ
                ServiceUtil.serviceUtil.rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_CHANNEL_DATA_MSG.concat(satellite.getId().toString()),pushInfo);
            }
        }
    }

    private void pushCanData(BFtpConfig canFtpConfig,BDataTransmissionTask dataTransmissionTask, BSatellite satellite, File srcFile){
        String  fileName= srcFile.getName(),canName="CAN数据";
        if(canFtpConfig.getDownloadPath().contains(satellite.getLabelName()) &&  fileName.contains(canName)){
            File outFile = new File(srcFile.getPath().replaceAll(canName,String.format("%s_CAN",LocalDateTimeUtil.format(dataTransmissionTask.getScheduledStartTime(),DatePattern.PURE_DATETIME_MS_PATTERN))));
            FileUtil.copy(srcFile,outFile,true);
            CachedThreadPoolSingleton.getInstance().execute(()->{
                if(ObjectUtil.isNull(canFtpConfig)){
                    LocalDateTime endTime = LocalDateTimeUtil.parse(canFtpConfig.getCopyPath(),DatePattern.PURE_DATETIME_MS_PATTERN),now = LocalDateTime.now();
                    if(now.isBefore(endTime)){
                        Ftp ftp =  new Ftp (canFtpConfig.getHost(), canFtpConfig.getPort(), canFtpConfig.getFtpUser(), canFtpConfig.getFtpPwd(), CharsetUtil.CHARSET_UTF_8);
                        String ftpPath = String.format("%s/%s", canFtpConfig.getUploadPath() , satellite.getLabelName());
                        log.info("{}##{} CAN数据推送{}",canFtpConfig.getName(),satellite.getCnName(),outFile.getPath());
                        ftp.upload(ftpPath, outFile);
                        try {
                            ftp.close();
                            outFile.deleteOnExit();
                        } catch (IOException e) {
                            e.printStackTrace();
                        }
                    }
                }
            });
        }
    }

}
