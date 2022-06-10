package com.ht.cloud.factory.netty;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.ht.cloud.netty.handler.receive.TelemetryReceiveHandler;

/**
 * 遥测处理端缓存工厂
 * 
 * key = Tcp Service Id
 * 
 * @author wh
 * @date 2021年4月14日
 */
public class NettyHandlerFactory {
    
    public static void putClient(String satName,String tcpType,TelemetryReceiveHandler client) {
        getClientInstance().put(String.format("%s@%s",satName, tcpType), client);
    }
    
    public static TelemetryReceiveHandler getClient(String satName,String tcpType) {
        return  getClientInstance().get(String.format("%s@%s",satName, tcpType));
    }
    
    public static Map<String, TelemetryReceiveHandler> getClientInstance() {
        return InstanceClass.INSTANCE.getInstance();
    }

    private enum InstanceClass {
        /**
         * 单列
         */
        INSTANCE;

        private ConcurrentHashMap<String, TelemetryReceiveHandler> singleton;

        InstanceClass() {
            singleton = new ConcurrentHashMap<String, TelemetryReceiveHandler>();
        }

        private ConcurrentHashMap<String, TelemetryReceiveHandler> getInstance() {
            return singleton;
        }
    }
}