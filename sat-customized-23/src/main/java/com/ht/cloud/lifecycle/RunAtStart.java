package com.ht.cloud.lifecycle;

import java.io.File;
import java.io.FileInputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ht.cloud.bo.hy.ReqFilePush;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.controller.DataTransmissionController;
import com.ht.cloud.entity.BFileHistory;
import com.ht.cloud.entity.BFtpConfig;
import com.ht.cloud.entity.BLeoEvent;
import com.ht.cloud.entity.DCustomizedEnumerate23;
import com.ht.cloud.enums.FileTypeEnum;
import com.ht.cloud.enums.hy.HuanYuApiEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBFileHistoryService;
import com.ht.cloud.service.IBFtpConfigService;
import com.ht.cloud.service.IBLeoEventService;
import com.ht.cloud.service.IDCustomizedEnumerate23Service;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.feign.InformationFeignService;
import com.ht.cloud.utils.DateUtil;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.CharsetUtil;
import cn.hutool.crypto.SecureUtil;
import cn.hutool.extra.ssh.Sftp;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2021-07-14
 **/

@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {
    @Autowired
    private IRedisService redisService;
    
    @Autowired
    private IBFtpConfigService ftpConfigService;
    
    @Autowired
    private IBFileHistoryService fileHistoryService;
    
    @Autowired
    private IBLeoEventService leoEventService;
    
    @Autowired
    private InformationFeignService informationFeignService;
    
    @Autowired
    private DataTransmissionController dataTransmissionController;
    
    @Autowired
    private IDCustomizedEnumerate23Service customizedEnumerate23Service;
    
    /**
     * FTP 扫描下载文件
     */
    @Scheduled(cron = "0/30 * * * * ?")
    public void scanFtpFile() {
       String redisKey =  "SMC:CUST23:LOCK:SCANFTP:%s"; 
       List<BFtpConfig> ftpList =  ftpConfigService.lambdaQuery().eq(BFtpConfig::getFunction, 1).list();
       for (BFtpConfig ftpConfig:ftpList) {
           CachedThreadPoolSingleton.getInstance().execute(()->{
               String redisLockKey = String.format(redisKey,ftpConfig.getType().concat(ftpConfig.getId().toString()).toUpperCase());
               Object obj =  redisService.get(redisLockKey);
               if(obj != null) {
                   return;
               }
               redisService.set(redisLockKey,1,60*2);
               Sftp ftp = new Sftp(ftpConfig.getHost(), ftpConfig.getPort(), ftpConfig.getFtpUser(), ftpConfig.getFtpPwd(), CharsetUtil.CHARSET_UTF_8);
               List<String> files = ftp.lsFiles(ftpConfig.getDownloadPath());
               if(CollectionUtil.isEmpty(files)) {
                   redisService.del(redisLockKey);
                   return;
               }
               files.sort((a, b) -> b.compareTo(a));
               String key =  ftpConfig.getType().concat(ftpConfig.getProviderId().toString());
               Object cacheFileName =  redisService.hGet(RedisGlobalConstant.HASH_SMC_FTP_FILE_NAME,key);
               List<BFileHistory> saveFile  = new ArrayList<>();
               boolean startDownload = cacheFileName == null;
               for (String fileName : files) {
                   if(!startDownload) {
                       if(fileName.equals(cacheFileName.toString())) {
                           startDownload = true;
                       }
                      continue;
                   }
                   String fileSrcPath = ftpConfig.getDownloadPath()+"/"+fileName,fileTarPath = ftpConfig.getUploadPath()+"/"+ fileName;
                   File downFile =  FileUtil.file(fileTarPath);
                   ftp.download(fileSrcPath, downFile);
                   BFileHistory fileHistory = new BFileHistory();
                   fileHistory.setFileName(fileName);
                   fileHistory.setTarFilePath(fileSrcPath);
                   fileHistory.setSrcFilePath(fileTarPath);
                   fileHistory.setFtpId(ftpConfig.getId());
                   try {
                       fileHistory.setMd5(SecureUtil.md5(new FileInputStream(downFile)));
                   }  catch (Exception e) {
                        e.printStackTrace();
                   }
                   fileHistory.setFileSize(FileUtil.size(downFile));
                   fileHistory.setInsertTime(LocalDateTime.now());
                   fileHistory.setStatus(3);
                   fileHistory.setType(ftpConfig.getType());
                   fileHistory.setSatelliteCatlogNum(ftpConfig.getSatelliteCatlogNum());
                   log.info("下载文件#{}",fileHistory.getTarFilePath());
                   redisService.hSet(RedisGlobalConstant.HASH_SMC_FTP_FILE_NAME,key,fileName);
                   saveFile.add(fileHistory);
               }
               fileHistoryService.saveBatch(saveFile);
               try {
                   ftp.close();
               } catch (Exception e) {
                   e.printStackTrace();
               }
               redisService.del(redisLockKey);
           });
        }
    }
    
    /**
     * 历史文件处理
     */
    @Scheduled(cron = "0/30 * * * * ?")
    public void handelFtpFile() {
        String redisKey =  "SMC:CUST23:LOCK:HANDELFILE:%s"; 
        for(FileTypeEnum fileEnum:FileTypeEnum.values() ) {
            CachedThreadPoolSingleton.getInstance().execute(()->{
                String redisLockKey = String.format(redisKey, fileEnum.getType().toUpperCase()) ;
                Object obj =  redisService.get(redisLockKey);
                if(obj != null) {
                    return;
                }
                redisService.set(redisLockKey,1,60*2);
                List<BFileHistory> fileList =  fileHistoryService.lambdaQuery().eq(BFileHistory::getType, fileEnum.getType())
                    .eq(BFileHistory::getStatus, fileEnum.getHandelStatus()).list();  
                if(CollectionUtil.isEmpty(fileList)) {
                    redisService.del(redisLockKey);
                    return ;
                }
                switch (fileEnum) {
                    case KEY_PUSH:
                        hadelKeyPush(fileList,3L,fileEnum);
                        break;
                    case LEO_DOWNLOAD:
                        hadelLeoDownload(fileList);
                        break;
                    case DATA_TRANS_DOWNLOAD:
                        hadelDataTransDownload(fileList);
                        break;
                    default:
                        break;
                }
                fileHistoryService.saveOrUpdateBatch(fileList);
                redisService.del(redisLockKey);
            });
        }
    }
    
    private void hadelKeyPush(List<BFileHistory> fileList,Long providerId,  FileTypeEnum fileEnum) {
        BFtpConfig ftpConfig = ftpConfigService.lambdaQuery().eq(BFtpConfig::getProviderId, providerId).eq(BFtpConfig::getType, fileEnum.getType()).one();
        Sftp ftp = new Sftp(ftpConfig.getHost(), ftpConfig.getPort(), ftpConfig.getFtpUser(), ftpConfig.getFtpPwd(), CharsetUtil.CHARSET_UTF_8);
        List<ReqFilePush> push = new ArrayList<>();
        for (BFileHistory fileHis:fileList) {
            String uploadPath = ftpConfig.getUploadPath().concat("/").concat(fileHis.getFileName());
            boolean uploadSuccess =  ftp.upload(fileHis.getFileName(), FileUtil.file(fileHis.getSrcFilePath()));
            log.info("上传文件#{},上传结果为：{}",uploadPath,uploadSuccess);
            if(uploadSuccess) {
                fileHis.setTarFilePath(uploadPath);
                fileHis.setUpdateTime(LocalDateTime.now());
                fileHis.setStatus(fileHis.getStatus()+1);
                ReqFilePush pushInfo = new ReqFilePush();
                BeanUtil.copyProperties(fileHis, pushInfo);
                pushInfo.setFilePath(fileHis.getTarFilePath());
                pushInfo.setFunCode(HuanYuApiEnum.FILE_PUSH_NOTIFY.getFunCode());
                pushInfo.setProviderId(providerId);
                push.add(pushInfo);
            }
        }
        try {
            informationFeignService.filePushNotify(push);
        }catch (Exception e) {
            log.error("调用微服务失败",e);
        }
    }
    
    private void hadelDataTransDownload(List<BFileHistory> fileList) {
        DCustomizedEnumerate23 enum23 = customizedEnumerate23Service.lambdaQuery().eq(DCustomizedEnumerate23::getLabel, "DataOutFilePath").one();
        fileList.forEach(item->{
            dataTransmissionController.handleDataTransmissionFile(8L,item.getSrcFilePath(),enum23.getValue());
            item.setStatus(item.getStatus()+1);
            item.setUpdateTime(LocalDateTime.now());
        });
    }
    
    private void hadelLeoDownload(List<BFileHistory> fileList) {
        List<BLeoEvent> saveLeoList = new ArrayList<>();
        for (BFileHistory fileHis:fileList) {
            List<String> fileBodyList = FileUtil.readLines(fileHis.getSrcFilePath(), CharsetUtil.UTF_8);
            for (int index = 0; index < fileBodyList.size(); index++) {
                String fileBody = fileBodyList.get(index);
                fileBody = fileBody.substring(0,fileBody.length()-1);
                String[] dataArr = fileBody.split(",");
                if(dataArr.length == 15) {
                    BLeoEvent leoEvent = new BLeoEvent();
                    leoEvent.setLeoCatalogNumber(dataArr[0]);
                    leoEvent.setGnssCatalogNumber(dataArr[1]);
                    leoEvent.setType(Integer.valueOf(dataArr[2]));
                    leoEvent.setStartTime(DateUtil.timestamToDatetime(Long.valueOf(dataArr[3]+"000")));
                    leoEvent.setEndTime(DateUtil.timestamToDatetime(Long.valueOf(dataArr[4]+"000")));
                    leoEvent.setStartHeight(dataArr[5]);
                    leoEvent.setEndHeight(dataArr[6]);
                    leoEvent.setStartLatitude(dataArr[7]);
                    leoEvent.setEndLatitude(dataArr[8]);
                    leoEvent.setStartLongitude(dataArr[9]);
                    leoEvent.setEndLongitude(dataArr[10]);
                    leoEvent.setStartLeoLongitude(dataArr[11]);
                    leoEvent.setStartLeoLatitude(dataArr[12]);
                    leoEvent.setEndLeoLongitude(dataArr[13]);
                    leoEvent.setEndLeoLatitude(dataArr[14]);
                    saveLeoList.add(leoEvent);
                }
            }
            fileHis.setStatus(fileHis.getStatus()+1);
            fileHis.setUpdateTime(LocalDateTime.now());
        }
        leoEventService.saveBatch(saveLeoList);
    }

    @Override
    public void run(ApplicationArguments args) {

    }
    
}
