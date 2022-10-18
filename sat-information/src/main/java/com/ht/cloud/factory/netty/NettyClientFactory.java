package com.ht.cloud.factory.netty;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.ht.cloud.netty.client.NettyClient;

/**
 * 指令工厂，用于存放当前所有TCP遥测接收客户端
 * 
 * key = Tcp Service Id
 * 
 * @author wh
 * @date 2021年4月14日
 */
public class NettyClientFactory {
    
    
    public static void putClient(Long tcpId, NettyClient client) {
        getClientInstance().put(tcpId, client);
    }
    
    public static NettyClient getClient(Long tcpId) {
        return  getClientInstance().get(tcpId);
    }
    
    public static NettyClient removeClient(Long tcpId) {
        return  getClientInstance().remove(tcpId);
    }
    
    public static Map<Long, NettyClient> getClientInstance() {
        return ReceiveClient.INSTANCE.getInstance();
    }

    private enum ReceiveClient {
        /**
         * 单列
         */
        INSTANCE;

        private ConcurrentHashMap<Long, NettyClient> singleton;

        ReceiveClient() {
            singleton = new ConcurrentHashMap<Long, NettyClient>();
        }

        private ConcurrentHashMap<Long, NettyClient> getInstance() {
            return singleton;
        }
    }
}