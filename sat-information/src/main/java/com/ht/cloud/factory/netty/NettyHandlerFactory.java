package com.ht.cloud.factory.netty;

import com.ht.cloud.model.enums.ProviderTcpTypeEnum;
import com.ht.cloud.netty.handler.receive.TelemetryReceiveHandler;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 遥测处理端缓存工厂
 * 
 * key = Tcp Service Id
 * 
 * @author wh
 * @date 2021年4月14日
 */
public class NettyHandlerFactory {
    
    public static void putClient(Long providerId, String satName, ProviderTcpTypeEnum tcpType, TelemetryReceiveHandler client) {
        getClientInstance().put(getKey(providerId, satName, tcpType), client);
    }
    
    private static String getKey(Long providerId, String satName,ProviderTcpTypeEnum tcpType) {
    	return String.format("%s@%s@%s",providerId,satName, tcpType);
    }
    
    public static TelemetryReceiveHandler getClient(Long providerId,String satName,ProviderTcpTypeEnum tcpType) {
        return  getClientInstance().get(getKey(providerId, satName, tcpType));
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