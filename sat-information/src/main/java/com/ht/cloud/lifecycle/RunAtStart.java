package com.ht.cloud.lifecycle;

import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ht.cloud.bo.SecretKey;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.SatInfoGlobalConstant;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.DEnumerate;
import com.ht.cloud.enums.ProviderTcpTypeEnum;
import com.ht.cloud.enums.SecretKeyStatusEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.factory.netty.InstructionFactory;
import com.ht.cloud.factory.netty.ReceiveFactory;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.netty.client.receive.BaseReceiveClient;
import com.ht.cloud.netty.server.NettyServer;
import com.ht.cloud.service.IBFileHistoryService;
import com.ht.cloud.service.IBProviderService;
import com.ht.cloud.service.IBProviderTcpService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBSecretkeyService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.TleUtil;
import com.ht.cloud.websocket.WebSocketServer;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.thread.ThreadUtil;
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
    
    @Override
    public void run(ApplicationArguments args) {
        boolean isTestMode = ServiceUtil.util.isTest();
        this.clearLinkStatus();
        this.runNettyClientFactory(isTestMode);
        this.runNettyServerFactory(isTestMode);
        this.runWebSocketServerFactory(isTestMode);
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
            String telemetryKey =
                String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_ID_TELEMETRY_PLAN, telemetryPlan.getSatelliteId());
            if(redisService.hasKey(telemetryKey)) {
                continue;
            }
            // 匹配对应的卫星指令发送服务
            BaseInstructionClient insClientInfo = InstructionFactory.getClient(telemetryPlan.getProviderId(), telemetryPlan.getSatelliteId());
            // 断线重连,避免重复重连
            if (null != insClientInfo && !insClientInfo.isJobConnect()) {
                //发送卫星即将入境消息
                //sendDingTalkMsg(telemetryPlan);
                log.info("圈次ID{} 即将入境【{}】，【@遥控@】重新链接", telemetryPlan.getId(), telemetryPlan.getScheduledStartTime());
                insClientInfo.jobConnect();
            }
            // 匹配对应的卫星遥测服务
            BaseReceiveClient recClientInfo = ReceiveFactory.getClient(telemetryPlan.getProviderId(), telemetryPlan.getSatelliteId());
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
            String telemetryKey =
                String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_ID_TELEMETRY_PLAN, telemetryPlan.getSatelliteId());
            if(redisService.hasKey(telemetryKey)) {
                continue;
            }
            // 匹配对应的卫星遥测服务
            BaseReceiveClient recClientInfo = ReceiveFactory.getClient(telemetryPlan.getProviderId(), telemetryPlan.getSatelliteId());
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
    
    private void validateSatelliteStatus(int type) {
        for (BProviderTcp bProviderTcp : insTcpList) {
            String receiveKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_PROVIDER_SATELLITE, bProviderTcp.getProvider().getEnName(), bProviderTcp.getSatellite().getEnName());
            if (!redisService.hasKey(receiveKey)) {
                //多供应商推一颗星，只能保证只有一个实体发送出入境信息
                String markKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_MARK,bProviderTcp.getSatelliteId());
                Object markObj = redisService.get(markKey);
                if(ObjectUtils.isNotEmpty(markObj) && bProviderTcp.getId().equals(Long.valueOf(markObj.toString()))) {
                    if(type == 0) {
                        satelliteService.validateSatelliteExit(bProviderTcp); 
                    }else {
                        satelliteService.receiveFinish(bProviderTcp.getProvider(), bProviderTcp.getSatellite());
                    }
                }
            }
        }
    }

    private List<BProviderTcp> insTcpList = new ArrayList<>();

    private void runNettyClientFactory(boolean isTestMode) {

        List<BProviderTcp> sendInstructionlist =
                providerTcpService.queryProviderTcp(ProviderTcpTypeEnum.SEND_INSTRUCTION.getType(), isTestMode, false);
        List<BProviderTcp> receiveTelemetryList =
                providerTcpService.queryProviderTcp(ProviderTcpTypeEnum.RECEIVE_TELEMETRY.getType(), isTestMode, false);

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
                    insTcpList.add(receiveClientInfo);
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

    private void clearProviderTcpLog(BProviderTcp tcpInfo) {
        // 重置供应商下所有的卫星计数
        String redCountKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_COUNT, tcpInfo.getName());
        redisService.del(redCountKey);
        log.info("clear ==>>{} ", redCountKey);
        String timeKey =
                String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_SERVER_TIME, tcpInfo.getSatellite().getEnName());
        redisService.del(timeKey);
        log.info("clear ==>>{} ", timeKey);
        String telemetryKey =
                String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_ID_TELEMETRY_PLAN, tcpInfo.getSatelliteId());
        redisService.del(telemetryKey);
        log.info("clear ==>>{} ", telemetryKey);
        String satEndKey =
                String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_TELEMETRY_END, tcpInfo.getSatellite().getEnName());
        redisService.hDel(satEndKey, SatInfoGlobalConstant.END, SatInfoGlobalConstant.START);
        log.info("clear ==>>{} ", satEndKey);

        //清除连接状态
        String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, tcpInfo.getId());
        redisService.del(linkKey);
        log.info("clear ==>>{} ", linkKey);
        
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
                insTcpList.add(serverInfo);
            }
        }
    }
}
