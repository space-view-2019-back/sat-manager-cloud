package com.ht.cloud.controller;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.CharsetUtil;
import cn.hutool.extra.ssh.Sftp;
import com.ht.cloud.bo.ChannelDatPushInfo;
import com.ht.cloud.bo.DataTransThreadBO;
import com.ht.cloud.config.SftpMonitor;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.entity.BFileHistory;
import com.ht.cloud.entity.BFtpConfig;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.service.IBFtpConfigService;
import com.ht.cloud.thread.DataTransThread;
import com.ht.cloud.utils.HWOBSUtil;
import com.ht.cloud.utils.HttpUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.enums.FileTypeEnum;
import com.ht.cloud.service.IBFileHistoryService;

import cn.hutool.core.util.ObjectUtil;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-07-20
 **/

@Slf4j
@RestController
@RequestMapping("/ftpFile")
public class FtpFileController {

    @Autowired
    private DataTransmissionController dataTransmissionController;


    @Autowired
    private IBFtpConfigService ftpConfigService;

    /**
     *  手动解析文件
     */
    @RequestMapping(value = "/scan")
    public CommonResponse<Object> scan(@RequestParam("path") String path,@RequestParam("satelliteId") Long satelliteId,boolean onlyHandleAis) {
        log.info("{} 接口通知推送 {} ",satelliteId,path);
        Map<Long, BSatellite> satelliteMap = ServiceUtil.serviceUtil.enumerateService.getSatelliteMap();
        BSatellite pathSatellite    = satelliteMap.get(satelliteId);

        if(ObjectUtil.isNull(pathSatellite)){
            log.error(String.format("卫星ID%s不接受处理!", satelliteId));
            return CommonResponse.error(String.format("卫星ID%s不接受处理!", satelliteId));
        }
        File datFile = new File(path);
        if(!datFile.exists()
                || !path.contains(pathSatellite.getEnName())){
            log.error("{} 文件不存在。。。{}",pathSatellite.getEnName(),path);
            return CommonResponse.error("文件不存在！！！");
        }
        BFtpConfig ftpConfig = ftpConfigService.lambdaQuery().eq(BFtpConfig::getName, "寰宇数传文件下载").last(SystemGlobalConstant.LAST_ONE).one();
        String copyPath = ftpConfig.getDownloadPath()+File.separator+datFile.getName();
//        log.info("{} 复制至 {}",path,copyPath);
//        FileUtil.copy(datFile, new File(copyPath), true);
        log.info("处理数传文件#{}添加至队列",copyPath);
        try {
//            dataTransmissionController.handleDataTransmissionFile(satelliteId, null, copyPath);
            ServiceUtil.serviceUtil.getNewSingleThreadPoolMap().get(pathSatellite.getId()).execute(
                    new DataTransThread(DataTransThreadBO.builder().srcPath(path)
                            .copyPath(copyPath)
                            .satellite(pathSatellite)
                            .onlyHandleAis(onlyHandleAis)
                            .ftpConfig(ftpConfig).build()));
        }catch (Exception e) {
            //处理失败...
            log.error("处理数传文件出错", e);
        }
        return CommonResponse.success();
    }

}
