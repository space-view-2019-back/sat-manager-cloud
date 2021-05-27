package com.ht.cloud.factory.netty;

import java.util.concurrent.ConcurrentHashMap;

import com.ht.cloud.netty.client.instruction.BaseInstructionClient;

import io.netty.channel.ChannelHandlerContext;

/**
 * 指令工厂，用于存放当前所有TCP发送指令的连接
 * 
 * key = provider_id+satellite_id
 * 
 * @author wh
 * @date 2021年4月14日
 */
public class InstructionFactory {

    public static String getKey(Long providerId, Long satelliteId) {
        String keyFormat = "%s@%s";
        return String.format(keyFormat, providerId, satelliteId);
    }

    public static ConcurrentHashMap<String, BaseInstructionClient> getClientInstance() {
        return InstructionClient.INSTANCE.getInstance();
    }

    public static ConcurrentHashMap<String, ChannelHandlerContext> getServerInstance() {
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

        private ConcurrentHashMap<String, ChannelHandlerContext> singleton;

        InstructionServer() {
            singleton = new ConcurrentHashMap<String, ChannelHandlerContext>();
        }

        private ConcurrentHashMap<String, ChannelHandlerContext> getInstance() {
            return singleton;
        }
    }
}