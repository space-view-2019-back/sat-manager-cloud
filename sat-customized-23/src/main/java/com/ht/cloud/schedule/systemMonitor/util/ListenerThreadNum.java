package com.ht.cloud.schedule.systemMonitor.util;


import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;

/**
 * @ClassName ListenerMemory
 * @Description 监视维护系统-监控服务器硬盘各项状态 详情见监视维护分系统_实施方案v0.1（32页）
 * @Author cq
 * @Date 2020年12月11日15:00:43
 * @Version 1.0
 */
@Slf4j
public class ListenerThreadNum {
    public static Integer get() {
        //本地
        String path = ServiceUtil.serviceUtil.customizedEnumerate23Service.getValue("SystemMonitorThreadNumFilePath");
        ListenerThreadNum LR = new ListenerThreadNum();
        return LR.listenerThreadNum(path);
    }

    public Integer listenerThreadNum(String raidInfoPath) {
        return getRaidMap(raidInfoPath);
    }

    public Integer getRaidMap(String raidInfoPath) {
        FileReader fr = null;
        BufferedReader br = null;

        try {
            fr = new FileReader(raidInfoPath);
            br = new BufferedReader(fr);
            String line;
            if ((line = br.readLine()) != null) {
                return Integer.parseInt(line);
            }
        } catch (FileNotFoundException e) {
            log.info("threadNum.txt文件不存在");
            e.printStackTrace();
        } catch (IOException e) {
            log.info("threadNum.txt发生错误");
            e.printStackTrace();
        } finally {
            try {
                br.close();
                fr.close();
            } catch (IOException e) {
                log.info("threadNum.txt被占用，无法关闭文件流");
                e.printStackTrace();
            }
        }
        return -1;
    }
}
