package com.ht.cloud.service.impl;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.apache.commons.net.ftp.FTPFile;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.DataTransFileInfo;
import com.ht.cloud.bo.hy.ReqFilePush;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.controller.ProviderController;
import com.ht.cloud.dao.mapper.BFileHistoryMapper;
import com.ht.cloud.entity.BFileHistory;
import com.ht.cloud.entity.BFtpConfig;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.enums.FileTypeEnum;
import com.ht.cloud.enums.hy.HuanYuApiEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBFileHistoryService;
import com.ht.cloud.service.IBFtpConfigService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.vo.FileVo;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.CharsetUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.ftp.Ftp;
import cn.hutool.extra.ssh.Sftp;
import lombok.extern.slf4j.Slf4j;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author wh
 * @since 2021-08-05
 */
@Slf4j
@Service
public class BFileHistoryServiceImpl extends ServiceImpl<BFileHistoryMapper, BFileHistory> implements IBFileHistoryService {
    @Autowired
    private IRedisService redisService;

    @Autowired
    private IBFtpConfigService ftpConfigService;

    @Autowired
    private IBFileHistoryService fileHistoryService;
    
    @Autowired
    private ProviderController providerController; 
    
    @Autowired
    private IBStationService stationService;
    
    @Autowired
    private  RocketMQService rocketMQService;
     
    @Override
    public void handleFtpFile() {
        String redisKey = "SMC:INFORMATION:LOCK:HANDLEFILE:%s";
        FileTypeEnum[] fileEnums = {FileTypeEnum.KEY_PUSH};
        for (FileTypeEnum fileEnum : fileEnums) {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                String redisLockKey = String.format(redisKey, fileEnum.getType().toUpperCase());
                Object obj = redisService.get(redisLockKey);
                if (obj != null) {
                    return;
                }
                redisService.set(redisLockKey, 1, 60 * 2);
                List<BFileHistory> fileList = fileHistoryService.lambdaQuery().eq(BFileHistory::getType, fileEnum.getType())
                        .eq(BFileHistory::getStatus, fileEnum.getHandleStatus())
                        .eq(BFileHistory::getType, fileEnum.getType())
                        .list();
                if (CollectionUtil.isEmpty(fileList)) {
                    redisService.del(redisLockKey);
                    return;
                }
                switch (fileEnum) {
                    case KEY_PUSH:
                        handleKeyPush(fileList, 3L, fileEnum);
                        break;
                    default:
                        redisService.del(redisLockKey);
                        return;
                }
                fileHistoryService.saveOrUpdateBatch(fileList);
                redisService.del(redisLockKey);
            });
        }
    }
    
    private void handleKeyPush(List<BFileHistory> fileList, Long providerId, FileTypeEnum fileEnum) {
        BFtpConfig ftpConfig = ftpConfigService.lambdaQuery().eq(BFtpConfig::getProviderId, providerId).eq(BFtpConfig::getType, fileEnum.getType()).one();
        Sftp ftp = new Sftp(ftpConfig.getHost(), ftpConfig.getPort(), ftpConfig.getFtpUser(), ftpConfig.getFtpPwd(), CharsetUtil.CHARSET_UTF_8);
        List<ReqFilePush> push = new ArrayList<>();
        for (BFileHistory fileHis : fileList) {
            String uploadPath = ftpConfig.getUploadPath().concat("/").concat(fileHis.getFileName());
            File srcFile =  FileUtil.file(fileHis.getSrcFilePath());
            if(!srcFile.exists()) {
                log.error("文件不存在。。。。id#{}",fileHis.getSrcFilePath(),fileHis.getId());
                fileHis.setUpdateTime(LocalDateTime.now());
                fileHis.setStatus(fileHis.getStatus() + 1);
                continue;
            }
            boolean uploadSuccess =  ftp.upload(uploadPath,srcFile);
            log.info("上传文件#{},上传结果为：{}",uploadPath,uploadSuccess);
            if(uploadSuccess) {
                fileHis.setTarFilePath(uploadPath);
                fileHis.setUpdateTime(LocalDateTime.now());
                fileHis.setStatus(fileHis.getStatus() + 1);
                ReqFilePush pushInfo = new ReqFilePush();
                BeanUtil.copyProperties(fileHis, pushInfo);
                pushInfo.setFilePath(fileHis.getTarFilePath());
                pushInfo.setFunCode(HuanYuApiEnum.FILE_PUSH_NOTIFY.getFunCode());
                pushInfo.setProviderId(providerId);
                push.add(pushInfo);
            }
        }
        ftp.close();
        try {
            providerController.infoFilePushNotify(push);
        } catch (Exception e) {
            log.error("调用微服务失败", e);
        }
    }

    @Override
    public void scanFtpFile() {
        String redisKey = "SMC:INFORMATION:LOCK:SCANFTP:%s";
        List<BFtpConfig> ftpList = ftpConfigService.lambdaQuery().ge(BFtpConfig::getFunction, 3).list();
        for (BFtpConfig ftpConfig : ftpList) {
            String redisLockKey = String.format(redisKey, ftpConfig.getType().concat(ftpConfig.getId().toString()).toUpperCase());
            Object obj = redisService.get(redisLockKey);
            if (obj != null) {
                continue;
            }
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                redisService.set(redisLockKey, 1, 60 * 60);
                try {
                    Ftp ftp = new Ftp(ftpConfig.getHost(), ftpConfig.getPort(), ftpConfig.getFtpUser(), ftpConfig.getFtpPwd());
                    FTPFile[] ftpFiles = ftp.lsFiles(ftpConfig.getUploadPath());
                    if(ObjectUtil.isEmpty(ftpFiles)) {
                        log.info("文件列表为空");
                        return;
                    }
                    List<FTPFile> checkFileList =  Arrays.asList(ftpFiles);
                    List<FileVo> files = checkFileList.stream().filter(ftpFile -> ftpFile.getName().startsWith(ftpConfig.getFilePrefix())).map(ftpFile -> {
                        return new FileVo(ftpFile.getName(),ftpFile.getTimestamp().getTimeInMillis(),ftpFile.getSize());
                    }).collect(Collectors.toList());
                    if (CollectionUtil.isNotEmpty(files)){
                        files.sort((a, b) -> a.getUpdateTime().compareTo(b.getUpdateTime()));
                        String key = ftpConfig.getType().concat(ftpConfig.getId().toString());
                        Object cacheFileTime = redisService.hGet(RedisGlobalConstant.HASH_SMC_FTP_FILE_TIME, key);
                        Long startTime = cacheFileTime == null ? 0L : Long.valueOf(cacheFileTime.toString());
                        if (startTime > 0) {
                            log.info("redis 缓存最后处理时间：{}", DateUtil.formatByDefault(startTime));
                        }
                        List<FileVo> saveFileList = files.stream().filter(fileVo -> fileVo.getUpdateTime() > startTime)
                            .filter(fileVo->{
                                String timeCacheKey  = String.format(RedisGlobalConstant.HASH_SMC_FTP_FILE_TIME_CACHE, fileVo.getFileName());
                                Object timeCache = redisService.get(timeCacheKey);
                                if(ObjectUtil.isEmpty(timeCache)) {
                                    //缓存更新时间
                                    redisService.set(timeCacheKey, fileVo.getUpdateTime().toString(), 30*60);
                                    return false;
                                }
                               log.info("当前文件时间 {} ###### 缓存时间 {} ",fileVo.getUpdateTime(),timeCache);
                               //当前文件时间和缓存时间不一致,文件有更新
                               if(!fileVo.getUpdateTime().equals(Long.valueOf(timeCache.toString()))) {
                                  log.info("文件{}更新，最近时间{},等待更新完成",fileVo.getFileName(),fileVo.getUpdateTime()); 
                                  //缓存更新时间,跳过文件
                                  redisService.set(timeCacheKey, fileVo.getUpdateTime().toString(), 30*60);
                                  return false;
                               }
                               log.info("文件{}更新完成，等待下载",fileVo.getFileName());
                               return true;
                            }).collect(Collectors.toList());
                        
                        List<BFileHistory> saveFile =  new ArrayList<>();
                        ftp.cd(ftpConfig.getUploadPath());
                        log.info("FTP路径 {} ",ftp.pwd());
                        for (FileVo fileVo : saveFileList) {
                            String fileTarPath = ftpConfig.getDownloadPath() + File.separator + fileVo.getFileName();
                            File downFile = FileUtil.file(fileTarPath);
                            log.info("{} 下载目标文件#{}，下载至#{},文件最后更新时间 {}",ftpConfig.getName(),fileVo.getFileName(),fileTarPath,DateUtil.formatByDefault(fileVo.getUpdateTime()));
                            redisService.hSet(RedisGlobalConstant.HASH_SMC_FTP_FILE_TIME,key,fileVo.getUpdateTime());
                            BFileHistory ety = generateFileHistory(downFile, ftpConfig, ftpConfig.getUploadPath() + File.separator + fileVo.getFileName(), fileTarPath);
                            //数传的立即处理下载
                            String outPath = ftpConfig.getDownloadPath()+File.separator+downFile.getName().substring(downFile.getName().indexOf("_")+1,downFile.getName().length()-4)+File.separator;
                            if(FileTypeEnum.DATA_TRANS_DOWNLOAD.getType().equals(ftpConfig.getType())) {
                                String printKey =String.format("SMC:INFORMATION:FILE:PROGRES:%s", fileVo.getFileName()) ;
                                startPrintDownInfo(downFile,fileVo,printKey);
                                try {
                                    ftp.download(fileVo.getFileName(), downFile);
                                }catch (Exception e) {
                                    log.error("FTP下载出错",e);
                                }finally {
                                    redisService.del(printKey);
                                }
                                log.info("文件#{}下载完成,待处理",fileVo.getFileName());
                                handleDataTransDownload(ftpConfig,ety,outPath);
                                //文件复制到指定文件夹
                                if(ftpConfig.getFunction().intValue() == 4) {
                                    handleDataTransCopy(ftp,ftpConfig,ety);
                                }
                                ety.setStatus(ety.getStatus() + 1);
                                ety.setUpdateTime(LocalDateTime.now());
                            }
                            saveFile.add(ety);
                       }
                       if(CollectionUtil.isNotEmpty(saveFile)) {
                            log.info("{} 扫描完成，保存文件数量{}",ftpConfig.getName(),saveFile.size());
                            ThreadUtil.safeSleep(Math.random() * 1000);
                            fileHistoryService.saveBatch(saveFile);
                       }
                    }
                    ftp.close();
                }catch (Exception e) {
                    log.error("下载文件异常："+ftpConfig.getName(),e);
                } finally {
                    redisService.del(redisLockKey);
                }
           });
        }
    }
    
    private void startPrintDownInfo(File downFile, FileVo fileVo,String printKey) {
        redisService.set(printKey, "1");
        CachedThreadPoolSingleton.getInstance().execute(()->{
            while(downFile.length()!= fileVo.getFileSize()
                || redisService.hasKey(printKey)) {
                log.info("{} >>>>>> {} %",fileVo.getFileName(), NumberUtil.div(downFile.length(), fileVo.getFileSize().longValue())*100);
                ThreadUtil.safeSleep(1000);
            }
        });
    }

    private void handleDataTransCopy(Ftp ftp,BFtpConfig ftpConfig, BFileHistory ety) {
        String copyPath = ftpConfig.getCopyPath();
        log.info("{} 移动文件至>>> {} ",ety.getFileName(),copyPath);
        String[] fileNameArray =  ety.getFileName().split("_");
        List<BStation> satList =  stationService.lambdaQuery().eq(BStation::getBitMark,fileNameArray[1]).list();
        if(CollectionUtil.isEmpty(satList)) {
            log.error("{} 地面站标识错误!!",fileNameArray[1]);
            return;
        }
        //"XMU_2022_01_24_13_14_48_JH"
        String fileName = String.format( "XMU_%s_%s_%s_%s_%s_%s_%s.dat", 
            fileNameArray[3].substring(0, 4),
            fileNameArray[3].substring(4, 6),
            fileNameArray[3].substring(6, 8),
            fileNameArray[4].substring(0, 2),
            fileNameArray[4].substring(2, 4),
            fileNameArray[3].substring(4, 6),
            satList.get(0).getEnName());
        try {
            ftp.getClient().rename(ety.getFileName(), copyPath+File.separator+fileName);
        } catch (IOException e) {
             log.error("移动失败>>> ",e);
        }
        log.info("{} 移动并重命名为 {} ",ety.getFileName(), fileName);
    }

    private void handleDataTransDownload(BFtpConfig ftpConfig,BFileHistory fileHistory,String outPath) {
            log.info("开始调用MQ服务处理数传文件#{}",fileHistory.getFileName());
            try {
                Long satId = Long.valueOf(ftpConfig.getSatelliteCatlogNum());
                DataTransFileInfo dataFileInfo =new DataTransFileInfo(satId, fileHistory.getSrcFilePath(),fileHistory.getFileName(), outPath);
                rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_DATA_TRANS_FILE, dataFileInfo);
            }catch (Exception e) {
               log.error(fileHistory.getFileName()+"  处理数传文件出错",e);
            }
    }

    private BFileHistory generateFileHistory(File downFile,BFtpConfig ftpConfig,String fileSrcPath,String fileTarPath) throws Exception {
        BFileHistory fileHistory = new BFileHistory();
        fileHistory.setFileName(downFile.getName());
        fileHistory.setTarFilePath(fileSrcPath);
        fileHistory.setSrcFilePath(fileTarPath);
        fileHistory.setFtpId(ftpConfig.getId());
        //再次拿取本地文件
        downFile = FileUtil.file(fileTarPath);
//        fileHistory.setMd5(SecureUtil.md5(downFile));
        fileHistory.setFileSize(FileUtil.size(downFile));
        fileHistory.setInsertTime(LocalDateTime.now());
        fileHistory.setStatus(3);
        fileHistory.setType(ftpConfig.getType());
        fileHistory.setSatelliteCatlogNum(ftpConfig.getSatelliteCatlogNum());
        return fileHistory;
    }
    
}
