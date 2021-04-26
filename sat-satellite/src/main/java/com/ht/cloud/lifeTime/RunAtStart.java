package com.ht.cloud.lifeTime;

import com.alibaba.fastjson.JSON;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BCurvePoint;
import com.ht.cloud.entity.BPackage;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BTle;
import com.ht.cloud.service.IBPackageService;
import com.ht.cloud.service.IBTleService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {
    @Autowired
    private IBPackageService packageService;
    @Autowired
    IRedisService redisService;
    @Autowired
    IBTleService tleService;

    @Override
    public void run(ApplicationArguments args) {
        this.cacheTleBySatelliteId();
    }
    /**
     * 缓存所有的两行数
     * key satelliteId
     */
    public void cacheTleBySatelliteId(){
        Map<Long,List<BTle>> listMap = tleService.list().stream().collect(Collectors.groupingBy(BTle::getSatelliteId));
        listMap.forEach((satelliteId,tleList)->{
            Map<String,String> tleMap = new HashMap<>();
           tleList.stream().collect(Collectors.groupingBy(BTle::getId))
                   .forEach((tleId,tles) -> tleMap.put(String.valueOf(tleId),JacksonUtil.toJsonString(tles)));
            redisService.hSetAll(String.format(RedisGlobalConstant.HASH_SMC_SATELLITE_TLE_SATELLITE, satelliteId), tleMap);
        });
    }
}
