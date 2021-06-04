package com.ht.cloud.utils;


import com.ht.cloud.service.RocketMQService;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.IBParamService;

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
    public static ServiceUtil util;


    @Autowired
    public RocketMQTemplate rocketMQTemplate;

    @Autowired
    public IBParamService paramService;

    @Autowired
    public IBParamDataService paramDataService;

    @PostConstruct
    public void init() {
        util = this;
    }
    @Autowired
    public RocketMQService rocketMQService;


}
