package com.ht.cloud.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.service.IBFileHistoryService;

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

}
