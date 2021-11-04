package com.ht.cloud.factory.netty;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.ht.cloud.netty.client.instruction.BaseInstructionClient;

/**
 * 指令工厂，用于存放当前所有TCP发送指令的连接
 * 
 * key = provider_id+satellite_id
 * 
 * @author wh
 * @date 2021年4月14日
 */
public class InstructionFactory {
    
    public static void putClient(Long tcpId,BaseInstructionClient client) {
        getClientInstance().put(tcpId,client);
    }
    
    public static void removeClient(Long tcpId) {
        getClientInstance().remove(tcpId);
    }
    
    public static BaseInstructionClient getClient(Long tcpId) {
        return  getClientInstance().get(tcpId);
    }
    
    public static Map<Long, BaseInstructionClient> getClientInstance() {
        return InstructionClient.INSTANCE.getInstance();
    }

    private enum InstructionClient {

        /**
         * 单列
         */
        INSTANCE;

        private ConcurrentHashMap<Long, BaseInstructionClient> singleton;

        InstructionClient() {
            singleton = new ConcurrentHashMap<Long, BaseInstructionClient>();
        }

        private ConcurrentHashMap<Long, BaseInstructionClient> getInstance() {
            return singleton;
        }
    }

}