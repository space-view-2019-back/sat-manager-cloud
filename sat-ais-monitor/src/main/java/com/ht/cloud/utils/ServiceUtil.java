package com.ht.cloud.utils;

import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.config.ForwardConfig;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.controller.AisDataController;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.ais.AisHandleInfo;
import com.ht.cloud.model.dto.PushObsAisDto;
import com.ht.cloud.model.enums.AisSourceEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.service.feign.SatAisHandleService;
import com.ht.cloud.tcp.CxwNettyClient;
import com.ht.cloud.thread.AisDataHandleThread;
import com.ht.cloud.thread.AisReceiveMonitoryThread;
import com.ht.cloud.udp.UdpClient;
import com.obs.services.model.ObsObject;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Slf4j
@Getter
@Component
public class ServiceUtil {

    /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil instance;
    private static UdpClient UDP_CLIENT;
    @Autowired
    public IRedisService redisService;
    @Autowired
    public IBSatelliteService satelliteService;
    @Autowired
    public IBAisHistoryService aisHistoryService;
    @Autowired
    public IRAisPushHistoryService aisPushHistoryService;
    @Autowired
    public IBFtpConfigService ftpConfigService;
    public String tempPath = "";
    //卫星AIS处理线程池集合
    public Map<String, ExecutorService> newSingleThreadPoolMap = new HashMap<>();
    /* 船讯网推送线程池 */
    public ExecutorService newSingleThreadPool = Executors.newSingleThreadExecutor();
    @Autowired
    private ForwardConfig forwardConfig;
    @Autowired
    private RocketMQService rocketMQService;
    @Autowired
    private SatAisHandleService satAisHandleService;
    @Autowired
    private AisDataController aisDataController;
    @Setter
    private CxwNettyClient cxwNettyClient;

    public static UdpClient getUdpClient() {
        return UDP_CLIENT;
    }

    public static void setUdpClient(UdpClient udpClient) {
        UDP_CLIENT = udpClient;
    }

    @PostConstruct
    public void init() {
        instance = this;
        initTempPath();
        initAisThreadMap();
//        initUdpClient();
        initTcpClient();
        aisPushHistoryService.pushExceptionData();
        CachedThreadPoolSingleton.getInstance().execute(new AisReceiveMonitoryThread());
        initHandleQueue();
//        initTestData();
    }

    private void initTestData() {
        List<ObsObject> obsObjList = HWOBSUtil.listObjects("qxsj-plat-ais", "dfh-ais", true);
        obsObjList.forEach(obsObject -> {
            PushObsAisDto pushObsAisDto = new PushObsAisDto(obsObject.getObjectKey(), AisSourceEnum.TM_DATA);
            aisDataController.pushByObs(pushObsAisDto);
        });
    }

    private void initTcpClient() {
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            new CxwNettyClient(forwardConfig.getTcpConfig()).connect();
        });
    }

    private void initUdpClient() {
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            new UdpClient(forwardConfig.getTcpConfig()).start();
        });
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

    private void initAisThreadMap() {
        satelliteService.getAisSatelliteList().forEach(item -> {
            log.info("初始化【{}】AIS处理线程池", item.getCnName());
            newSingleThreadPoolMap.put(item.getEnName(), Executors.newSingleThreadExecutor());
        });
    }


//    @Scheduled(cron = "0 */5 * * * ?")
//    public void expPushHandle() {
//        aisPushHistoryService.lambdaQuery().eq(RAisPushHistory::getExpHandle,Boolean.TRUE).list().forEach(item->{
//            log.info("定时续推处理");
//        });
//    }

    private void initHandleQueue() {
        log.error("初始化【未处理】的ais数据");
        Map<Object, Object> handleQueueMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMS_AIS_MONITOR_AIS_PUSH_QUEUE);
        if (CollectionUtil.isNotEmpty(handleQueueMap)) {
            handleQueueMap.values().forEach(queueVal -> {
                AisHandleInfo handleInfo = JacksonUtil.parseObject(queueVal.toString(), AisHandleInfo.class);
                ServiceUtil.instance.getNewSingleThreadPoolMap().get(handleInfo.getAisExtractConfig().getSatEnName()).execute(new AisDataHandleThread(handleInfo));
            });
        }
    }

    @Scheduled(cron = "0 0 */8 * * ?")
    public void runReceiveMonitoryThread() {
        CachedThreadPoolSingleton.getInstance().execute(new AisReceiveMonitoryThread());
    }

}
