package com.ht.cloud.factory.netty;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.ht.cloud.netty.client.receive.BaseReceiveClient;

/**
 * 指令工厂，用于存放当前所有TCP遥测接收客户端
 * 
 * key = provider_id+satellite_id
 * 
 * @author wh
 * @date 2021年4月14日
 */
public class ReceiveFactory {
    
    
    public static void putClient(Long tcpId,BaseReceiveClient client) {
        getClientInstance().put(tcpId, client);
    }
    
    public static BaseReceiveClient getClient(Long tcpId) {
        return  getClientInstance().get(tcpId);
    }
    
    public static BaseReceiveClient removeClient(Long tcpId) {
        return  getClientInstance().remove(tcpId);
    }
    
    public static Map<Long, BaseReceiveClient> getClientInstance() {
        return ReceiveClient.INSTANCE.getInstance();
    }

    private enum ReceiveClient {
        /**
         * 单列
         */
        INSTANCE;

        private ConcurrentHashMap<Long, BaseReceiveClient> singleton;

        ReceiveClient() {
            singleton = new ConcurrentHashMap<Long, BaseReceiveClient>();
        }

        private ConcurrentHashMap<Long, BaseReceiveClient> getInstance() {
            return singleton;
        }
    }
}