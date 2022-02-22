package com.ht.cloud.service.impl;

import java.io.File;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

import org.apache.commons.net.ftp.FTPFile;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.DataTransFileInfo;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.dao.mapper.BFileHistoryMapper;
import com.ht.cloud.entity.BFileHistory;
import com.ht.cloud.entity.BFtpConfig;
import com.ht.cloud.enums.FileTypeEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBFileHistoryService;
import com.ht.cloud.service.IBFtpConfigService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.RegexUtil;
import com.ht.cloud.vo.FileVo;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.ftp.Ftp;
import lombok.extern.slf4j.Slf4j;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author wh
 * @since 2022-01-27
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
    private  RocketMQService rocketMQService;
    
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
                    ftp.getClient().enterLocalPassiveMode();
                    FTPFile[] ftpFiles = ftp.lsFiles(ftpConfig.getUploadPath());
//                    log.info("FPT 根目录{},文件处理路径 {} ", ftp.pwd(),ftpConfig.getUploadPath());
                    if(ObjectUtil.isEmpty(ftpFiles)) {
                        log.info("{} 文件列表为空",ftpConfig.getName());
                        return;
                    }
                    List<FTPFile> checkFileList =  Arrays.asList(ftpFiles);
                    List<FileVo> files = checkFileList.stream().filter(ftpFile -> {
                        Matcher matcher = RegexUtil.getMatcher(ftpConfig.getFilePrefix(), ftpFile.getName());
                        if (matcher.find()) {
                            //需要文件相差时间判断
                            if(ftpConfig.getBetweenSecond() > 0 ) {
                                String[] fileInfo =   matcher.group().split("_");
                                long betweenSeconds = Duration.between(DateUtil.parseLocalDateTime(fileInfo[3]+fileInfo[4], "yyyyMMddHHmmss"), LocalDateTime.now()).getSeconds();
                                return betweenSeconds > ftpConfig.getBetweenSecond();
                            }
                            return true;
                        }
                        return false;
                    }).map(ftpFile -> {
                        return new FileVo(ftpFile.getName(),ftpFile.getTimestamp().getTimeInMillis(),ftpFile.getSize());
                    }).collect(Collectors.toList());
                    if (CollectionUtil.isNotEmpty(files)){
                        files.sort((a, b) -> a.getUpdateTime().compareTo(b.getUpdateTime()));
                        String key = ftpConfig.getType().concat(ftpConfig.getId().toString());
                        Object cacheFileTime = redisService.hGet(RedisGlobalConstant.HASH_SMC_FTP_FILE_TIME, key);
                        Long startTime = cacheFileTime == null ? 0L : Long.valueOf(cacheFileTime.toString());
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
                        
                        ftp.cd(ftpConfig.getUploadPath());
//                        log.info("FTP路径 {} ",ftp.pwd());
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
                                try {
                                    startPrintDownInfo(downFile,fileVo,printKey);
                                    //本地测试环境，不需要下载
                                    if(!downFile.exists()) {
                                        ftp.download(fileVo.getFileName(), downFile);
                                    }
                                }catch (Exception e) {
                                    log.error("FTP下载出错",e);
                                }finally {
                                    redisService.del(printKey);
                                }
                                ety.setStatus(ety.getStatus() + 1);
                                ety.setUpdateTime(LocalDateTime.now());
                                fileHistoryService.save(ety);
                                log.info("文件#{}下载完成,待处理",fileVo.getFileName());
                                handleDataTransDownload(ftpConfig,ety,outPath);
                            }
                       }
                       if(CollectionUtil.isNotEmpty(saveFileList)) {
                            log.info("{} 扫描完成，保存文件数量{}",ftpConfig.getName(),saveFileList.size());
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
            while(downFile.length() < fileVo.getFileSize()
                || redisService.hasKey(printKey)) {
                log.info("{} >>>>>> {} %",fileVo.getFileName(), NumberUtil.div(downFile.length(), fileVo.getFileSize().longValue())*100);
                ThreadUtil.safeSleep(1000);
            }
        });
    }

    private void handleDataTransDownload(BFtpConfig ftpConfig,BFileHistory fileHistory,String outPath) {
            log.info("开始调用MQ服务处理数传文件#{}",fileHistory.getFileName());
            try {
                Long satId = Long.valueOf(ftpConfig.getSatelliteCatlogNum());
                DataTransFileInfo dataFileInfo =new DataTransFileInfo(satId, fileHistory.getSrcFilePath(),fileHistory.getFileName(), outPath);
                if(ftpConfig.getFunction().intValue() == 4) {
                    dataFileInfo.setDataId(fileHistory.getId());
                }
                dataFileInfo.setDownloadPath(ftpConfig.getDownloadPath());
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
