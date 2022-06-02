package com.ht.cloud.lifecycle;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ht.cloud.bo.DataTransmissionMessageBO;
import com.ht.cloud.bo.SecretKey;
import com.ht.cloud.bo.StationInfo;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SatInfoGlobalConstant;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.DEnumerate;
import com.ht.cloud.entity.RUserMessage;
import com.ht.cloud.enums.ProviderTcpTypeEnum;
import com.ht.cloud.enums.SecretKeyStatusEnum;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.factory.netty.NettyClientFactory;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.netty.client.receive.BaseReceiveClient;
import com.ht.cloud.netty.server.NettyServer;
import com.ht.cloud.service.IBFileHistoryService;
import com.ht.cloud.service.IBProviderService;
import com.ht.cloud.service.IBProviderTcpService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBSecretkeyService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISUserService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.TleUtil;
import com.ht.cloud.websocket.WebSocketServer;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.system.HostInfo;
import lombok.extern.slf4j.Slf4j;

@Profile("!test")
@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {

    @Autowired
    private IDEnumerateService enumerateService;

    @Autowired
    private IRedisService redisService;

    @Autowired
    private IBProviderTcpService providerTcpService;
    
    @Autowired
    private IBProviderService providerService;
    
    @Autowired
    private IBSecretkeyService secretkeyService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IBTelemetryPlanService telemetryPlanService;
    
    @Autowired
    private IBFileHistoryService fileHistoryService;
    
    @Autowired
    private IBStationService stationService;
    
    @Autowired
    private ISUserService userService;
    
    private List<BSatellite> satelliteList;
    
    @Override
    public void run(ApplicationArguments args) {
        boolean isTestMode = ServiceUtil.util.isTest();
        this.clearLinkStatus();
        this.runNettyClientFactory(isTestMode);
        this.runNettyServerFactory(isTestMode);
        this.runWebSocketServerFactory(isTestMode);
        handleTransData();
        satelliteList = satelliteService.lambdaQuery().list();
        
        /*定时每秒扫描地面站状态*/
        CachedThreadPoolSingleton.getInstance().execute(()->{
            while (true) {
                for (BSatellite satellite : satelliteList) {
                    validateStation(satellite);
                }
                ThreadUtil.safeSleep(1000);
            }
        });
    }
    
    /**
     * 定时包装实时数传数据，发送到MQ
     */
    private void handleTransData() {
        long batchMaxSize = 2000;;
        CachedThreadPoolSingleton.getInstance().execute(()->{
            while (true) {
                Map<Object,Object> dataTransMap =  ServiceUtil.util.redisService.hGetAll(RedisGlobalConstant.HASH_SMC_INFORMATION_SATELLITE_DATA_TRANS);
                if(CollectionUtil.isNotEmpty(dataTransMap)) {
                    int mapSize =  dataTransMap.size();
                    dataTransMap.forEach((satId,taskId)->{
                        //接收2颗星以上的实时数传，使用多线程处理
                        if(mapSize> 1) {
                            CachedThreadPoolSingleton.getInstance().execute(()->{
                                getRedisDataSendToMq(satId, taskId, batchMaxSize);
                            });
                        }else {
                            getRedisDataSendToMq(satId, taskId, batchMaxSize);
                        }
                    });
                }
                ThreadUtil.safeSleep(500);
            }
                
        });
    }
    private void  getRedisDataSendToMq(Object satId,Object taskId,long batchMaxSize){
        String redisKey = String.format(RedisGlobalConstant.LIST_SMC_INFORMATION_TRANS_DATA, taskId);
        long dataSize = redisService.lSize(redisKey);
        if(dataSize > 0) {
            long operateSize = Math.min(dataSize, batchMaxSize);
            List<DataTransmissionMessageBO> transDataList = new ArrayList<>();
            List<Object> dataList = redisService.lRange(redisKey, 0, operateSize - 1);
            dataList.forEach(transData->{
                transDataList.add(JacksonUtil.parseObject(transData.toString(), DataTransmissionMessageBO.class));
            });
            log.info(">>>>正在通知MQ处理实时数传..{}条", operateSize);
            ServiceUtil.util.getRocketMQService().asyncSendOrderly(RocketMQGlobalConstant.TOPIC_DATA_TRANSMISSION_MSG.concat(satId.toString()), transDataList);
            redisService.ltrim(redisKey, operateSize);
        }
    }
    
    private void clearLinkStatus() {
        providerService.list().forEach(provider->{
            String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, provider.getId());
            redisService.del(linkKey); 
        });
        log.info("清除所有连接状态信息！");
    }

    /**
     * 暂时先使用定时脚本 ，断线重连入境前五分钟的圈次的关联TCP
     */
    @Scheduled(cron = "0/30 * * * * ?")
    public void tmpRefreshTelemetryTcp() {
        refreshTelemetryTcp();
    }
    
    /**
     * 历史文件处理
     */
    @Scheduled(cron = "0/30 * * * * ?")
    public void handleFtpFile() {
        fileHistoryService.handleFtpFile();
    }
    
    private void refreshTelemetryTcp() {
        /* 查询出所有五分钟后即将入境的圈次 */
        List<BTelemetryPlan> planList = telemetryPlanService.queryStartTimeIsNullTelemetryPlan(0, 10);
        for (BTelemetryPlan telemetryPlan : planList) {
            //需要判断是否有接力的情况，正在推送数据，否则胡丢失数据
            String telemetryKey =  String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, telemetryPlan.getSatelliteId());
            if(redisService.hasKey(telemetryKey)) {
                continue;
            }
            BProviderTcp insTcpInfo =  providerTcpService.getProviderTcp(telemetryPlan.getProviderId(), telemetryPlan.getSatelliteId(),ProviderTcpTypeEnum.SEND_INSTRUCTION.getType(),ServiceUtil.util.isTest());
            if(ObjectUtil.isEmpty(insTcpInfo)) {
                log.error("{} 圈次未匹配到遥测TCP信息",telemetryPlan.getId());
                continue;
            }
            // 匹配对应的卫星指令发送服务
            BaseClient insClientInfo = NettyClientFactory.getClient(insTcpInfo.getId());
            // 断线重连,避免重复重连
            if (null != insClientInfo && !insClientInfo.isJobConnect()) {
                //发送卫星即将入境消息
                //sendDingTalkMsg(telemetryPlan);
                log.info("圈次ID{} 即将入境【{}】，【@遥控@】重新链接", telemetryPlan.getId(), telemetryPlan.getScheduledStartTime());
                insClientInfo.jobConnect();
            }
            BProviderTcp recTcpInfo =  providerTcpService.getProviderTcp(telemetryPlan.getProviderId(), telemetryPlan.getSatelliteId(),ProviderTcpTypeEnum.SEND_INSTRUCTION.getType(),ServiceUtil.util.isTest());
            // 匹配对应的卫星遥测服务
            BaseClient recClientInfo = NettyClientFactory.getClient(recTcpInfo.getId());
            //断线重连,避免重复重连
            if (null != recClientInfo && !recClientInfo.isJobConnect()) {
                log.info("圈次ID{} 即将入境，【@遥测@】重新链接", telemetryPlan.getId());
                recClientInfo.jobConnect();
            }
        }
        ThreadUtil.safeSleep(1000);
        /* 查询已过计划时间，未入境的圈次 */
        List<BTelemetryPlan> errorPlanList = telemetryPlanService.queryStartTimeIsNullTelemetryPlan(5, 0);
        for (BTelemetryPlan telemetryPlan : errorPlanList) {
            //需要判断是否有接力的情况，正在推送数据，否则胡丢失数据
            String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, telemetryPlan.getSatelliteId());
            if(redisService.hasKey(telemetryKey)) {
                continue;
            }
            BProviderTcp recTcpInfo =  providerTcpService.getProviderTcp(telemetryPlan.getProviderId(), telemetryPlan.getSatelliteId(),1,ServiceUtil.util.isTest());
            if(ObjectUtil.isEmpty(recTcpInfo)) {
                log.error("{} 圈次未匹配到指令TCP信息",telemetryPlan.getId());
                continue;
            }
            // 匹配对应的卫星遥测服务
            BaseClient recClientInfo = NettyClientFactory.getClient(recTcpInfo.getId());
            // 断线重连
            if (null != recClientInfo) {
                log.info("圈次ID{} 过时{} 未入境，【@遥测@】重新链接", telemetryPlan.getId(), telemetryPlan.getScheduledStartTime());
                recClientInfo.jobConnect();
            }
        }
    }

    /**
     * 临时更新Tle信息，后面通过微服务调用接口
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void tmpRefreshTleInfo() {
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            try {
                TleUtil.getLatestTleData();
            }catch (Exception e) {
                log.error(e.getMessage(), e);
            }
        });
    }


    /**
     * 校验卫星是否结束遥测接收
     */
    @Scheduled(cron = "0/5 * * * * ?")
    public void validateSatelliteReceiveFinish() {
        validateSatelliteStatus(1);
    }

    /**
     * 校验卫星离境
     */
    @Scheduled(cron = "0/10 * * * * ?")
    public void validateSatelliteExit() {
        validateSatelliteStatus(0);
    }
    
    private String STATION_PORP_MSG="圈次：%s, 遥控站点【%s】已经超过(%s 秒),未接收到遥测信息,建议切站至【%s】 !!!";
    public void validateStation(BSatellite satellite) {
        /*查询当前圈次*/
        String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN,satellite.getId());
        Object telemetryIdObj  = redisService.get(telemetryKey);
        if(ObjectUtil.isNotEmpty(telemetryIdObj)) {
            //遥测中断，不进行切站提示判断
            String satEndKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_TELEMETRY_END, satellite.getEnName());
            if(null == redisService.hGet(satEndKey, SatInfoGlobalConstant.START)) {
                return;
            }
            /*拿到当前圈次接收遥测的站点*/
            String tStaKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_RECEIVE_STATION, telemetryIdObj.toString());
            Map<Object, Object> satInfoMap = ServiceUtil.util.redisService.hGetAll(tStaKey);
            /*遥测站点接收数大于1*/
            if (ObjectUtil.isNotEmpty(satInfoMap) && satInfoMap.keySet().size() > 1) {
                /* 拿到指令发送站点 */
                String statcionKey =  String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION,satellite.getId().toString()).concat("send");
                String sendStation =  redisService.get(statcionKey).toString();
                Object satInfoObj =  satInfoMap.get(sendStation);
                LocalDateTime now = LocalDateTime.now();
                if(ObjectUtil.isNotEmpty(satInfoObj)) {
                    StationInfo satInfo = JacksonUtil.parseObject(satInfoObj.toString(),StationInfo.class);
                    if(ObjectUtil.isNotEmpty(satInfo)) {
                        /*已经提示，仍未切站，不重复提示*/
                        if(satInfo.isAlreadyPushMsg()){
                            return;
                        }
                        Duration duration = Duration.between(satInfo.getEndTime(), now);
                        Long calcSec = Long.valueOf(enumerateService.getEntityByCache("PromptInterval").getValue());
                        /*最后遥测站点的接收时间，超过指定间隔，通过MQ提示用户*/
                        if (duration.getSeconds() > calcSec) {
                            List<StationInfo> satInfoList = new ArrayList<>();
                            for (Object satKey : satInfoMap.keySet()) {
                                satInfoList .add(JacksonUtil.parseObject(satInfoMap.get(satKey).toString(), StationInfo.class));
                            }
                            satInfoList.sort((a, b) -> b.getEndTime().compareTo(a.getEndTime()));
                            /*指令发送站点和最近接站点一致，直接返回*/
                            if(satInfoList.get(0).getBitMark().equals(statcionKey)) {
                                log.info("指令发送站点和最近接站点一致，直接返回");
                                return;
                            }
                            BTelemetryPlan plan = telemetryPlanService.getById(Long.valueOf(telemetryIdObj.toString()));
                            BStation insStation = stationService.lambdaQuery().eq(BStation::getBitMark, satInfo.getBitMark()).one();
                            BStation lastStation = stationService.lambdaQuery().eq(BStation::getBitMark, satInfoList.get(0).getBitMark()).one();
                            String msg = String.format(STATION_PORP_MSG, plan.getCode(), insStation.getName(), calcSec,
                                lastStation.getName());
                            log.info("站点切换提示信息====>>>>>>>>>>>>>>" + msg);
                            RUserMessage userMsg = new RUserMessage();
                            userMsg.setId(1L);
                            userMsg.setLabel("站点切换");
                            userMsg.setMessage(msg);
                            userMsg.setMsgType(2);
                            userMsg.setTitle(userMsg.getLabel());
                            Map<String,Object> paramMap = new HashMap<>();
                            paramMap.put("telemetryPlanId", plan.getId());
                            paramMap.put("stationId", lastStation.getId());
                            userMsg.setParam(JacksonUtil.toJsonString(paramMap));
                            // 推送给发令权限相关人员
                            WebSocketMessage msgInfo =
                                new WebSocketMessage(WebSocketPushEnum.USER, userService.getSendDirectlyUser(), JacksonUtil.toJsonString(userMsg));
                            ServiceUtil.util.rocketMQService
                                .asyncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, msgInfo);
                            /*标记已经推送提示,避免重复提示 */
                            satInfo.setAlreadyPushMsg(true);
                            redisService.hSet(tStaKey, satInfo.getBitMark(), JacksonUtil.toJsonString(satInfo));
                        }
                    }
                
                }else {
                    //指令站点，没有收到遥测,写入最近的时间
                    StationInfo satInfo = new StationInfo(sendStation,now);
                    satInfo.setEndTime(now);
                    redisService.hSet(tStaKey, satInfo.getBitMark(), JacksonUtil.toJsonString(satInfo));
                }
            }
        }
    }
    
    private void validateSatelliteStatus(int type) {
        for (BProviderTcp bProviderTcp : ServiceUtil.util.getTcpInfoMap().values()) {
            if(ProviderTcpTypeEnum.RECEIVE_TELEMETRY.getType().equals(bProviderTcp.getType())) {
                String receiveKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_TELEMETRY_PROVIDER_SATELLITE, bProviderTcp.getProvider().getEnName(), bProviderTcp.getSatellite().getEnName());
                if (!redisService.hasKey(receiveKey)) {
                    //多供应商推一颗星，只能保证只有一个实体发送出入境信息
                    String markKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_MARK,bProviderTcp.getSatelliteId());
                    Object markObj = redisService.get(markKey);
                    if(ObjectUtils.isNotEmpty(markObj) && bProviderTcp.getId().equals(Long.valueOf(markObj.toString()))) {
                        if(type == 0) {
                            satelliteService.validateSatelliteExit(bProviderTcp); 
                        }else {
                            satelliteService.receiveFinish(bProviderTcp);
                        }
                    }
                }
            }else if(ProviderTcpTypeEnum.RECEIVE_DATA.getType().equals(bProviderTcp.getType())) {
                String receiveKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_DATA_TRANS_PROVIDER_SATELLITE, bProviderTcp.getProvider().getEnName(), bProviderTcp.getSatellite().getEnName());
                if (!redisService.hasKey(receiveKey)) {
                    if(type == 0) {
                        satelliteService.validateSatelliteExitByDataTrans(bProviderTcp); 
                    }else {
                        satelliteService.receiveFinishByDataTrans(bProviderTcp);
                    }
                }
            }
        }
    }

    private void runNettyClientFactory(boolean isTestMode) {

        List<BProviderTcp> sendInstructionlist =
                providerTcpService.queryProviderTcp(ProviderTcpTypeEnum.SEND_INSTRUCTION.getType(), isTestMode, false);
        List<BProviderTcp> receiveTelemetryList =
                providerTcpService.queryProviderTcp(ProviderTcpTypeEnum.RECEIVE_TELEMETRY.getType(), isTestMode, false);
        List<BProviderTcp> receiveDataTransList =
            providerTcpService.queryProviderTcp(ProviderTcpTypeEnum.RECEIVE_DATA.getType(), isTestMode, false);
   
        // 如无配置，按1台机器计算
        DEnumerate runStartConfig = enumerateService.lambdaQuery().eq(DEnumerate::getLabel, "SatInformationServerSzie")
                .eq(DEnumerate::getStatus, 1).one();
        Integer satInformationServerSzie = 1;
        if (null != runStartConfig) {
            satInformationServerSzie = Integer.valueOf(runStartConfig.getValue());
        }
        Integer needRunServerSize = receiveTelemetryList.size() / satInformationServerSzie,
                unRunServerSize = receiveTelemetryList.size() % satInformationServerSzie, currentRunServerSize = 0;
        // 从redis获取缓存
        for (BProviderTcp receiveClientInfo : receiveTelemetryList) {
            String redisKey =
                    String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_LOCK, receiveClientInfo.getName());
            // 已经完成分配的服务,但是含有未完成分配的服务
            if (currentRunServerSize < needRunServerSize
                    || (needRunServerSize.equals(currentRunServerSize) && unRunServerSize != 0)) {
                Object ipObj = redisService.get(redisKey);
                //未在其他机器上启动
                if (null == ipObj) {
                    // 避免实际启动服务的数量和数据库配置的数量不一致
                    log.info(receiveClientInfo.getName() + " ===>>>> " + redisKey);
                    redisService.set(redisKey, new HostInfo().getAddress(), 30);
                    currentRunServerSize++;
                    ServiceUtil.util.getTcpInfoMap().put(receiveClientInfo.getId(), receiveClientInfo);
                    CachedThreadPoolSingleton.getInstance().execute(() -> {
                        clearProviderTcpLog(receiveClientInfo);
                        // 遥测接收对象实例化
                        BaseReceiveClient receiveClient =new BaseReceiveClient(receiveClientInfo);
                        /*
                         * 如果遥测接收对象包含指令发送，
                         * 则实例化指令发送对象，并与遥测接收相绑定
                         */
                        for (BProviderTcp instructionClientInfo : sendInstructionlist) {
                            if (instructionClientInfo.getSatelliteId().equals(receiveClientInfo.getSatelliteId())) {
                                BaseInstructionClient instructionClient = new BaseInstructionClient(instructionClientInfo);
                                log.info(instructionClientInfo.getName() + " ===>>>> " + redisKey);
                                instructionClient.connect();
                            }
                        }
                        receiveClient.connect();
                        for (BProviderTcp receiveDataClientInfo : receiveDataTransList) {
                            if (receiveDataClientInfo.getSatelliteId().equals(receiveClientInfo.getSatelliteId())) {
                                ServiceUtil.util.getTcpInfoMap().put(receiveDataClientInfo.getId(), receiveDataClientInfo);
                                clearProviderTcpLog(receiveDataClientInfo);
                                new BaseReceiveClient(receiveDataClientInfo).connect();
                            }
                        }
                    });
                } else {
                    log.info("{}服务【{}:{}】已在上{}启动", receiveClientInfo.getName(), receiveClientInfo.getHost(), receiveClientInfo.getPort(), ipObj.toString());
                }
            }
        }
    }
    
    /**
     * 寰宇切换密钥
     */
    @Scheduled(cron = "0 0 0 * * ?")
    public void changeSecretKey() {
        Long providerId = 3L;
        List<Long> unComSatIdList = new ArrayList<>();
        List<BSatellite> satList =  satelliteService.lambdaQuery().eq(BSatellite::getStatus, true).list();
        /*判断是否含有正在过境的圈次*/
        for (BSatellite bSatellite : satList) {
            String redisKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_ING_PRO_ID_SAT_ID,providerId,bSatellite.getId());
            Object planObj = redisService.get(redisKey);
            if(null != planObj) {
                unComSatIdList.add(bSatellite.getId());
            }
        }
        /* 没有正在进行的圈次，直接替换密钥*/
        if(CollectionUtil.isEmpty(unComSatIdList)) {
            secretkeyService.changeSecretKey(providerId);
        }else {
            /*有正在进行的圈次，需要等待圈次完成*/
            Object obj =  redisService.hGet(RedisGlobalConstant.HASH_SMC_INFORMATION_SECRET_KEY_PROVIDER_ID,providerId.toString());
            if(null != obj) {
                SecretKey chcheKey = JacksonUtil.parseObject(obj.toString(), SecretKey.class);
                chcheKey.setStatus(SecretKeyStatusEnum.WAIT_REPLACE.getStatus());
                chcheKey.setSatIdList(unComSatIdList);
                redisService.hSet(RedisGlobalConstant.HASH_SMC_INFORMATION_SECRET_KEY_PROVIDER_ID,providerId.toString(),JacksonUtil.toJsonString(chcheKey));
            }
        }
    }

    private  void clearTcpLog(String ... redisKeys) {
        for (String redisKey : redisKeys) {
            redisService.del(redisKey);
            log.info("clear ==>>{} ", redisKey);
        }
    }
    
    
    private void clearProviderTcpLog(BProviderTcp tcpInfo) {
        // 重置供应商下所有的卫星计数
        clearTcpLog(String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_COUNT_TELEMETRY, tcpInfo.getName())
            ,String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_COUNT_DATAT_RANS, tcpInfo.getName())
            ,String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_SERVER_TIME_TELEMETRY, tcpInfo.getSatellite().getEnName())
            ,String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_SERVER_TIME_DATA_TRANS, tcpInfo.getSatellite().getEnName())
            ,String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, tcpInfo.getSatelliteId())
            ,RedisGlobalConstant.HASH_SMC_INFORMATION_SATELLITE_DATA_TRANS
            ,String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_TELEMETRY_END, tcpInfo.getSatellite().getEnName())
            ,String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_DATA_TRANS_END, tcpInfo.getSatellite().getEnName())
            ,String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, tcpInfo.getId()));
        initProviderSecretKey(tcpInfo);
    }
    
    private synchronized void initProviderSecretKey(BProviderTcp tcpInfo) {
        if(StringUtils.isNotEmpty(tcpInfo.getProvider().getEncryptionType())) {
            //初始密钥，避免报错 。等待供应商推送密钥
            secretkeyService.changeSecretKey(tcpInfo.getProviderId());
        }
    }

    private void runNettyServerFactory(boolean isTestMode) {
        List<BProviderTcp> sendInstructionlist =
                providerTcpService.queryProviderTcp(ProviderTcpTypeEnum.SEND_INSTRUCTION.getType(), isTestMode, true);
        initServer(ProviderTcpTypeEnum.SEND_INSTRUCTION, sendInstructionlist);

        List<BProviderTcp> receiveTelemetryList =
                providerTcpService.queryProviderTcp(ProviderTcpTypeEnum.RECEIVE_TELEMETRY.getType(), isTestMode, true);
        initServer(ProviderTcpTypeEnum.RECEIVE_TELEMETRY, receiveTelemetryList);
        
        if(isTestMode) {
            List<BProviderTcp> testTranslist =
                providerTcpService.queryProviderTcp(ProviderTcpTypeEnum.TEST_DATA.getType(), isTestMode, true);
            initServer(ProviderTcpTypeEnum.TEST_DATA, testTranslist);  
        }
    }
    
    private void runWebSocketServerFactory(boolean isTestMode) {
        List<BProviderTcp> serverList =
                providerTcpService.queryProviderTcp(ProviderTcpTypeEnum.WEBSOCKET.getType(), isTestMode, true);
        for (BProviderTcp serverInfo : serverList) {
            new WebSocketServer(serverInfo).start();
        }
    }

    private void initServer(ProviderTcpTypeEnum tcpTypeEnum, List<BProviderTcp> rroviderTcpList) {
        for (BProviderTcp serverInfo : rroviderTcpList) {
            clearProviderTcpLog(serverInfo);
            new NettyServer(serverInfo).start();
            if (ProviderTcpTypeEnum.RECEIVE_TELEMETRY.getType().equals(serverInfo.getType())) {
                ServiceUtil.util.getTcpInfoMap().put(serverInfo.getId(), serverInfo);
            }
        }
    }
}
