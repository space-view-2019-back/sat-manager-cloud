package com.ht.info.lifecycle;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.ht.info.constant.RedisGlobalConstant;
import com.ht.info.entity.DEnumerate;
import com.ht.info.netty.client.BaseClient;
import com.ht.info.netty.factory.NettyClientFactory;
import com.ht.info.service.IDEnumerateService;
import com.ht.info.utils.DBUtil;

import lombok.extern.slf4j.Slf4j;

@Profile("!test")
@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {
	
	
	@Autowired
	IDEnumerateService iDEnumerateService;

    @Override
    public void run(ApplicationArguments args) {
        this.runNettyClient();
    }

    /**
     * 启动NettyClient
     */
    private void runNettyClient() {

        List<String> clientList =  new ArrayList<String>();
        clientList.add("SuSat1Receive@SuSat1遥测帧接收");
        clientList.add("BNU1Receive@BNU1遥测帧接收");
        clientList.add("DES1Receive@DES1遥测帧接收");
        clientList.add("KT1AReceive@KT1A遥测帧接收");
        clientList.add("SuSat1Instruction@SuSat1指令发送");
        clientList.add("BNU1Instruction@BNU1指令发送");
        
        DEnumerate runStartConfig = iDEnumerateService.lambdaQuery().eq(DEnumerate::getLabel, "SatInformationServerSzie").one();
        Integer satInformationServerSzie = 1;
        if(null != runStartConfig) {
        	satInformationServerSzie = Integer.valueOf(runStartConfig.getValue());
        }
        Integer needRunServerSize = clientList.size() / satInformationServerSzie,
        		unRunServerSize = clientList.size() % satInformationServerSzie,
        		currentRunServerSize = 0;
        
        // 从redis获取缓存
        Map<String, DEnumerate> enumLabelDEnumerateListMap  = iDEnumerateService.getMapEntityByCache();
        String testMode = enumLabelDEnumerateListMap.get("IsTestMode").getValue();
        for (String clientInfo :clientList) {
        	String[] clientArray = clientInfo.split("@");
        	String label = clientArray[0],desc=  clientArray[1];
        	boolean isTestMode =  testMode.equals("1");
            String enumLabel = isTestMode ? label + "Test" : label;
            String clientDesc = isTestMode ? desc + "测试" : desc;
        	String redisKey = String.format(RedisGlobalConstant.SAT_INFORMATION_SERVER_LOCK_KEY, clientDesc);
        	//已经完成分配的服务,但是含有未完成分配的服务
        	if(currentRunServerSize < needRunServerSize
        			|| (needRunServerSize == currentRunServerSize
                			&& unRunServerSize != 0)) {
        		if(!DBUtil.dBUtil.redisTemplate.hasKey(redisKey)) {
        			//避免实际启动服务的数量和数据库配置的数量不一致
            		log.info(clientInfo+" ===>>>> "+redisKey);
        			DBUtil.dBUtil.redisTemplate.opsForValue().set(redisKey, desc,30,TimeUnit.SECONDS);
            		currentRunServerSize++;
            		new Thread(() -> {
                    	 String enumValue = enumLabelDEnumerateListMap.get(enumLabel).getValue();
                        String[] infos = enumValue.split(":");
                        BaseClient client = NettyClientFactory.makeNettyClient(label, clientDesc, infos[0], infos[1]);
                        if(null != client) {
                        	client.connect();
                        }
                    }).start();
            	}
        	}
        
		}
    }
}
