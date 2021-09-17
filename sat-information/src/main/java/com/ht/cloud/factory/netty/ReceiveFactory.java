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
    
    private static String getKey(Long providerId, Long satelliteId) {
        String keyFormat = "%s@%s";
        return String.format(keyFormat, providerId, satelliteId);
    }
    
    public static void putClient(Long providerId, Long satelliteId,BaseReceiveClient client) {
        getClientInstance().put(getKey(providerId, satelliteId), client);
    }
    
    public static BaseReceiveClient getClient(Long providerId, Long satelliteId) {
        return  getClientInstance().get(getKey(providerId, satelliteId));
    }
    
    public static BaseReceiveClient removeClient(Long providerId, Long satelliteId) {
        return  getClientInstance().remove(getKey(providerId, satelliteId));
    }
    
    public static Map<String, BaseReceiveClient> getClientInstance() {
        return ReceiveClient.INSTANCE.getInstance();
    }

    private enum ReceiveClient {
        /**
         * 单列
         */
        INSTANCE;

        private ConcurrentHashMap<String, BaseReceiveClient> singleton;

        ReceiveClient() {
            singleton = new ConcurrentHashMap<String, BaseReceiveClient>();
        }

        private ConcurrentHashMap<String, BaseReceiveClient> getInstance() {
            return singleton;
        }
    }
}