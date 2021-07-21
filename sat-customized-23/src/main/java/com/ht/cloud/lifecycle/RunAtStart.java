package com.ht.cloud.lifecycle;

import java.io.File;
import java.io.FileInputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.net.ftp.FTPFile;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ht.cloud.bo.hy.ReqFilePush;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BFileHistory;
import com.ht.cloud.entity.BFtpConfig;
import com.ht.cloud.entity.BLeoEvent;
import com.ht.cloud.enums.FileTypeEnum;
import com.ht.cloud.enums.hy.HuanYuApiEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBFileHistoryService;
import com.ht.cloud.service.IBFtpConfigService;
import com.ht.cloud.service.IBLeoEventService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.feign.InformationFeignService;
import com.ht.cloud.utils.DateUtil;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.CharsetUtil;
import cn.hutool.extra.ftp.Ftp;
import cn.hutool.extra.ftp.FtpMode;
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
    
    /**
     * FTP 扫描下载文件
     */
    @Scheduled(cron = "0/30 * * * * ?")
    public void scanFtpFile() {
       String redisKey =  "SMC:CUST23:SCANFTP"; 
       List<BFtpConfig> ftpList =  ftpConfigService.lambdaQuery().eq(BFtpConfig::getFunction, 1).list();
       for (BFtpConfig ftpConfig:ftpList) {
           CachedThreadPoolSingleton.getInstance().execute(()->{
               String redisHashKey = ftpConfig.getType().concat(ftpConfig.getId().toString());
               Object obj =  redisService.hGet(redisKey,redisHashKey);
               if(obj != null) {
                   return;
               }
               redisService.hSet(redisKey,redisHashKey,redisHashKey);
               Ftp ftp = new Ftp(ftpConfig.getHost(), ftpConfig.getPort(), ftpConfig.getFtpUser(), ftpConfig.getFtpPwd(), CharsetUtil.CHARSET_UTF_8, FtpMode.Active);
               FTPFile[] files = ftp.lsFiles(ftpConfig.getDownloadPath());
               if(null == files || files.length == 0) {
                   return;
               }
               Arrays.sort(files,(FTPFile f1, FTPFile f2) -> (f1.getName().compareTo(f2.getName())));  
               String key =  ftpConfig.getType().concat(ftpConfig.getProviderId().toString());
               Object cacheFileName =  redisService.hGet(RedisGlobalConstant.HASH_SMC_FTP_FILE_NAME,key);
               List<BFileHistory> saveFile  = new ArrayList<>();
               boolean startDownload = cacheFileName == null;
               for (FTPFile ftpFile : files) {
                   //是文件的类型
                   if(FTPFile.FILE_TYPE == ftpFile.getType()) {
                       if(!startDownload) {
                           if(ftpFile.getName().equals(cacheFileName.toString())) {
                               startDownload = true;
                           }
                          continue;
                       }
                       String fileSrcPath = ftpConfig.getDownloadPath()+"/"+ftpFile.getName(),fileTarPath = ftpConfig.getUploadPath()+"/"+ ftpFile.getName();
                       File downFile =  FileUtil.file(fileTarPath);
                       ftp.download(fileSrcPath, downFile);
                       BFileHistory fileHistory = new BFileHistory();
                       fileHistory.setFileName(ftpFile.getName());
                       fileHistory.setTarFilePath(fileSrcPath);
                       fileHistory.setSrcFilePath(fileTarPath);
                       fileHistory.setFtpId(ftpConfig.getId());
                       try {
                           fileHistory.setMd5(DigestUtils.md5Hex(new FileInputStream(downFile)));
                       }  catch (Exception e) {
                            e.printStackTrace();
                       }
                       fileHistory.setFileSize(ftpFile.getSize());
                       fileHistory.setInsertTime(LocalDateTime.now());
                       fileHistory.setStatus(3);
                       fileHistory.setType(ftpConfig.getType());
                       fileHistory.setSatelliteCatlogNum(ftpConfig.getSatelliteCatlogNum());
                       log.info("下载文件#{}",fileHistory.getTarFilePath());
                       redisService.hSet(RedisGlobalConstant.HASH_SMC_FTP_FILE_NAME,key,ftpFile.getName());
                       saveFile.add(fileHistory);
                   }
               }
               fileHistoryService.saveBatch(saveFile);
               try {
                   ftp.close();
               } catch (Exception e) {
                   e.printStackTrace();
               }
               redisService.hDel(redisKey,redisHashKey);
           });
        }
    }
    
    /**
     * 历史文件处理
     */
    @Scheduled(cron = "0/30 * * * * ?")
    public void handelFtpFile() {
        String redisKey =  "SMC:CUST23:HANDELFILE"; 
        for(FileTypeEnum fileEnum:FileTypeEnum.values() ) {
            CachedThreadPoolSingleton.getInstance().execute(()->{
                String redisHashKey = fileEnum.getType();
                Object obj =  redisService.hGet(redisKey,redisHashKey);
                if(obj != null) {
                    return;
                }
                redisService.hSet(redisKey,redisHashKey,redisHashKey);
                List<BFileHistory> fileList =  fileHistoryService.lambdaQuery().eq(BFileHistory::getType, fileEnum.getType())
                    .eq(BFileHistory::getStatus, fileEnum.getHandelStatus()).list();  
                switch (fileEnum) {
                    case KEY_PUSH:
                        hadelKeyPush(fileList,3L,fileEnum);
                        break;
                    case LEO_DOWNLOAD:
                        hadelLeoDownload(fileList);
                        break;
                    default:
                        break;
                }
               redisService.hDel(redisKey,redisHashKey);
            });
        }
    }
    
    private void hadelKeyPush(List<BFileHistory> fileList,Long providerId,  FileTypeEnum fileEnum) {
        if(CollectionUtil.isEmpty(fileList)) {
            return ;
        }
        BFtpConfig ftpConfig = ftpConfigService.lambdaQuery().eq(BFtpConfig::getProviderId, providerId).eq(BFtpConfig::getType, fileEnum.getType()).one();
        Ftp ftp = new Ftp(ftpConfig.getHost(), ftpConfig.getPort(), ftpConfig.getFtpUser(), ftpConfig.getFtpPwd(), CharsetUtil.CHARSET_UTF_8, FtpMode.Active);
        List<ReqFilePush> push = new ArrayList<>();
        for (BFileHistory fileHis:fileList) {
            String uploadPath = ftpConfig.getUploadPath().concat("/").concat(fileHis.getFileName());
            boolean uploadSuccess =  ftp.upload(ftpConfig.getUploadPath(),fileHis.getFileName(), FileUtil.file(fileHis.getSrcFilePath()));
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
        //更新状态
        fileHistoryService.saveOrUpdateBatch(fileList);
    }
    
    private void hadelLeoDownload(List<BFileHistory> fileList) {
        if(CollectionUtil.isEmpty(fileList)) {
            return ;
        }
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
        fileHistoryService.saveOrUpdateBatch(fileList);
    }

    @Override
    public void run(ApplicationArguments args) {

    }
    
}
