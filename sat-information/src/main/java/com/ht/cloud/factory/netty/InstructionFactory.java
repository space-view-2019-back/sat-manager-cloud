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

    private static String getKey(Long providerId, Long satelliteId) {
        String keyFormat = "%s@%s";
        return String.format(keyFormat, providerId, satelliteId);
    }
    
    public static void putClient(Long providerId, Long satelliteId,BaseInstructionClient client) {
        getClientInstance().put(getKey(providerId, satelliteId), client);
    }
    
    public static BaseInstructionClient getClient(Long providerId, Long satelliteId) {
        return  getClientInstance().get(getKey(providerId, satelliteId));
    }
    
    public static void putServer(Long providerId, Long satelliteId,NettyServer server) {
        String key = getKey(providerId, satelliteId);
        getServerInstance().put(key, server);
    }
    
    public static NettyServer getServer(Long providerId, Long satelliteId) {
       return  getServerInstance().get(getKey(providerId, satelliteId));
    }
    
    public static void removeServer(Long providerId, Long satelliteId) {
//        getServerInstance().remove(getKey(providerId, satelliteId));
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