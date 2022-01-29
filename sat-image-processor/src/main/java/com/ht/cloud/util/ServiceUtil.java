package com.ht.cloud.util;

import java.io.File;
import java.io.InputStream;

import javax.annotation.PostConstruct;

import org.apache.commons.io.FileUtils;
import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;
import org.opencv.core.Core;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.RocketMQService;

import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat-manager-cloud
 * @description: 用于调用Service与数据缓存
 * @author: JiachengLai
 * @create: 2021-03-19
 **/

@Slf4j
@Component
public class ServiceUtil {
    /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil util;

    @Autowired
    public IRedisService redisService;

    @Autowired
    public IDEnumerateService enumerateService;
    
    @Autowired
    public RocketMQService rocketMQService;
    
    public static String DLL_PATH = "";

    @PostConstruct
    public void init() {
        util = this;
    }

    public static IRedisService getRedisService() {
        return ServiceUtil.util.redisService;
    }

    public static IDEnumerateService getEnumerateService() {
        return ServiceUtil.util.enumerateService;
    }
    
    public static void loadOpencv() {
        if(StringUtils.isEmpty(DLL_PATH)) {
            ClassPathResource classPathResource = new ClassPathResource("opencv/x64/opencv_java453.dll");
            InputStream inputStream = null;
            try {
                inputStream = classPathResource.getInputStream();
                File somethingFile = File.createTempFile("tmp", ".dll");
                FileUtils.copyInputStreamToFile(inputStream, somethingFile);
                DLL_PATH = somethingFile.getAbsolutePath();
                log.info("临时文件生成》》》》》{}",DLL_PATH);
            } catch (Exception e) {
                 log.error(e.getMessage(),e);
            }finally {
                if(null != inputStream) {
                    IOUtils.closeQuietly(inputStream);
                }
            }
        }
        System.load(DLL_PATH);
        log.info("opencv version:{}",Core.getVersionString());
    }
}
