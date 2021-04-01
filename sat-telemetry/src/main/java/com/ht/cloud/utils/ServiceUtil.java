package com.ht.cloud.utils;

import com.ht.cloud.service.IBFrameDataService;
import com.ht.cloud.service.IBTelemetryFormatService;
import com.ht.cloud.service.IRedisService;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;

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

    @PostConstruct
    public void init() {
        serviceUtil = this;
    }
}
