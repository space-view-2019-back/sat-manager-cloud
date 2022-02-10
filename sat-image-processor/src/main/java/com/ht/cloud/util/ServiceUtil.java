package com.ht.cloud.util;

import javax.annotation.PostConstruct;

import org.opencv.core.Core;
import org.springframework.beans.factory.annotation.Autowired;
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
        /*打印java.library.path，用于opencv 构建镜像*/
        log.info("library==>>>>>>>>>>{}",System.getProperty("java.library.path"));
        System.loadLibrary(Core.NATIVE_LIBRARY_NAME);
    }
}
