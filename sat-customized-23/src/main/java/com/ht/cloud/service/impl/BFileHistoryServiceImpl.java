package com.ht.cloud.service.impl;

import java.io.File;
import java.io.FileInputStream;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.controller.DataTransmissionController;
import com.ht.cloud.dao.mapper.BFileHistoryMapper;
import com.ht.cloud.entity.BFileHistory;
import com.ht.cloud.entity.BFtpConfig;
import com.ht.cloud.entity.BLeoEvent;
import com.ht.cloud.enums.FileTypeEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBFileHistoryService;
import com.ht.cloud.service.IBFtpConfigService;
import com.ht.cloud.service.IBLeoEventService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.vo.FileVo;
import com.jcraft.jsch.Session;
import com.jcraft.jsch.SftpATTRS;
import com.jcraft.jsch.SftpException;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.CharsetUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.crypto.SecureUtil;
import cn.hutool.extra.ssh.JschUtil;
import cn.hutool.extra.ssh.Sftp;
import lombok.extern.slf4j.Slf4j;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author wh
 * @since 2021-07-16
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
    private IBLeoEventService leoEventService;

    @Autowired
    private DataTransmissionController dataTransmissionController;
    
    
    private Long getUpdateTime(Sftp ftp,String filePath) { 
        try {
            SftpATTRS  sftpATTRS = ftp.getClient().lstat(filePath);
            return Long.valueOf(sftpATTRS.getMTime()) * 1000 ;
        } catch (SftpException e) {
            log.info("获取文件{}修改时间失败。。。",filePath);
        }
        return 0L;
    }
    @Override
    public void scanFtpFile() {
        String redisKey = "SMC:CUST23:LOCK:SCANFTP:%s";
        List<BFtpConfig> ftpList = ftpConfigService.lambdaQuery().eq(BFtpConfig::getSatelliteCatlogNum,"46355").eq(BFtpConfig::getFunction, 1).list();
        for (BFtpConfig ftpConfig : ftpList) {
            String redisLockKey = String.format(redisKey, ftpConfig.getType().concat(ftpConfig.getId().toString()).toUpperCase());
            Object obj = redisService.get(redisLockKey);
            if (obj != null) {
                continue;
            }
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                redisService.set(redisLockKey, 1, 60 * 30);
                Sftp ftp = null;
                try {
                    Session session = JschUtil.createSession(ftpConfig.getHost(), ftpConfig.getPort(), ftpConfig.getFtpUser(), ftpConfig.getFtpPwd());
                    ftp = JschUtil.createSftp(session);
                    List<String> checkFileList = ftp.lsFiles(ftpConfig.getUploadPath());
                    List<FileVo> files = checkFileList.stream().filter(fName -> fName.startsWith(ftpConfig.getFilePrefix())).map(fileName -> {
                        return new FileVo(fileName);
                    }).collect(Collectors.toList());
                    
                    if (CollectionUtil.isNotEmpty(files)) 
                    {
                        for (FileVo fileVo:files) {
                            String fileSrcPath = ftpConfig.getUploadPath() + "/" + fileVo.getFileName();
                            fileVo.setUpdateTime(getUpdateTime(ftp, fileSrcPath)); 
                        }
                        files.sort((a, b) -> a.getUpdateTime().compareTo(b.getUpdateTime()));
                        String key = ftpConfig.getType().concat(ftpConfig.getId().toString());
                        Object cacheFileTime = redisService.hGet(RedisGlobalConstant.HASH_SMC_FTP_FILE_TIME, key);
                        //redis 没有缓存最后处理时间，拿最近文件记录的插入时间作为缓存
                        if(ObjectUtil.isEmpty(cacheFileTime)) {
                            BFileHistory dbHistory =  fileHistoryService.lambdaQuery().eq(BFileHistory::getFtpId, ftpConfig.getId()).eq(BFileHistory::getStatus, 4).orderByDesc(BFileHistory::getInsertTime).last("limit 1 offset 0").one();
                            if(ObjectUtil.isNotEmpty(dbHistory)) {
                                cacheFileTime =  dbHistory.getInsertTime().toInstant(ZoneOffset.ofHours(8)).toEpochMilli();
                                redisService.hSet(RedisGlobalConstant.HASH_SMC_FTP_FILE_TIME, key,cacheFileTime.toString());
                            }
                        }
                        Long startTime = Long.valueOf(cacheFileTime.toString());
                        log.info("redis 缓存最后处理时间：{}", DateUtil.formatByDefault(startTime));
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
                        for (FileVo fileVo : saveFileList) {
                            String fileSrcPath = ftpConfig.getUploadPath() + "/" + fileVo.getFileName(), fileTarPath = ftpConfig.getDownloadPath() + "/" + fileVo.getFileName();
                            File downFile = FileUtil.file(fileTarPath);
                            log.info("{} 下载目标文件#{}，下载至#{},文件最后更新时间 {}",ftpConfig.getName(),fileSrcPath,fileTarPath,DateUtil.formatByDefault(fileVo.getUpdateTime()));
                            ftp.download(fileSrcPath, downFile);
                            redisService.hSet(RedisGlobalConstant.HASH_SMC_FTP_FILE_TIME,key,fileVo.getUpdateTime());
                            BFileHistory ety = generateFileHistory(downFile, ftpConfig, fileSrcPath, fileTarPath);
                            //数传的立即处理下载
                            if(FileTypeEnum.DATA_TRANS_DOWNLOAD.getType().equals(ftpConfig.getType())) {
                                handleDataTransDownload(ety);
                            }
                            saveFile.add(ety);
                       }
                       if(CollectionUtil.isNotEmpty(saveFile)) {
                            log.info("{} 扫描完成，保存文件数量{}",ftpConfig.getName(),saveFile.size());
                            ThreadUtil.safeSleep(Math.random() * 1000);
                            fileHistoryService.saveBatch(saveFile);
                       }
                    }
                }catch (Exception e) {
                    log.error("下载文件异常："+ftpConfig.getName(),e);
                } finally {
                    redisService.del(redisLockKey);
                    if(null != ftp) {
                        ftp.close();
                    }
                }
           });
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
        fileHistory.setMd5(SecureUtil.md5(new FileInputStream(downFile)));
        fileHistory.setFileSize(FileUtil.size(downFile));
        fileHistory.setInsertTime(LocalDateTime.now());
        fileHistory.setStatus(3);
        fileHistory.setType(ftpConfig.getType());
        fileHistory.setSatelliteCatlogNum(ftpConfig.getSatelliteCatlogNum());
        log.info("文件#{}下载完成",fileSrcPath);
        return fileHistory;
    }

    @Override
    public void handleFtpFile() {
        String redisKey = "SMC:CUST23:LOCK:HANDLEFILE:%s";
        FileTypeEnum[] fileEnums = {FileTypeEnum.LEO_DOWNLOAD,FileTypeEnum.DATA_TRANS_DOWNLOAD};
        for (FileTypeEnum fileEnum : fileEnums) {
            String redisLockKey = String.format(redisKey, fileEnum.getType().toUpperCase());
            Object obj = redisService.get(redisLockKey);
            if (obj != null) {
                continue;
            }
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                redisService.set(redisLockKey, 1, 60 * 30);
                List<BFileHistory> fileList = fileHistoryService.lambdaQuery().eq(BFileHistory::getType, fileEnum.getType())
                        .eq(BFileHistory::getStatus, fileEnum.getHandleStatus())
                        .eq(BFileHistory::getType, fileEnum.getType()).list();
                if (CollectionUtil.isEmpty(fileList)) {
                    redisService.del(redisLockKey);
                    return;
                }
                switch (fileEnum) {
                    case LEO_DOWNLOAD:
                        handleLeoDownload(fileList);
                        break;
                    case DATA_TRANS_DOWNLOAD:
                        handleDataTransDownload(fileList);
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
    
    private void handleDataTransDownload(List<BFileHistory> fileList) {
        fileList.forEach(item -> {
            handleDataTransDownload(item);
        });
    }
    
    private void handleDataTransDownload(BFileHistory fileHistory) {
        log.info("开始调用服务处理数传文件#{}",fileHistory.getFileName());
        try {
            dataTransmissionController.handleDataTransmissionFile(8L, null, fileHistory.getSrcFilePath());
            fileHistory.setStatus(fileHistory.getStatus() + 1);
        }catch (Exception e) {
            //处理失败...
            fileHistory.setStatus(99);
            log.error("处理数传文件出错",e);
        }
        fileHistory.setUpdateTime(LocalDateTime.now());
    }

    private void handleLeoDownload(List<BFileHistory> fileList) {
        List<BLeoEvent> saveLeoList = new ArrayList<>();
        for (BFileHistory fileHis : fileList) {
            List<String> fileBodyList = FileUtil.readLines(fileHis.getSrcFilePath(), CharsetUtil.UTF_8);
            for (int index = 0; index < fileBodyList.size(); index++) {
                String fileBody = fileBodyList.get(index);
                fileBody = fileBody.substring(0, fileBody.length() - 1);
                String[] dataArr = fileBody.split(",");
                if (dataArr.length == 15) {
                    BLeoEvent leoEvent = new BLeoEvent();
                    leoEvent.setLeoCatalogNumber(dataArr[0]);
                    leoEvent.setGnssCatalogNumber(dataArr[1]);
                    leoEvent.setType(Integer.valueOf(dataArr[2]));
                    leoEvent.setStartTime(DateUtil.toLocalDateTime(Long.valueOf(dataArr[3] + "000")));
                    leoEvent.setEndTime(DateUtil.toLocalDateTime(Long.valueOf(dataArr[4] + "000")));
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
            fileHis.setStatus(fileHis.getStatus() + 1);
            fileHis.setUpdateTime(LocalDateTime.now());
        }
        leoEventService.saveBatch(saveLeoList);
    }
    @Override
    public void scanFtpFile(FileTypeEnum fileType, String fileName) {
        String redisKey = "SMC:CUST23:LOCK:SCAN_FILE_ONE:%s";
        String redisLockKey = String.format(redisKey, fileName);
        Object obj = redisService.get(redisLockKey);
        if (ObjectUtil.isNotEmpty(obj)) {
            log.error("正在下载文件 {}",fileName);
            return;
        }
        BFtpConfig ftpConfig = ftpConfigService.lambdaQuery().eq(BFtpConfig::getType, fileType.getType()).one();
        if(ObjectUtil.isEmpty(fileType)) {
            log.error("DB缺失配置 {}",fileType.getType());
            return ;
        }
        redisService.set(redisLockKey, 1, 60 * 30);
        Sftp ftp = null;
        try {
            Session session = JschUtil.createSession(ftpConfig.getHost(), ftpConfig.getPort(), ftpConfig.getFtpUser(), ftpConfig.getFtpPwd());
            ftp = JschUtil.createSftp(session);
            List<String> checkFileList = ftp.lsFiles(ftpConfig.getUploadPath());
            List<FileVo> files = checkFileList.stream()
                .filter(fName -> fName.equals(fileName))
                .map(ftpFileName -> {
                return new FileVo(ftpFileName);
            }).collect(Collectors.toList());
            if (CollectionUtil.isNotEmpty(files)) {
                for (FileVo fileVo:files) {
                    String fileSrcPath = ftpConfig.getUploadPath() + "/" + fileVo.getFileName();
                    fileVo.setUpdateTime(getUpdateTime(ftp, fileSrcPath)); 
                }
                files.sort((a, b) -> a.getUpdateTime().compareTo(b.getUpdateTime()));
                //拿最新的一个
                FileVo fileVo = files.get(files.size()-1);
                String fileSrcPath = ftpConfig.getUploadPath() + "/" + fileVo.getFileName(), fileTarPath = ftpConfig.getDownloadPath() + "/" + fileVo.getFileName();
                File downFile = FileUtil.file(fileTarPath);
                log.info("{} 下载目标文件#{}，下载至#{},文件最后更新时间 {}",ftpConfig.getName(),fileSrcPath,fileTarPath,DateUtil.formatByDefault(fileVo.getUpdateTime()));
                ftp.download(fileSrcPath, downFile);
                BFileHistory ety = generateFileHistory(downFile, ftpConfig, fileSrcPath, fileTarPath);
                //数传的立即处理下载
                if(FileTypeEnum.DATA_TRANS_DOWNLOAD.getType().equals(ftpConfig.getType())) {
                    handleDataTransDownload(ety);
                }
                log.info("{} 扫描完成，保存文件数量{}",ftpConfig.getName(),1);
                ThreadUtil.safeSleep(Math.random() * 1000);
                fileHistoryService.save(ety);
            }else {
               log.info("未找到下载文件");
            }
        }catch (Exception e) {
            log.error("下载文件异常："+ftpConfig.getName(),e);
        } finally {
            redisService.del(redisLockKey);
            if(null != ftp) {
                ftp.close();
            }
        }
    }
    
}
