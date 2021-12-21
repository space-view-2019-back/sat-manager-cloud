package com.ht.cloud.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.enums.FileTypeEnum;
import com.ht.cloud.service.IBFileHistoryService;

import cn.hutool.core.util.ObjectUtil;
import lombok.extern.slf4j.Slf4j;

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

    /**
     *  扫描FTP待下载文件
     */
    @RequestMapping(value = "/scan")
    public CommonResponse<Object> scanFtpFile() {
        log.info("接口通知扫描FTP");
        fileHistoryService.scanFtpFile();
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
