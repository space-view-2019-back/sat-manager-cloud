package com.ht.cloud.utils;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

import javax.annotation.PostConstruct;

import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.ht.cloud.service.IBFrameDataService;
import com.ht.cloud.service.IBTelemetryFormatService;
import com.ht.cloud.service.IRedisService;

/**
 * @program: sat-manager-cloud
 * @description: 用于调用Service与数据缓存
 * @author: JiachengLai
 * @create: 2021-03-19
 **/

@Component
public class ServiceUtil {
    /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil serviceUtil;

    @Autowired
    public IBTelemetryFormatService telemetryFormatService;

    @Autowired
    public IBFrameDataService frameDataService;

    @Autowired
    public IRedisService redisService;

    @Autowired
    public RocketMQTemplate rocketMQTemplate;
    
    @Value("${out-log-path}")
    private String outLogPath;

    @PostConstruct
    public void init() {
        serviceUtil = this;
    }
    
    public synchronized boolean pushLog(String fileName,String sendData) {
        try {
            File file = new File(outLogPath);
            if(!file.exists()) {
                file.mkdirs();
            }
            BufferedWriter output = new BufferedWriter(new FileWriter(outLogPath.concat("/").concat(fileName), true));
            output.write(sendData);
            output.write("\r\n");// 换行
            output.flush();
            output.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
        return true;
   }
}
