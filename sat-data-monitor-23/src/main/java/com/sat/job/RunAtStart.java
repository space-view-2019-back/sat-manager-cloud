package com.sat.job;

import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.extra.ftp.Ftp;
import com.sat.properties.SatFtpProperties;
import com.sat.utils.CalcUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.net.ftp.FTPFile;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.sql.Timestamp;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {

    @Autowired
    private SatFtpProperties ftpConfig;

    @Override
    public void run(ApplicationArguments args){

        new Thread(this::scanDataFile).start();

    }

    public void scanDataFile() {
        log.info("自定义扫描文件路径并上传至FTP");
        while (true) {
            log.info("开始扫描 {}", ftpConfig.getScanPath());
            Arrays.stream(FileUtil.ls(ftpConfig.getScanPath())).filter(dataFile -> dataFile.getName().matches(ftpConfig.getScanReg()))
                    .forEach(dataFile -> {
                        String[] dataNameInfo = dataFile.getName().split("_");
                        String dirPath = ftpConfig.getUploadPath() + dataNameInfo[0]
                                ,fileSizeInfo = CalcUtils.getFileMb(dataFile.length());
                        log.info("发现文件 {} ,大小为 {},最后更新日期 {}", dataFile.getName()
                                , fileSizeInfo
                                , LocalDateTimeUtil.formatNormal(new Timestamp(dataFile.lastModified()).toLocalDateTime()));
                        try {
                            Ftp ftp = new Ftp(ftpConfig.getFtpHost(), ftpConfig.getFtpPort(), ftpConfig.getFtpUser(), ftpConfig.getFtpPwd());
                            /* 设置超时时间 */
                            ftp.getClient().setSoTimeout(60 * 1000);
                            ftp.getClient().enterLocalPassiveMode();
                            checkDirectory(ftp,dirPath);
                            ftp.getClient().setCopyStreamListener(new SatCopyStreamAdapter(dataFile.getName(),dataFile.length(),fileSizeInfo));
                            boolean uploadSuccess = ftp.upload(dirPath, dataFile);
                            log.info("文件 {} ,文件上传结果{}", dataFile.getName(), uploadSuccess);
                            /* 上传成功，二次确认 */
                            if(uploadSuccess){
                               try{
                                   FTPFile[] ftpFiles = ftp.lsFiles(dirPath);
                                   List<FTPFile> ftpFileList = Arrays.stream(ftpFiles).filter(srcFtpFile->srcFtpFile.getName().equals(dataFile.getName())).collect(Collectors.toList());
                                   if(ArrayUtil.isNotEmpty(ftpFileList) ){
                                       FTPFile ftpFile = ftpFileList.get(0);
                                       if(dataFile.length() == ftpFile.getSize()){
                                           dataFile.delete();
                                           log.info("上传文件【{}】二次确认无误，删除备份文件",dataFile.getName());
                                       }else{
                                           log.error("上传文件【{}】二次确认，发现上传文件【与实际大小不一致】！！！！！{}===>>>>>>{}",dataFile.getName()
                                                   ,fileSizeInfo,CalcUtils.getFileMb(ftpFile.getSize()));
                                       }
                                   }else{
                                       log.error("上传文件【{}】二次确认，发现上传文件【不存在】！！！！！",dataFile.getName());
                                   }

                               }catch (Exception uploadExp) {
                                   log.error("文件列表{}获取错误！！！",dirPath, uploadExp);
                               }
                            }
                            ftp.close();
                        } catch (Exception e) {
                            log.error("上传{}错误！！！",dataFile.getName(), e);
                        }
                    });
            ThreadUtil.safeSleep(30000);
        }
    }



   private void checkDirectory(Ftp ftp, String dirPath) throws IOException {
        boolean cdRet = ftp.getClient().changeWorkingDirectory(dirPath);
        int returnCode = ftp.getClient().getReplyCode();
        log.info("切换目录 {} ,结果：{} 状态码：{}",dirPath,cdRet,returnCode);
        if (returnCode == 550) {
            /* 目录创建 */
            ftp.mkDirs(dirPath);
            log.info("创建目录{}",dirPath);
        }
    }

}
