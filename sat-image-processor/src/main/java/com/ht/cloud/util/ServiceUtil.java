package com.ht.cloud.util;

import com.ht.cloud.service.*;
import lombok.extern.slf4j.Slf4j;
import org.opencv.core.Core;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description: 用于调用Service与数据缓存
 * @author: JiachengLai
 * @create: 2021-03-19
 **/

@Slf4j
@Component("image-serviceUtil")
public class ServiceUtil {
    /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil instance;

    @Autowired
    public IRedisService redisService;
    
    @Autowired
    public IBStationService stationService;

    @Autowired
    public IDEnumerateService enumerateService;

    @Autowired
    public IBTaskDataService taskDataService;

    @Autowired
    public RocketMQService rocketMQService;

    public String tempPath = "";

    /**
     * 辐射定标参数 KEY-卫星ID+数据源渠道+指定列命
     */
    private Map<String, double[]> radiometricDataMap = new HashMap<>();

    @PostConstruct
    public void init() {
        instance = this;
        initTempPath();
    }

    private void initTempPath() {
        try {
            File tempFile = File.createTempFile("test", ".dat");
            tempPath= tempFile.getParent();
            tempFile.deleteOnExit();
        } catch (Exception e) {
            log.error(e.getMessage(), e);
        }
    }

    public static IRedisService getRedisService() {
        return ServiceUtil.instance.redisService;
    }

    public static Map<String, double[]> getRadiometricDataMap() {
        return ServiceUtil.instance.radiometricDataMap;
    }

    public static IDEnumerateService getEnumerateService() {
        return ServiceUtil.instance.enumerateService;
    }

    public static void loadOpencv() {
        /*打印java.library.path，用于opencv 构建镜像*/
        log.info("library==>>>>>>>>>>{}", System.getProperty("java.library.path"));
        System.loadLibrary(Core.NATIVE_LIBRARY_NAME);
    }


}
