package com.ht.cloud.lifecycle;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ht.cloud.service.IBFileHistoryService;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2021-07-14
 **/

@Component
public class RunAtStart implements ApplicationRunner {
    @Autowired
    private IBFileHistoryService fileHistoryService;

    /**
     * FTP 扫描下载文件
     */
    @Scheduled(cron = "0/30 * * * * ?")
    public void scanFtpFile() {
        fileHistoryService.scanFtpFile();
    }

    /**
     * 历史文件处理
     */
    @Scheduled(cron = "0/30 * * * * ?")
    public void handleFtpFile() {
        fileHistoryService.handleFtpFile();
    }

    @Override
    public void run(ApplicationArguments args) {

    }

}
