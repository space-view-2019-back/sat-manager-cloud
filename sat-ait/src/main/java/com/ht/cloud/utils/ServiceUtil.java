package com.ht.cloud.utils;

import com.ht.cloud.service.IRedisService;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.File;

/**
 * @program: sat-manager-cloud
 * @description: 用于调用Service与数据缓存
 * @author: JiachengLai
 * @create: 2021-03-19
 **/

@Slf4j
@Getter
@Component
public class ServiceUtil {

    /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil instance;

    @Autowired
    public IRedisService redisService;

    public String tempPath = "";

    @PostConstruct
    public void init() {
        instance = this;
        initTempPath();
    }

    private void initTempPath() {
        try {
            File tempFile = File.createTempFile("test", ".dat");
            tempPath= tempFile.getParent()+File.separator;
            tempFile.deleteOnExit();
        }catch (Exception e) {
            log.error(e.getMessage(),e);
        }
    }

}
