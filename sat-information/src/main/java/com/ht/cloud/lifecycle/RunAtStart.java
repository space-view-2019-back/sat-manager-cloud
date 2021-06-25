package com.ht.cloud.lifecycle;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.alibaba.druid.util.StringUtils;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SatInfoGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.DEnumerate;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.ProviderTcpTypeEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.factory.netty.InstructionFactory;
import com.ht.cloud.factory.netty.ReceiveFactory;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.netty.client.receive.BaseReceiveClient;
import com.ht.cloud.netty.server.NettyServer;
import com.ht.cloud.service.IBProviderTcpService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.TleUtil;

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
    private IBSatelliteService satelliteService;
    
    @Autowired
    private IBTelemetryPlanService telemetryPlanService;
    
    @Autowired
    private RocketMQService rocketMQService;

    @Override
    public void run(ApplicationArguments args) {
        DEnumerate demoEnum = enumerateService.getEntityByCache("IsTestMode");
        boolean isTestMode = "1".equals(demoEnum.getValue());
        this.runNettyClientFactory(isTestMode);
        this.runNettyServerFactory(isTestMode);
    }

    /**
     *  暂时先使用定时脚本 ，断线重连入境前五分钟的圈次的关联TCP
     */
    @Scheduled(cron = "0/30 * * * * ?")
    public void tmpRefreshTelemetryTcp() {
    	log.info("tmpRefreshTelemetryTcp check==>>");
		/* 查询出所有五分钟后即将入境的圈次 */
    	List<BTelemetryPlan> planList = telemetryPlanService.queryStartTimeIsNullTelemetryPlan(0,10);
    	for (BTelemetryPlan telemetryPlan : planList) {
    		 // 匹配对应的卫星指令发送服务
            BaseInstructionClient insClientInfo = InstructionFactory.getClient(telemetryPlan.getProviderId(),telemetryPlan.getSatelliteId());
            // 断线重连,避免重复重连
            if (null != insClientInfo && !insClientInfo.isJobConnect()) {
                //发送卫星即将入境消息
                //sendDingTalkMsg(telemetryPlan);
            	log.info("圈次ID{} 即将入境【{}】，【@遥控@】重新链接",telemetryPlan.getId(),telemetryPlan.getScheduledStartTime());
            	insClientInfo.jobConnect();
            }
       	    // 匹配对应的卫星遥测服务
            BaseReceiveClient recClientInfo = ReceiveFactory.getClient(telemetryPlan.getProviderId(),telemetryPlan.getSatelliteId());
            //断线重连,避免重复重连
            if (null != recClientInfo && !recClientInfo.isJobConnect()) {
            	log.info("圈次ID{} 即将入境，【@遥测@】重新链接",telemetryPlan.getId());
            	recClientInfo.jobConnect();
            }
		}
    	ThreadUtil.safeSleep(1000);
    	/* 查询已过计划时间，未入境的圈次 */
    	List<BTelemetryPlan> errorPlanList = telemetryPlanService.queryStartTimeIsNullTelemetryPlan(5,0);
    	for (BTelemetryPlan telemetryPlan : errorPlanList) {
    		// 匹配对应的卫星遥测服务
            BaseReceiveClient recClientInfo = ReceiveFactory.getClient(telemetryPlan.getProviderId(),telemetryPlan.getSatelliteId());
            // 断线重连
            if (null != recClientInfo) {
            	log.info("圈次ID{} 过时{} 未入境，【@遥测@】重新链接",telemetryPlan.getId(),telemetryPlan.getScheduledStartTime());
            	recClientInfo.jobConnect();
            }
		}
    	
    }
    
    private void sendDingTalkMsg(BTelemetryPlan telemetryPlan) {
        log.info("圈次ID{} 即将入境【{}】,开始推送钉钉消息和用户消息",telemetryPlan.getId(),telemetryPlan.getScheduledStartTime());
        
        BSatellite satellite = telemetryPlan.getSatellite();
        List<String> mobileList = new ArrayList<>();
        
        String warningTitle = satellite.getCnName() + " 预计" + SystemGlobalConstant.MIN_AHEAD_OF_SCHEDULE + "分钟后过境，请注意！";
        String markdownMsg = "站点：" + telemetryPlan.getStation() + "\n\n"
            + "开始时间：" + DateUtil.formatByDefault(telemetryPlan.getScheduledStartTime()) + "\n\n"
            + "结束时间：" + DateUtil.formatByDefault(telemetryPlan.getScheduledEndTime()) + "\n\n"
            + "时长(min)：" + telemetryPlan.getScheduledDuration() + "\n\n"
            + "最高仰角(°)：" + telemetryPlan.getMaxElevation() + "\n\n";
        SUser user = telemetryPlan.getCaretakerUser();
        if (null != user && !StringUtils.isEmpty(user.getMobile())) {
                String userMobile = user.getMobile();
                mobileList.add(userMobile);
                markdownMsg += ("值班人员：" + "@" + userMobile + "\n\n");
        } else {
            markdownMsg += ("值班人员：未设定\n\n");
        }
        markdownMsg += "[点击进入遥测参数监视页面](http://satmanager.qxsjcloud.com/#/realTimeTelemetry)";
        DingTalkMessage dingTalkMsg = new DingTalkMessage(satellite.getId(), warningTitle,
            markdownMsg, DingTalkLogEnum.EXIT_ENTRY.getValue());
        dingTalkMsg.setMobileList(mobileList);
        dingTalkMsg.setShowMobileList(false);
        /* 通知钉钉群里负责人 */
        rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG, dingTalkMsg);
        try {
            /* 通知用户，卫星即将过境 */
            //ServiceUtil.util.satUserFeignService.pushUserSatelliteMsg(satellite.getId(), 3);
        }catch (Exception e) {
           log.error(e.getMessage(),e);
        }
    }
    /**
              * 临时更新Tle信息，后面通过微服务调用接口
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void tmpRefreshTleInfo() {
        TleUtil.getLatestTleData();
    }
    
    
    /**
     * 校验卫星是否结束遥测接收
     */
    @Scheduled(cron = "0/5 * * * * ?")
    public void validateSatelliteReceiveFinish() {
        for (BProviderTcp bProviderTcp : insTcpList) {
            String receiveKey =
                String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_PROVIDER_SATELLITE, bProviderTcp.getProvider().getEnName(),bProviderTcp.getSatellite().getEnName());
            if(!redisService.hasKey(receiveKey)) {
                satelliteService.receiveFinish(bProviderTcp.getProvider(), bProviderTcp.getSatellite());
            }
        }
    }
    
    /**
     * 校验卫星离境
     */
    @Scheduled(cron = "0/10 * * * * ?")
    public void validateSatelliteExit() {
        for (BProviderTcp bProviderTcp : insTcpList) {
            String receiveKey =
                String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_PROVIDER_SATELLITE, bProviderTcp.getProvider().getEnName(),bProviderTcp.getSatellite().getEnName());
            if(!redisService.hasKey(receiveKey)) {
                satelliteService.validateSatelliteExit(bProviderTcp.getProvider(),
                    bProviderTcp.getSatellite());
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
                        BaseReceiveClient receiveClient =
                            new BaseReceiveClient(receiveClientInfo);
                        /*
				                         * 如果遥测接收对象包含指令发送，
				                         * 则实例化指令发送对象，并与遥测接收相绑定
                         */
                        for (BProviderTcp instructionClientInfo : sendInstructionlist) {
                            if (instructionClientInfo.getSatelliteId().equals(receiveClientInfo.getSatelliteId())) {
                                BaseInstructionClient instructionClient =
                                    new BaseInstructionClient(instructionClientInfo);
                                log.info(instructionClientInfo.getName() + " ===>>>> " + redisKey);
                                instructionClient.connect();
                                InstructionFactory.putClient(instructionClientInfo.getProviderId(),
                                        instructionClientInfo.getSatelliteId(), instructionClient);
                            }
                        }
                        receiveClient.connect();
                    });
                }else {
                    log.info("{}服务【{}:{}】已在上{}启动",receiveClientInfo.getName(),receiveClientInfo.getHost(),receiveClientInfo.getPort(),ipObj.toString());
                }
            }
        }
    }

    private void clearProviderTcpLog(BProviderTcp tcpInfo) {
        // 重置供应商下所有的卫星计数
        String redCountKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_COUNT, tcpInfo.getName());
        ServiceUtil.util.redisService.del(redCountKey);
        log.info("clear ==>>{} ",redCountKey);
        String timeKey =
            String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_SERVER_TIME, tcpInfo.getSatellite().getEnName());
        ServiceUtil.util.redisService.del(timeKey);
        log.info("clear ==>>{} ",timeKey);
        String telemetryKey =
            String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_PROVIDER_SATELLITE_ID_TELEMETRY_PLAN,tcpInfo.getProviderId(), tcpInfo.getSatelliteId());
        ServiceUtil.util.redisService.del(telemetryKey);
        log.info("clear ==>>{} ",telemetryKey);
        String satEndKey =
            String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_TELEMETRY_END, tcpInfo.getSatellite().getEnName());
        ServiceUtil.util.redisService.hDel(satEndKey,SatInfoGlobalConstant.END,SatInfoGlobalConstant.START);
        log.info("clear ==>>{} ",satEndKey);
        
        String redDateKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_SERVER_TIME, tcpInfo.getSatellite().getEnName());
        ServiceUtil.util.redisService.del(redDateKey);
        log.info("clear ==>>{} ",redDateKey);
    }

    private void runNettyServerFactory(boolean isTestMode) {
        List<BProviderTcp> sendInstructionlist =
            providerTcpService.queryProviderTcp(ProviderTcpTypeEnum.SEND_INSTRUCTION.getType(), isTestMode, true);
        initServer(ProviderTcpTypeEnum.SEND_INSTRUCTION, sendInstructionlist);
        
        List<BProviderTcp> receiveTelemetryList =
            providerTcpService.queryProviderTcp(ProviderTcpTypeEnum.RECEIVE_TELEMETRY.getType(), isTestMode, true);
        initServer(ProviderTcpTypeEnum.RECEIVE_TELEMETRY, receiveTelemetryList);
    }
    
    private void initServer(ProviderTcpTypeEnum tcpTypeEnum, List<BProviderTcp> rroviderTcpList) {

        for (BProviderTcp serverInfo : rroviderTcpList) {
            clearProviderTcpLog(serverInfo);
            InstructionFactory.putClient(serverInfo.getProviderId(),
                serverInfo.getSatelliteId(),  new BaseInstructionClient(serverInfo));
            final NettyServer server = new NettyServer();
            new Thread() {
                @Override
                public void run() {
                    log.info("{} {}NettyServer 开始启动 {}:{}....", serverInfo.getProvider().getEnName(),tcpTypeEnum.getDesc(), serverInfo.getHost(),serverInfo.getPort());
                    try {
                        server.initServer(serverInfo);
                    } catch (InterruptedException e) {
                         e.printStackTrace();
                    }
                }
            }.start();
            if(ProviderTcpTypeEnum.RECEIVE_TELEMETRY.getType().equals(serverInfo.getType())) {
                insTcpList.add(serverInfo);
            }else {
                InstructionFactory.putServer(serverInfo.getProviderId(),
                    serverInfo.getSatelliteId(), server);
            }
        }
    }
}
