package com.ht.cloud.lifecycle;

import com.ht.cloud.service.IRUserSubscribeService;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-07-03
 **/

@Profile("!test")
@Slf4j
@Component
@Order(1)
public class RunAtStart implements ApplicationRunner {
    @Autowired
    private IRUserSubscribeService userParamService;

    @Override
    public void run(ApplicationArguments args) {
        /*对应缓存写入内存*/
        ServiceUtil.util.getParamRulesCache();
        ServiceUtil.util.cacheParamIdBParamMap();
        ServiceUtil.util.getParamRuleEtyCache();
        ServiceUtil.util.getSatelliteIdSatelliteCache();
        this.initUserParamCache();
    }

    /**
     * 缓存用户订阅参数及手机号
     */
    public void initUserParamCache() {
        userParamService.initUserParamCache();
    }
}



