package com.ht.cloud.factory.netty;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.netty.server.NettyServer;

/**
 * 指令工厂，用于存放当前所有TCP发送指令的连接
 * 
 * key = provider_id+satellite_id
 * 
 * @author wh
 * @date 2021年4月14日
 */
public class InstructionFactory {
    
    
//    public static ConcurrentHashMap<String, Channel> testMap = new ConcurrentHashMap<>();

    private static String getKey(Long providerId, Long satelliteId,Integer type) {
        String keyFormat = "%s@%s@%s";
        return String.format(keyFormat, providerId, satelliteId,type);
    }
    
    public static void putClient(Long providerId, Long satelliteId,BaseInstructionClient client) {
        getClientInstance().put(getKey(providerId, satelliteId,2), client);
    }
    
    public static void removeClient(Long providerId, Long satelliteId) {
        getClientInstance().remove(getKey(providerId, satelliteId,2));
    }
    
    public static BaseInstructionClient getClient(Long providerId, Long satelliteId) {
        return  getClientInstance().get(getKey(providerId, satelliteId,2));
    }
    
    public static void putServer(Long providerId, Long satelliteId,Integer type,NettyServer server) {
        String key = getKey(providerId, satelliteId,type);
        getServerInstance().put(key, server);
    }
    
    public static void removeServer(Long providerId, Long satelliteId,Integer type) {
        String key = getKey(providerId, satelliteId,type);
        getServerInstance().remove(key);
    }
    
    public static NettyServer getServer(Long providerId, Long satelliteId,Integer type) {
       return  getServerInstance().get(getKey(providerId, satelliteId,type));
    }
    
    public static Map<String, BaseInstructionClient> getClientInstance() {
        return InstructionClient.INSTANCE.getInstance();
    }

    public static Map<String, NettyServer> getServerInstance() {
        return InstructionServer.INSTANCE.getInstance();
    }

    private enum InstructionClient {

        /**
         * 单列
         */
        INSTANCE;

        private ConcurrentHashMap<String, BaseInstructionClient> singleton;

        InstructionClient() {
            singleton = new ConcurrentHashMap<String, BaseInstructionClient>();
        }

        private ConcurrentHashMap<String, BaseInstructionClient> getInstance() {
            return singleton;
        }
    }

    private enum InstructionServer {

        /**
         * 单列
         */
        INSTANCE;

        private Map<String, NettyServer> singleton;

        InstructionServer() {
            singleton = new HashMap<>();
        }

        private Map<String, NettyServer> getInstance() {
            return singleton;
        }
    }
}