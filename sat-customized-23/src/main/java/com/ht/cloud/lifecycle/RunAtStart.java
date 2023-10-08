package com.ht.cloud.lifecycle;

import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.model.bo.DataTransThreadBO;
import com.ht.cloud.model.entity.BDataTransmissionFrameConfig;
import com.ht.cloud.netty.factory.NettyClientFactory;
import com.ht.cloud.service.IBDataTransmissionFrameConfigService;
import com.ht.cloud.service.IBFileHistoryService;
import com.ht.cloud.service.IDCustomizedEnumerate23Service;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.thread.DataTransThread;
import com.ht.cloud.utils.CacheUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2021-07-14
 **/
@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {
    @Autowired
    private IBFileHistoryService fileHistoryService;

    @Autowired
    private IDCustomizedEnumerate23Service customizedEnumerate23Service;

    @Autowired
    private IRedisService redisService;

    @Autowired
    IBDataTransmissionFrameConfigService dataTransmissionFrameConfigService;

    /**
     * FTP 扫描下载文件
     */
    @Scheduled(cron = "0/30 * * * * ?")
    public void scanFtpFile() {
        fileHistoryService.scanFtpFile();
    }

    /**
     * 历史文件处理
     */
    @Scheduled(cron = "0/30 * * * * ?")
    public void handleFtpFile() {
        fileHistoryService.handleFtpFile();
    }

    @Override
    public void run(ApplicationArguments args) {
        this.cacheSatIdBDataTransmissionFrameConfigsMap();
        CacheUtil.initCache();
        NettyClientFactory.startTcpClient();
        initHandleQueue();
    }

    private void initHandleQueue() {
        Map<Object, Object> handleQueueMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_2CUSTOMIZED23_DATA_PKG_QUEUE);
        if (CollectionUtil.isNotEmpty(handleQueueMap)) {
            handleQueueMap.values().forEach(queueVal -> {
                DataTransThreadBO handleInfo = JacksonUtil.parseObject(queueVal.toString(), DataTransThreadBO.class);
                ServiceUtil.serviceUtil.newSingleThreadPoolMap.get(handleInfo.getSatellite().getId()).execute(new DataTransThread(handleInfo));
            });
        }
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
