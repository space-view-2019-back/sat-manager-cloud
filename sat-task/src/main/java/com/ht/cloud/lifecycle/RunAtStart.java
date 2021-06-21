package com.ht.cloud.lifecycle;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.service.IBProviderService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IQuartzService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;

import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-07-03
 **/

@Profile("!test")
@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {

    @Autowired
    private IQuartzService taskService;
    
    @Autowired
    private IRedisService redisService;
    
    @Autowired
    private IBProviderService providerService;
    
    @Autowired
    private IBStationService stationService;

    @Override
    public void run(ApplicationArguments args) {
//        this.runQuartzTask();
        initStationProvider();
    }
    
    
    private void initStationProvider() {
        Map<Long,BProvider> proMap =  providerService.lambdaQuery().list().stream().collect(Collectors.toMap(BProvider::getId, e -> e));
        Map<String,String> staProMap = new HashMap<>();
        stationService.lambdaQuery().list().stream().forEach(station->{
            if(null != station.getProviderId()) {
                staProMap.put(station.getId().toString(),JacksonUtil.toJsonString(proMap.get(station.getProviderId()))); 
            }
        });
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_TASK_STATION_PROVIDER, staProMap);
    }
    

    /**
     * 启动定时任务
     */
    private void runQuartzTask() {
        taskService.timingTask();
        log.info("=============Quartz Task Start Success!===============");
    }
}
