package com.ht.cloud.rocketmq;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.stream.CollectorUtil;
import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.CheckSubscribe;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.bo.HealthCheckMessageBO;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.SaveDataSource;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.factory.CheckThreadFactory;
import com.ht.cloud.factory.IOBoundThreadPoolSingleton;
import com.ht.cloud.service.*;
import com.ht.cloud.service.feign.SatBasicFeignService;
import com.ht.cloud.utils.*;
import com.ht.cloud.vo.HealthCheckDetail;
import com.ht.cloud.vo.HealthCheckResult;
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerOrderly;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description: BParamData健康判读数据消费类
 * @author: JiachengLai
 * @create: 2021-03-31
 **/
@Slf4j
@Component
@Order(2)
public class ParamDataHealthMsgConsumer implements ApplicationRunner {
    @Autowired
    IBSatelliteService satelliteService;

    @Autowired
    private RocketMQProperties properties;

    @Autowired
    private IBParamRuleService paramRuleService;

    @Autowired
    private IRUserMessageService userMessageService;

    @Autowired
    private IRUserSubscribeMessageService userSubscribeMessageService;

    @Autowired
    private RocketMQService rocketMQService;

    @Autowired
    private IRedisService redisService;

    @Autowired
    private SatBasicFeignService satBasicFeignService;

    @Override
    public void run(ApplicationArguments args) {
        satelliteService.lambdaQuery()
                .eq(BSatellite::getStatus, true)
                .list()
                .forEach(satellite -> {
                    CachedThreadPoolSingleton.getInstance().execute(() -> {
                        try {
                            this.startConsumer(satellite);
                            log.info(String.format("[%s]星健康判读消费器启动成功！", satellite.getCnName()));
                        } catch (Exception e) {
                            log.error(String.format("[%s]星健康判读消费器启动失败！", satellite.getCnName()), e);
                        }
                    });
                });
    }

    /***
     * rocketMq健康判读消费类
     */
    public void startConsumer(BSatellite satellite) throws Exception {
        String satelliteId = satellite.getId().toString();
        DefaultMQPushConsumer consumer = new DefaultMQPushConsumer(RocketMQGlobalConstant.CONSUMER_PARAM_DATA_HEALTH_MSG_GROUP.concat(satelliteId));
        consumer.setNamesrvAddr(properties.getNameServer());
        consumer.setPullBatchSize(1024); // consumer去broker中拉取的消费条数，[1,1024]
        consumer.setConsumeMessageBatchMaxSize(1); // 批量消费消息最大条数，[1,1024],默认1
        consumer.setConsumeThreadMin(1); // 最小消费线程数
        consumer.setConsumeThreadMax(1); // 最大消费线程数
        consumer.setConsumeConcurrentlyMaxSpan(5000); // 单队列并行消费允许的最大跨度
        consumer.setPullThresholdForTopic(3000); // 拉消息本地队列缓存消息最大数
        consumer.subscribe(RocketMQGlobalConstant.TOPIC_PARAM_DATA_HEALTH_MSG.concat(satelliteId), "*");
        consumer.setMessageListener((MessageListenerOrderly) (msgs, consumeConcurrentlyContext) -> {
            ConsumeOrderlyStatus status;
            try {
                status = this.consume(msgs);
            } catch (Exception e) {
                status = ConsumeOrderlyStatus.SUCCESS;
                log.error(String.format("[%s]星健康判读消息消费失败！", satellite.getCnName()), e);
            }
            return status;
        });
        consumer.start();
    }

    /**
     * 消息消费
     */
    public ConsumeOrderlyStatus consume(List<MessageExt> msgs) throws Exception {
        if (CollectionUtil.isEmpty(msgs)) {
            return ConsumeOrderlyStatus.SUCCESS;
        }

        /* 从mq中获取FrameMessageBO */
        HealthCheckMessageBO healthCheckMessageBO;
        try {
            String message = new String(msgs.get(0).getBody());
            healthCheckMessageBO = JacksonUtil.parseObject(message, HealthCheckMessageBO.class);
        } catch (Exception e) {
            throw new RuntimeException("参数健康判读消息体反序列化失败！");
        }

        if (ObjectUtil.isNull(healthCheckMessageBO)) {
            return ConsumeOrderlyStatus.SUCCESS;
        }

        /* 处理消息体 */
        this.handleMessage(healthCheckMessageBO);

        return ConsumeOrderlyStatus.SUCCESS;
    }

    /**
     * 健康判读
     *
     * @param healthCheckMessage 遥测数据MQ信息对象体
     */
    public void handleMessage(HealthCheckMessageBO healthCheckMessage) throws Exception {
        TimeInterval timeInterval = new TimeInterval();
        timeInterval.start("0");

        /* 实时遥测健康判读 */
        timeInterval.start("1");
        this.handleParamDataList(healthCheckMessage);
        log.info("实时遥测消费耗时{}ms", timeInterval.intervalMs("1"));

        /* 延时遥测健康判读 */
        timeInterval.start("2");
        handleDelayedParamDataList(healthCheckMessage);
        log.info("延时遥测消费耗时{}ms", timeInterval.intervalMs("2"));

        /* 处理遥测帧入库 */
        BFrameData frameData = healthCheckMessage.getFrameData();
        if (ObjectUtil.isNull(frameData)) {
            return;
        }
        List<BPackageData> packageDataList = healthCheckMessage.getPackageDataList();
        if (CollectionUtil.isNotEmpty(packageDataList)) {
            // 判断实遥参数是否被校时，若被校时则遥测帧使用校时时间
            LocalDateTime correctedSatelliteTime = packageDataList.get(0).getCorrectedSatelliteTime();
            if (ObjectUtil.isNotNull(correctedSatelliteTime)) {
                frameData.setSatelliteTime(correctedSatelliteTime);
            }
        }
        this.saveFrameDataToTD(frameData);
        log.info("消息消费耗时{}ms", timeInterval.intervalMs("0"));
        log.info("==================================================");
    }

    /**
     * 处理实时遥测参数及包
     */
    private void handleParamDataList(HealthCheckMessageBO healthCheckMessage) throws Exception {
        TimeInterval timeInterval = new TimeInterval();
        List<BPackageData> packageDataList = healthCheckMessage.getPackageDataList();
        if (CollectionUtil.isEmpty(packageDataList)) {
            return;
        }

        /* 获取当前帧的卫星 */
        Long satelliteId = healthCheckMessage.getSatelliteId();

        BSatellite satellite = ServiceUtil.getCustomRedisService().getSatellite(satelliteId);

        /* 获取当前帧卫星实时遥测允许的星时偏移量 */
        Integer timeOffsetRange = satellite.getRealTimeOffsetRange();
        /* 获取当前帧的插入时间与星时，根据其差值判断卫星星时是否复位，来进行星时校准 */
        LocalDateTime realTimeSatelliteTime = healthCheckMessage.getSatelliteTime();
        LocalDateTime frameInsertTime = healthCheckMessage.getFrameInsertTime();
        long timeDuration = Duration.between(realTimeSatelliteTime, frameInsertTime).getSeconds();

        /* 生成数据存储Collection */
        List<String> paramDataListToPG = Collections.synchronizedList(new LinkedList<>());// 入库PG的遥测参数
        List<String> paramDataListToTD = Collections.synchronizedList(new LinkedList<>());// 入库TD的遥测参数
        Map<String, String> paramDataMapToRedis = new ConcurrentHashMap<>(); // 批量放入redis的历史数据
        List<WebSocketMessage> paramDataListToPush = Collections.synchronizedList(new ArrayList<>()); // 推送到页面的实时遥测参数
        List<RUserMessage> userMessageListToSave = Collections.synchronizedList(new ArrayList<>()); // 需入库的用户消息
        List<SServiceLog> serviceLogListToPush = Collections.synchronizedList(new ArrayList<>()); // 推送日志到MQ

        /* 解析配置获取 */
        TelemetryParseConfig parseConfig = healthCheckMessage.getParseConfig();
        List<BParamData> paramDataList = new ArrayList<>();
        healthCheckMessage.getPackageDataList().forEach(packageData->{
            if(CollectionUtil.isNotEmpty(packageData.getParamDataList())){
                paramDataList.addAll(packageData.getParamDataList());
                packageData.setParamDataList(Collections.emptyList());
            }
        });
        /* 将Redis中现有值存起来，并将新进值放入Redis */
        if (parseConfig.getHealthCheck()) {
            // 存入现有值为之前值
            timeInterval.start("1");
            List<Object> paramIds = new ArrayList<>(paramDataList.stream().map(e -> e.getParamId().toString()).collect(Collectors.toList()));
            if(CollectionUtil.isNotEmpty(paramIds)){
                List<Object> preParamDataJsonList = redisService.hGetBatch(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramIds);
                Map<String, Object> preParamIdParamDataJsonMapMap = new HashMap<>();
                preParamDataJsonList.forEach(paramDataJson -> {
                    if (ObjectUtil.isNotNull(paramDataJson)) {
                        BParamData paramData = JacksonUtil.parseObject(paramDataJson, BParamData.class);
                        preParamIdParamDataJsonMapMap.put(paramData.getParamId().toString(), paramDataJson);
                    }
                });
                redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID_PRE, preParamIdParamDataJsonMapMap);
                log.info("将Redis中当前值存入RedisPre耗时{}ms", timeInterval.intervalMs("1"));
                // 转换当前值
                timeInterval.start("2");
                Map<String, String> paramIdParamDataJsonMap = TelemetryUtil.convertParamDataRedisMap(paramDataList);
                log.info("实时遥测参数转换Redis存储格式耗时{}ms", timeInterval.intervalMs("2"));
                // 存入当前值到Redis
                timeInterval.start("3");
                redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramIdParamDataJsonMap);
                log.info("将当前值存储RedisCurrent耗时{}ms", timeInterval.intervalMs("3"));
            }
        }
        /* 获取首包 */
        BPackageData packageData = healthCheckMessage.getPackageDataList().get(0);
        /* 星时校准 */
        if (parseConfig.getCorrectSatelliteTime()) {
            boolean changeSatelliteTime = this.correctSatelliteTime(packageData, timeDuration, timeOffsetRange);
            /* 星时改变，全部入PG */
            if(changeSatelliteTime){
                paramDataList.forEach(paramData -> {
                    paramData.setSaveDataSource(packageData.getSaveDataSource());
                    paramData.setCorrectedSatelliteTime(packageData.getCorrectedSatelliteTime());
                });
                savePackageDataToPG(healthCheckMessage.getPackageDataList());
            }else{
                savePackageDataToTD(healthCheckMessage.getPackageDataList());
            }
        }else{
            savePackageDataToTD(healthCheckMessage.getPackageDataList());
        }
        if(CollectionUtil.isEmpty(paramDataList)){
            return;
        }
        /* 数据处理 */
        int paramDataSize = paramDataList.size();
        CountDownLatch countDownLatch = new CountDownLatch(paramDataSize);
        for (final BParamData paramData : paramDataList) {
            IOBoundThreadPoolSingleton.getInstance().execute(() -> {
                try {
                    /* 获取参数信息 */
                    Long paramId = paramData.getParamId();
                    BParam param = ServiceUtil.getBParam(paramId);
                    String paramIdStr = paramId.toString();

                    /* 触发判读订阅 */
                    Set<Object> subscribeIdSet = redisService.sMembers(String.format(RedisGlobalConstant.SET_SMC_HEALTHMONITOR_CHECKPARAM_SUBSCRIBEID, paramId));
                    if (CollectionUtil.isNotEmpty(subscribeIdSet)) {
                        this.triggerCheckSubscribe(param, subscribeIdSet);
                    }

                    /* 不需要判读直接推WebSocket与持久化，无需将当前值缓存到redis，因为一开始已经缓存过了 */
                    Object paramRulesJson = ServiceUtil.util.getParamRulesCache().get(paramIdStr);
                    if (!parseConfig.getHealthCheck() || ObjectUtil.isNull(paramRulesJson)) {
                        String paramDataJson = JacksonUtil.toJsonString(paramData);

                        /* 记录到持久化List */
                        SaveDataSource saveDataSource = paramData.getSaveDataSource();
                        if (SaveDataSource.TD_ENGINE.equals(saveDataSource)) {
                            paramDataListToTD.add(paramDataJson);
                        } else if (SaveDataSource.POSTGRE_SQL.equals(saveDataSource)) {
                            paramDataListToPG.add(paramDataJson);
                        }
                        /* 记录推送到websocket的信息 */
                        if (parseConfig.getPushByWebsocket()) {
                            paramDataListToPush.add(new WebSocketMessage(WebSocketPushEnum.PARAM, paramIdStr, paramDataJson));
                        }
                        return;
                    }

                    /* 健康状态判读 */
                    List<BParamRule> paramRules = JacksonUtil.parseObject(paramRulesJson.toString(),
                            new TypeReference<List<BParamRule>>() {
                            });// 参数对应的规则
                    HealthCheckResult checkResult = paramRuleService.healthCheck(false, satelliteId, param, paramData, paramRules);

                    BParamData checkedParamData = checkResult.getParamData();
                    String checkedParamDataJson = JacksonUtil.toJsonString(checkedParamData);

                    /* 持久化对象 */
                    SaveDataSource saveDataSource = paramData.getSaveDataSource();
                    if (SaveDataSource.TD_ENGINE.equals(saveDataSource)) {
                        paramDataListToTD.add(checkedParamDataJson);
                    } else if (SaveDataSource.POSTGRE_SQL.equals(saveDataSource)) {
                        paramDataListToPG.add(checkedParamDataJson);
                    }

                    /* 持久化判读后数据到redis */
                    paramDataMapToRedis.put(paramIdStr, checkedParamDataJson);

                    /* 推送消息到WebSocket */
                    if (parseConfig.getPushByWebsocket()) {
                        paramDataListToPush.add(new WebSocketMessage(WebSocketPushEnum.PARAM, paramIdStr, checkedParamDataJson));
                    }

                    /* 参数无异常直接返回 */
                    List<HealthCheckDetail> checkDetails = checkResult.getCheckDtlList();
                    if (checkDetails.isEmpty()) {
                        return;
                    }

                    /* 记录参数报警日志 */
                    serviceLogListToPush.add(ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.PARAM_CHECK_ERROR,
                            JacksonUtil.toJsonString(checkResult), paramId, satelliteId));

                    /* 需要推送钉钉和用户消息,则生成对应的消息 */
                    for (HealthCheckDetail checkDtl : checkDetails) {
                        if (ObjectUtil.isNotEmpty(checkDtl.getParamRule())) {
                            Long paramRuleId = checkDtl.getParamRule().getId();
                            Object historyValue = this.redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_HISTORY_ERROR, paramRuleId.toString());
                            String currentRawValue = checkDtl.getParamData().getRawValue();
                            if (historyValue == null || !currentRawValue.equals(historyValue.toString())) {
                                /* 若不存在历史报错值 或 当前参数源码值不等于历史报错值，则报错 */
                                String errorFmt = "判断[%s]错误";
                                userMessageListToSave.add(new RUserMessage(2, String.format(errorFmt, checkDtl.getErrorEnum().getDescription()), checkDtl.getMessage(), paramId, satellite, null));
                                this.redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_HISTORY_ERROR, paramRuleId.toString(), currentRawValue, 3600);
                                log.error(checkDtl.getMessage());
                            } else {
                                // log.info("相同报错，已经忽略，---》" + checkDtl.getMessage());
                            }
                        }
                    }
                } catch (Exception e) {
                    log.error(String.format("卫星[%s]实时遥测参数[%s]健康判读异常", satellite.getCnName(), ServiceUtil.getBParam(paramData).getParaCode()), e);
                } finally {
                    countDownLatch.countDown();
                }
            });
        }

        /* 等待多线程执行完毕 */
        countDownLatch.await(600, TimeUnit.SECONDS);
        Long telemetryPlanIdId = healthCheckMessage.getFrameData().getTaskId();
        /* 数据统一处理 */
        this.cacheParamDataList(paramDataMapToRedis);// 缓存历史参数值到Redis
        IOBoundThreadPoolSingleton.getInstance().execute(() -> {
            this.pushParamDataList(paramDataListToPush);// 参数数据推送至MQ转发至前端
            this.saveParamDataToPG(paramDataListToPG); // 缓存待持久化数据到Redis
            this.saveParamDataToTD(paramDataListToTD); // 缓存待持久化数据到Redis
            this.handleUserMessageList(userMessageListToSave,telemetryPlanIdId); // 处理用户消息（推送到钉钉、推送给系统用户）
            this.pushServiceLogList(serviceLogListToPush);// 推送参数报警日志到MQ
        });
    }

    /**
     * 处理延时遥测参数
     */
    private void handleDelayedParamDataList(HealthCheckMessageBO healthCheckMessage) throws Exception {
        List<BPackageData> packageDataList = healthCheckMessage.getDelayedPackageDataList();
        if (CollectionUtil.isEmpty(packageDataList)) {
            return;
        }

        /* 获取当前帧的卫星 */
        Long satelliteId = healthCheckMessage.getSatelliteId();
        BSatellite satellite = ServiceUtil.getCustomRedisService().getSatellite(satelliteId);

        /* 获取实时遥测允许的星时偏移量 */
        Integer realTimeOffsetRange = satellite.getRealTimeOffsetRange();
        /* 获取实遥星时差值 */
        LocalDateTime realtimeSatelliteTime = healthCheckMessage.getSatelliteTime();
        LocalDateTime frameInsertTime = healthCheckMessage.getFrameInsertTime();
        long timeDuration = Duration.between(realtimeSatelliteTime, frameInsertTime).getSeconds();

        /* 获取首包 */
        BPackageData packageData = healthCheckMessage.getDelayedPackageDataList().get(0);

        /* 获取延时遥测允许的星时偏移量 */
        Integer timeOffsetRange = satellite.getDelayOffsetRange();
        /* 获取当前帧的插入时间与星时，根据其差值判断卫星星时是否复位，来进行星时校准 */
        LocalDateTime delayedSatelliteTime = packageData.getSatelliteTime();
        long delayedTimeDuration = Duration.between(delayedSatelliteTime, frameInsertTime).getSeconds();

        /* 生成数据存储Collection */
        List<String> paramDataListToPG = Collections.synchronizedList(new LinkedList<>());// 入库PG的遥测参数
        List<String> paramDataListToTD = Collections.synchronizedList(new LinkedList<>());// 入库TD的遥测参数
        Map<String, String> delayedParamDataMapToRedis = Collections.synchronizedMap(new HashMap<>()); // 批量放入redis的延时历史数据

        /*  解析配置获取  */
        TelemetryParseConfig parseConfig = healthCheckMessage.getParseConfig();
        List<BParamData> delayedParamDataList = new ArrayList<>();
        healthCheckMessage.getDelayedPackageDataList().forEach(pkgData->{
            if(CollectionUtil.isNotEmpty(pkgData.getParamDataList())){
                delayedParamDataList.addAll(pkgData.getParamDataList());
                pkgData.setParamDataList(Collections.emptyList());
            }
        });

        /* 星时校准 */
        if (parseConfig.getCorrectSatelliteTime()) {
            try{
                boolean changeSatelliteTime = this.correctDelayedSatelliteTime(packageData, timeDuration, realTimeOffsetRange, delayedTimeDuration, timeOffsetRange);
                /* 星时改变，全部入PG */
                if(changeSatelliteTime){
                    delayedParamDataList.forEach(paramData -> {
                        paramData.setSaveDataSource(packageData.getSaveDataSource());
                        paramData.setCorrectedSatelliteTime(packageData.getCorrectedSatelliteTime());
                    });
                    healthCheckMessage.getDelayedPackageDataList().forEach(pkgData->{
                        pkgData.setCorrectedSatelliteTime(packageData.getCorrectedSatelliteTime());
                    });
                    savePackageDataToPG(healthCheckMessage.getDelayedPackageDataList());
                }else{
                    savePackageDataToTD(healthCheckMessage.getDelayedPackageDataList());
                }
            } catch (Exception e) {
                // 抛出校时异常数据直接丢弃
                log.error("延时遥测校时异常！", e);
                return;
            }
        }else{
            savePackageDataToTD(healthCheckMessage.getDelayedPackageDataList());
        }
        if(CollectionUtil.isEmpty(delayedParamDataList)){
            return;
        }
        /* 数据处理 */
        for (final BParamData paramData : delayedParamDataList) {
            try {
                /* 获取参数信息 */
                String paramIdStr = paramData.getParamId().toString();
                /* 延遥直接入库与缓存历史值 */
                String paramDataJson = JacksonUtil.toJsonString(paramData);
                SaveDataSource saveDataSource = paramData.getSaveDataSource();
                if (SaveDataSource.TD_ENGINE.equals(saveDataSource)) {
                    paramDataListToTD.add(paramDataJson);
                } else if (SaveDataSource.POSTGRE_SQL.equals(saveDataSource)) {
                    paramDataListToPG.add(paramDataJson);
                }
                delayedParamDataMapToRedis.put(paramIdStr, paramDataJson);
            } catch (Exception e) {
                log.error(String.format("卫星[%s]延时遥测参数[%s]健康判读异常", satellite.getCnName(), ServiceUtil.getBParam(paramData).getParaCode()), e);
            }
        }
        /* 数据统一处理 */
        this.cacheDelayedParamDataList(delayedParamDataMapToRedis);// 缓存延时历史参数值到Redis
        this.saveParamDataToPG(paramDataListToPG); // 缓存待持久化数据到Redis
        this.saveParamDataToTD(paramDataListToTD); // 缓存待持久化数据到Redis
    }

    /**
     * 校准实遥星时
     *
     * 返回 false 星时没有改变
     *     true  星时改变 需要入PG
     */
    public boolean correctSatelliteTime(BPackageData packageData, long timeDuration, long timeOffsetRange) {
        if (Math.abs(timeDuration) >= timeOffsetRange) {
            /* 校准遥测参数星时 */
            LocalDateTime satelliteTime = packageData.getSatelliteTime();
            LocalDateTime correctedSatelliteTime = satelliteTime.plusSeconds(timeDuration);
            packageData.setCorrectedSatelliteTime(correctedSatelliteTime);

            /* 如果数据需要入库，星时校准数据改为入PG数据库 */
            if (!SaveDataSource.NONE.equals(packageData.getSaveDataSource())) {
                packageData.setSaveDataSource(SaveDataSource.POSTGRE_SQL);
            }
            log.info("实时遥测{}包已进行星时校准,原:{},当前:{}",
                    packageData.getBPackage().getPkgDesc(),
                    DateUtil.format(satelliteTime, "yyyy-MM-dd HH:mm:ss.SSS"),
                    DateUtil.format(correctedSatelliteTime, "yyyy-MM-dd HH:mm:ss.SSS")
            );
            return true;
        }
        return false;
    }

    /**
     * 校准延遥星时
     *
     * @param packageData           遥测包数值
     * @param realtimeDuration    实遥星时与帧插入时间差值
     * @param realtimeOffsetRange 实时星时允许的最大时间差值
     * @param timeDuration        延遥星时与帧插入时间差值
     * @param timeOffsetRange     延遥星时允许的最大时间差值
     */
    public boolean correctDelayedSatelliteTime( BPackageData packageData,
                                            long realtimeDuration, long realtimeOffsetRange,
                                            long timeDuration, long timeOffsetRange) throws Exception {
        /* 进行延遥星时校准,校准后直接入库，无需健康判读 */
        if (Math.abs(timeDuration) >= timeOffsetRange) {
            if (Math.abs(realtimeDuration) < realtimeOffsetRange) {
                // 如果实时遥测星时正确，则无法校准延时遥测星时
                throw new RuntimeException("实时遥测星时正确，无法校准延时遥测星时！");
            }
            /* 延遥星时校准 */
            LocalDateTime satelliteTime = packageData.getSatelliteTime();
            LocalDateTime correctedSatelliteTime = satelliteTime.plusSeconds(realtimeDuration);
            packageData.setCorrectedSatelliteTime(correctedSatelliteTime);

            /* 校准后延遥星时大于当前时间10分钟,忽略此条数据不入库 */
            if (LocalDateTime.now().plusMinutes(10).isBefore(correctedSatelliteTime)) {
                throw new RuntimeException("校准后延遥星时大于当前时间10分钟！");
            }

            /* 如果数据需要入库，星时校准数据改为入PG数据库 */
            if (!SaveDataSource.NONE.equals(packageData.getSaveDataSource())) {
                packageData.setSaveDataSource(SaveDataSource.POSTGRE_SQL);
            }

            log.info("延时遥测包{}已进行星时校准,原:{},当前:{}",
                    packageData.getBPackage().getPkgDesc(),
                    DateUtil.format(satelliteTime, "yyyy-MM-dd HH:mm:ss.SSS"),
                    DateUtil.format(correctedSatelliteTime, "yyyy-MM-dd HH:mm:ss.SSS")
            );
            return true;
        }
        return false;
    }

    /**
     * 触发判读订阅
     *
     * @param param          当前参数
     * @param subscribeIdSet 参数关联的订阅规则id
     */
    public void triggerCheckSubscribe(BParam param, Set<Object> subscribeIdSet) {
        String paramId = param.getId().toString();
        String paraName = param.getParaName();
        /* 触发判读订阅线程 */
        subscribeIdSet.forEach(subscribeId -> {
            String subscribeIdStr = subscribeId.toString();
            Long subscribeIdLong = Long.valueOf(subscribeIdStr);
            CheckSubscribe subscribe = CheckThreadFactory.getCheckSubscribe(subscribeIdLong);
            if (ObjectUtil.isNull(subscribe)) {
                log.warn("检测到参数关联到了不存在的订阅id({})，已移除关联！", subscribeIdStr);
                CheckThreadFactory.cancelParamSubscribeConnection(paramId, subscribeIdStr);
            } else {
                log.info("检测到遥测参数“{}”,存在判读订阅“{}”，已触发！", paraName, subscribe.getDescription());
                CheckThreadFactory.triggerCheckThread(subscribeIdLong);
            }
        });
    }

    /**
     * 将健康判读完成的参数推送至前端
     */
    public void pushParamDataList(List<WebSocketMessage> paramDataListToPush) {
        if (CollectionUtil.isEmpty(paramDataListToPush)) {
            return;
        }
        rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, paramDataListToPush);
    }

    /**
     * 推送参数报警日志到MQ
     */
    public void pushServiceLogList(List<SServiceLog> serviceLogListToPush) {
        if (CollectionUtil.isEmpty(serviceLogListToPush)) {
            return;
        }
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, serviceLogListToPush);
    }

    /**
     * 缓存延时历史遥测参数值
     */
    public void cacheDelayedParamDataList(Map<String, String> delayedParamDataMapToRedis) {
        if (CollectionUtil.isEmpty(delayedParamDataMapToRedis)) {
            return;
        }
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID_DELAYED, delayedParamDataMapToRedis);
    }

    /**
     * 缓存历史遥测参数值
     */
    public void cacheParamDataList(Map<String, String> paramDataMapToRedis) {
        if (CollectionUtil.isEmpty(paramDataMapToRedis)) {
            return;
        }
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramDataMapToRedis);
    }

    /**
     * 将遥测参数List先放入Redis，由脚本完成Redis同步数据到PG
     */
    public void saveParamDataToPG(List<String> paramDataListJsonToSave) {
        if (CollectionUtil.isEmpty(paramDataListJsonToSave)) {
            return;
        }
        redisService.lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_POSTGRE_PARAMDATA, paramDataListJsonToSave.toArray());
    }

    /**
     * 将遥测参数List先放入Redis，由脚本完成Redis同步数据到TD
     */
    public void saveParamDataToTD(List<String> paramDataListJsonToSave) {
        if (CollectionUtil.isEmpty(paramDataListJsonToSave)) {
            return;
        }
        redisService.lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PARAMDATA, paramDataListJsonToSave.toArray());
    }

    /**
     * 将遥测帧List先放入Redis，由脚本完成Redis同步数据到TD
     */
    public void saveFrameDataToTD(BFrameData frameData) {
        if (ObjectUtil.isNull(frameData)) {
            return;
        }
        Long planId = frameData.getTaskId();
        String frameDataJson = JacksonUtil.toJsonString(frameData);

        /* 将frameData置入圈次帧缓存中，用于前端查看实时遥测帧质量图，存活时长半小时 */
        redisService.lPush(String.format(RedisGlobalConstant.LIST_SMC_TELEMETRY_PLAN_FRAMEDATA, planId), frameDataJson, 1800);

        /* 将frameData置入数据同步队列 */
        redisService.lPush(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_FRAMEDATA, frameDataJson);
    }

    public void savePackageDataToTD(List<BPackageData> packageDataList) {
        if (CollectionUtil.isEmpty(packageDataList)) {
            return;
        }
        /* 将BPackageData置入数据同步队列 */
        redisService.lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PACKAGEDATA, packageDataList.stream().map(item->JacksonUtil.toJsonString(item)).collect(Collectors.toList()).toArray());
    }

    public void savePackageDataToPG(List<BPackageData> packageDataList) {
        if (CollectionUtil.isEmpty(packageDataList)) {
            return;
        }
        /* 将BPackageData置入数据同步队列 */
        redisService.lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_POSTGRE_PACKAGEDATA, packageDataList.stream().map(item->JacksonUtil.toJsonString(item)).collect(Collectors.toList()).toArray());
    }

    /**
     * 处理用户消息（推送到钉钉、推送给系统用户）
     */
    private void handleUserMessageList(List<RUserMessage> userMessageListToSave,Long telemetryPlanIdId) {
        if (CollectionUtil.isEmpty(userMessageListToSave)) {
            return;
        }
        BSatellite satellite =  userMessageListToSave.get(0).getSatellite();
        userMessageListToSave.forEach(item->{
            item.setTitle(satellite.getCnName()+"_"+item.getTitle());
        });
        /* 用户消息入库 */
        userMessageService.saveBatch(userMessageListToSave);
        //圈次标识错误，有效期三天
        redisService.set(String.format(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_TELEMETRY_PLAN_ERROR,telemetryPlanIdId),Boolean.FALSE.toString(),60*60*24*3);
        List<DingTalkMessage> dingMessageList = new ArrayList<>(); // 推送钉钉消息
        List<WebSocketMessage> userMsgList = new ArrayList<>(); // 推送给用户的消息
        List<RUserSubscribeMessage> addUserSubscribeList = new ArrayList<>(); // 需要保存的用户订阅消息


        List<SUser> pushUserList = satBasicFeignService.getUserIdsByCode(satellite.getId(),Arrays.asList("screen")).getInfo();

        for (RUserMessage currMsg : userMessageListToSave) {
            String message = currMsg.getMessage();
            /* 生成钉钉消息对象 */
            DingTalkMessage dingMsg = transToDingTalkMessage(currMsg.getSatellite(), message, null);
            dingMessageList.add(dingMsg);
            /* 查询参数订阅者,如果参数有用户订阅,通过webSocket将信息推送给用户 */
            if (CollectionUtil.isEmpty(pushUserList)) {
                continue;
            }
            pushUserList.forEach(user->{
                /* 生成用户WebSocket推送消息 */
                WebSocketMessage userMsg = new WebSocketMessage(WebSocketPushEnum.USER, user.getId().toString(), JacksonUtil.toJsonString(currMsg));
                userMsgList.add(userMsg);
                /* 将用户消息入库 */
                RUserSubscribeMessage addMsg = new RUserSubscribeMessage();
                addMsg.setUserId(user.getId());
                addMsg.setMessageId(currMsg.getId());
                addUserSubscribeList.add(addMsg);
            });
        }

        try {
            /* 钉钉消息推送 */
            rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(dingMessageList.get(0).getSatelliteId().toString()), dingMessageList);
        } catch (Exception e) {
            log.error("健康判读钉钉消息推送异常!", e);
        }

        /* 用户消息持久化与推送 */
        if (CollectionUtil.isNotEmpty(addUserSubscribeList)) {
            userSubscribeMessageService.saveBatch(addUserSubscribeList);
            rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, userMsgList);
        }
    }

    /**
     * 根据卫星对象，消息内容，手机号生成钉钉对象
     *
     * @param satellite 卫星对象
     * @param message   消息内容
     * @param mobile    手机号
     * @return 钉钉对象
     */
    private DingTalkMessage transToDingTalkMessage(BSatellite satellite, String message, String mobile) {
        DingTalkMessage msg = new DingTalkMessage(satellite.getId(), satellite.getCnName(), message,
                DingTalkLogEnum.PARAM_ERROR.getValue());
        if (StringUtils.isNotEmpty(mobile)) {
            List<String> mobileList = new ArrayList<>();
            mobileList.add(mobile);
            msg.setMobileList(mobileList);
        }
        return msg;
    }
}