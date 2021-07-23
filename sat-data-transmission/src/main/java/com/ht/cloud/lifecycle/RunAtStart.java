package com.ht.cloud.lifecycle;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BDataTransmissionFrameConfig;
import com.ht.cloud.netty.factory.NettyClientFactory;
import com.ht.cloud.service.IBDataTransmissionFrameConfigService;
import com.ht.cloud.util.ServiceUtil;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-07
 **/


@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {
    @Autowired
    IBDataTransmissionFrameConfigService dataTransmissionFrameConfigService;

    @Override
    public void run(ApplicationArguments args) {
        this.cacheSatIdBDataTransmissionFrameConfigsMap();
        NettyClientFactory.startTcpClient();
    }

    /**
     * key-satelliteId value-dataTransmissionFrameConfigs的Map
     */
    private void cacheSatIdBDataTransmissionFrameConfigsMap() {
        Map<String, String> satIdBDataTransmissionFrameConfigsMap = new HashMap<>();
        this.dataTransmissionFrameConfigService.lambdaQuery()
                .orderByAsc(BDataTransmissionFrameConfig::getSatelliteId, BDataTransmissionFrameConfig::getId)
                .list().stream().collect(Collectors.groupingBy(BDataTransmissionFrameConfig::getSatelliteId))
                .forEach((satId, bDataTransmissionFrameConfigs) -> {
                    satIdBDataTransmissionFrameConfigsMap.put(String.valueOf(satId), JacksonUtil.toJsonString(bDataTransmissionFrameConfigs));
                });
        ServiceUtil.serviceUtil.redisService.hSetAll(RedisGlobalConstant.HASH_SMC_DATATRANSMISSION_BDATATRANSMISSIONFRAMECONFIG, satIdBDataTransmissionFrameConfigsMap);
    }
}
