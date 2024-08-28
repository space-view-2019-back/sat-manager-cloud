package com.ht.cloud.utils;

import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.model.bo.ais.AisHandleInfo;
import com.ht.cloud.model.entity.BVoyageData;
import com.ht.cloud.model.entity.BVoyageGpsData;
import com.ht.cloud.model.entity.BVoyagePointData;
import com.ht.cloud.service.*;
import com.ht.cloud.thread.AisDataParseThread;
import com.ht.cloud.thread.VoyageDataThread;
import com.ht.cloud.thread.VoyagePointDataThread;
import dk.tbsalling.aismessages.ais.messages.types.AISMessageType;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Slf4j
@Getter
@Component
public class ServiceUtil {

    /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil instance;

    @Autowired
    public IRedisService redisService;

    @Autowired
    public IBVoyageDataService voyageDataService;

    @Autowired
    public IBAisTotalService aisTotalService;

    @Autowired
    public IBVoyagePointDataService voyagePointDataService;

    @Autowired
    public IBVoyageGpsDataService voyageGpsDataService;

    @Autowired
    public IRAisPushHistoryService aisPushHistoryService;

    public String tempPath = "";

    /* 单线程池 */
    public ExecutorService newSingleThreadPool = Executors.newSingleThreadExecutor();

    private ConcurrentHashMap<String, BVoyageGpsData> cacheGpsDataMap = new ConcurrentHashMap<>();

    private ConcurrentHashMap<String, BVoyageData> cacheVoyageDataMap = new ConcurrentHashMap<>();

    private VoyageDataThread voyageDataThread;

    private VoyagePointDataThread voyagePointDataThread;

    @PostConstruct
    public void init() {
        instance = this;
        initTempPath();
        initQxMsgTypeList();
        initPointAndVoyageCache();
        initParseQueue();
        initDataThread();
    }

    private void initQxMsgTypeList() {
        for (AISMessageType messageType : AISMessageType.values()) {
            if (!messageType.equals(AISMessageType.Error)) {
                AisExtractUtil.getQxAisTypeList().add(messageType.getCode());
            }
        }
    }


    private void initDataThread() {

        voyageDataThread = new VoyageDataThread();
        voyageDataThread.start();

        voyagePointDataThread = new VoyagePointDataThread();
        voyagePointDataThread.start();
    }


    private void initTempPath() {
        try {
            File tempFile = File.createTempFile("test", ".dat");
            tempPath = tempFile.getParent() + File.separator;
            tempFile.deleteOnExit();
        } catch (Exception e) {
            log.error(e.getMessage(), e);
        }
    }

    private void initPointAndVoyageCache() {
        List<BVoyageData> voyageDataList = voyageDataService.lambdaQuery().select(BVoyageData::getMmsi, BVoyageData::getTimestamp).list();
        log.info("初始化【船只信息】缓存 {} 条", voyageDataList.size());
        voyageDataList.forEach(data -> {
            cacheVoyageDataMap.put(data.getMmsi(), data);
        });
        List<BVoyagePointData> pointDataList = voyagePointDataService.lambdaQuery().select(BVoyagePointData::getMmsi, BVoyagePointData::getUpdateTime).list();
        log.info("初始化【船只POT】缓存 {} 条", pointDataList.size());
        pointDataList.forEach(data -> {
            cacheGpsDataMap.put(data.getMmsi(), data.transCacheGps());
        });
    }

    private void initParseQueue() {
        log.error("初始化【待解析】的ais数据");
        Map<Object, Object> handleQueueMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMS_AIS_HANDLE_AIS_PARSE_QUEUE);
        if (CollectionUtil.isNotEmpty(handleQueueMap)) {
            handleQueueMap.values().forEach(queueVal -> {
                AisHandleInfo handleInfo = JacksonUtil.parseObject(queueVal.toString(), AisHandleInfo.class);
                newSingleThreadPool.execute(new AisDataParseThread(handleInfo));
            });
        }
    }

}
