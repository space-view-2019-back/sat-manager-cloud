package com.ht.cloud.controller;

import cn.hutool.core.util.CharsetUtil;
import cn.hutool.extra.ssh.Sftp;
import com.ht.cloud.bo.ChannelDatPushInfo;
import com.ht.cloud.config.SftpMonitor;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.entity.BFtpConfig;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.service.IBFtpConfigService;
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
    private IBFileHistoryService fileHistoryService;


    @Autowired
    private IBFtpConfigService ftpConfigService;

    /**
     *  手动解析文件
     */
    @RequestMapping(value = "/scan")
    public CommonResponse<Object> scan(@RequestParam("path") String path,@RequestParam("satelliteId") Long satelliteId) {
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

        log.info("{} 推送至数传文件缓存FTP，等待解析完成", pathSatellite.getCnName());
        BFtpConfig ftpConfig = ftpConfigService.lambdaQuery().eq(BFtpConfig::getType, FileTypeEnum.DAT_CACHE_PUSH.getType()).last(SystemGlobalConstant.LAST_ONE).one();
//        String fileDomain = ServiceUtil.serviceUtil.enumerateService.getByLabel("FILE_SER_HOST").getValue();
//        Sftp ftp =  new Sftp(ftpConfig.getHost(), ftpConfig.getPort(), ftpConfig.getFtpUser(), ftpConfig.getFtpPwd(), CharsetUtil.CHARSET_UTF_8);
        String ftpPath = String.format("%s/%s", ftpConfig.getUploadPath() + "/dat", pathSatellite.getEnName());
//        ftp.mkDirs(ftpPath);
        String pushPath = ftpPath + "/" + datFile.getName();
//        ftp.put(datFile.getPath(), pushPath, new SftpMonitor(datFile.length(), datFile.getName()), Sftp.Mode.APPEND);
//        ftp.close();
        String retUrl =  HWOBSUtil.multipartUploadByFileName("qxsj-temp",pushPath,datFile).getObjectUrl();
//        String body = JacksonUtil.toJsonString(new ChannelDatPushInfo(Arrays.asList(String.format("%s%s", fileDomain, pushPath)), pathSatellite.getEnName(), LocalDateTime.now(), pathSatellite.getId()));
        String body = JacksonUtil.toJsonString(new ChannelDatPushInfo(Arrays.asList(retUrl), pathSatellite.getEnName(), LocalDateTime.now(), pathSatellite.getId()));
        log.info("推送数传文件到达通知{} ", body);
        try{
            HttpUtil.requestByGateway(HttpUtil.RequestType.POST_JSON,pathSatellite.getDatNotifyUrl(),body,String.class);
        }catch (Exception e){
            log.info("推送失败",e);
        }
        return CommonResponse.success();
    }
    
    /**
     * 
     *eg: /ftpFile/download?type=data_trans_download&fileName=QX0101_00000001_MY_20211125_134044_00000_0001.txt
     *  FTP下载文件
     */
    @RequestMapping(value = "/download")
    public CommonResponse<Object> download(String type,String fileName) {
        log.info("收到下载文件 {}",fileName);
        FileTypeEnum typeEnum =  FileTypeEnum.getEnum(type);
        if(ObjectUtil.isEmpty(typeEnum)) {
            log.error("下载类型错误 {}",type);
            return CommonResponse.error("下载类型错误");
        }
        fileHistoryService.scanFtpFile(FileTypeEnum.getEnum(type),fileName);
        return CommonResponse.success();
    }
}
