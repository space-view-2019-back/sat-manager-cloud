package com.ht.info.lifecycle;

import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.DEnumerate;
import com.ht.cloud.service.IRedisService;
import com.ht.info.constant.SatInfoGlobalConstant;
import com.ht.info.netty.client.instruction.BaseInstructionClient;
import com.ht.info.netty.client.receive.BaseReceiveClientInitializer;
import com.ht.info.service.IBSatelliteService;
import com.ht.info.service.IDEnumerateService;
import com.ht.info.utils.TleUtil;

import lombok.extern.slf4j.Slf4j;

@Profile("!test")
@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {
	
	@Autowired
	IDEnumerateService iDEnumerateService;
	
	@Autowired
	IBSatelliteService iBSatelliteService;
	
	@Autowired
	public IRedisService redisService;

    @Override
    public void run(ApplicationArguments args) {
        this.runNettyClientFactory();
    }
    
    
    /**
     * 临时更新Tle信息，后面通过微服务调用接口
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void tmpRefreshTleInfo() {
    	TleUtil.getLatestTleData();
    }

    /**
     * 启动NettyClient
     */
    private void runNettyClientFactory() {
    	
    	// 从redis获取是否为测试环境
        DEnumerate demoEnum = iDEnumerateService.getEntityByCache("IsTestMode");
    	boolean isTestMode = "1".equals(demoEnum.getValue());
        
    	String instructionLabel = 	isTestMode ? SatInfoGlobalConstant.INSTRUCTION + SatInfoGlobalConstant.TEST : SatInfoGlobalConstant.INSTRUCTION; 
    	String receiveLabel = 	isTestMode ? SatInfoGlobalConstant.RECEIVE + SatInfoGlobalConstant.TEST : SatInfoGlobalConstant.RECEIVE; 
        
    	//发送指令的服务列表
        List<DEnumerate>  receiveClientsInfo = iDEnumerateService.lambdaQuery().eq(DEnumerate::getStatus, 1).likeLeft(DEnumerate::getLabel, receiveLabel).list();
        
        //遥测帧接收的服务列表
        List<DEnumerate>  instructionClientsInfo = iDEnumerateService.lambdaQuery().eq(DEnumerate::getStatus, 1).likeLeft(DEnumerate::getLabel, instructionLabel).list();
        
        //如无配置，按1台机器计算
        DEnumerate runStartConfig = iDEnumerateService.lambdaQuery().eq(DEnumerate::getLabel, "SatInformationServerSzie").eq(DEnumerate::getStatus, 1).one();
        Integer satInformationServerSzie = 1;
        if(null != runStartConfig) {
        	satInformationServerSzie = Integer.valueOf(runStartConfig.getValue());
        }
        Integer needRunServerSize = receiveClientsInfo.size() / satInformationServerSzie,
        		unRunServerSize = receiveClientsInfo.size() % satInformationServerSzie,
        		currentRunServerSize = 0;
        // 从redis获取缓存
        for (DEnumerate receiveClientInfo :receiveClientsInfo) {
        	String redisKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_LOCK, receiveClientInfo.getName());
        	//已经完成分配的服务,但是含有未完成分配的服务
        	if(currentRunServerSize < needRunServerSize
        			|| (needRunServerSize == currentRunServerSize
                			&& unRunServerSize != 0)) {
        		if(!redisService.hasKey(redisKey)) {
        			//避免实际启动服务的数量和数据库配置的数量不一致
            		log.info(receiveClientInfo.getName()+" ===>>>> "+redisKey);
        			redisService.set(redisKey, redisKey,30);
            		currentRunServerSize++;
            		new Thread(() -> {
                        String[] receiveInfos = receiveClientInfo.getValue().split(":");
                        BSatellite receiveSatelliteInfo = iBSatelliteService.getEntityByCache(receiveClientInfo.getLabel().replace(receiveLabel, StringUtils.EMPTY));
                        BaseReceiveClientInitializer receiveClient  = new BaseReceiveClientInitializer(receiveInfos[0], Integer.valueOf(receiveInfos[1]),receiveSatelliteInfo,receiveClientInfo.getName());
                        String checkLabel = receiveSatelliteInfo.getEnName()+instructionLabel;
                        //遥测帧接收 有对应的指令发送
                        for (DEnumerate instructionClientInfo :instructionClientsInfo) {
                        	if(instructionClientInfo.getLabel().equals(checkLabel)) {
                        		String[] instructionInfos = instructionClientInfo.getValue().split(":");
                        		BaseInstructionClient instructionClient  =  new BaseInstructionClient(instructionInfos[0], Integer.valueOf(instructionInfos[1]),receiveSatelliteInfo,instructionClientInfo.getName());
                        		if(null != instructionClient) {
                        			instructionClient.connect();
                            		receiveClient.setInstructionClient(instructionClient);
                        		}
                        	}
                        }
                        receiveClient.connect();
            		}).start();
            	}
        	}
        
		}
    }
}
