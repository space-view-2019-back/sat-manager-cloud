package com.ht.cloud.thread;

import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.tcp.NettyTcpServer;
import com.ht.cloud.util.CacheUtil;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.concurrent.CopyOnWriteArrayList;


@Slf4j
public class LogThread extends Thread {


    private long updateTime;

    private String logPath;

    public LogThread(String logPath) {
        super();
        this.logPath = logPath + File.separator + String.format("udp_log_%s.txt",LocalDateTimeUtil.format(LocalDateTime.now(), DatePattern.CHINESE_DATE_TIME_PATTERN));
        log.info("创建日志 {} ",this.logPath);
        FileUtil.newFile(logPath);
    }

    @Override
    public void run() {
            int splitMillis = 60*5*1000;
            /* 超过300秒，分割文件 */
            while(System.currentTimeMillis() - updateTime < splitMillis){
                ThreadUtil.safeSleep(500);
            }
            log.info("完成日志分割 {} ",logPath);
            CacheUtil.getLogThreadMap().clear();
    }

    public  void putLog(String packData){
        updateTime = System.currentTimeMillis();
        FileUtil.appendUtf8Lines(Arrays.asList(packData), logPath);
    }

}
