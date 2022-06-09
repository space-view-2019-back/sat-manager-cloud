 package com.ht.cloud.websocket;

import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;

import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.vo.WebSocketClientInfo;

import cn.hutool.core.util.ZipUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;

public class WebSocketSession {
    
 // concurrent包的线程安全Map，用来存放每种消费类型客户端对应的infoWebSocketSet 集合
    private static ConcurrentHashMap<String, CopyOnWriteArraySet<WebSocketClientInfo>> webSocketMap =
        new ConcurrentHashMap<>();
    
    static {
        // 初始化Map
        for (WebSocketPushEnum enums : WebSocketPushEnum.values()) {
            webSocketMap.put(enums.getType(), new CopyOnWriteArraySet<>());
        }
    }
    
    public static synchronized void addClient(String type, WebSocketClientInfo client) {
        webSocketMap.get(type).add(client);
    }
    
    public static void sendMessage(List<WebSocketMessage> messageList) {
        WebSocketMessage checkMsg = messageList.get(0);
        for (WebSocketClientInfo infoWebSocket : webSocketMap.get(checkMsg.getType())) {
            for (int index = 0, msgLength = messageList.size(); index < msgLength; index++) {
                WebSocketMessage message = messageList.get(index);
                /*发送途中发现客户端断开连接,后面的直接跳过*/
                if(!infoWebSocket.getChannel().isActive()
                    || StringUtils.isEmpty(message.getContent())) {
                    break;
                }
                Set<String> paramSet = infoWebSocket.getParamsSet();
                // 向所有客户端发送信息和 向订阅相关参数的客户端送信息
                if (ObjectUtils.isEmpty(message.getTargetSet())
                        || hasRetain(paramSet, message.getTargetSet())) {
                    sendMessage(infoWebSocket.getChannel(), message.getContent());
                }
            }
        }
    }
    
    /**
     * 查询2个set是否有交集
     * 
     * @param set1
     * @param set2
     * @return true or false
     */
    private static boolean hasRetain(Set<String> set1, Set<String> set2) {
        // 取长度最小的集合做迭代器
        Iterator<String> iterator = set1.size() > set2.size() ? set2.iterator() : set1.iterator();
        // 取长度最小的集合用来查找
        Set<String> checkSet = set1.size() > set2.size() ? set1 : set2;
        while (iterator.hasNext()) {
            String key = iterator.next();
            if (checkSet.contains(key)) {
                return true;
            }
        }
        return false;
    }
    
   
    public static void sendMessage(Channel channel ,String sendData) {
        if(null == sendData) {
            channel.writeAndFlush(new TextWebSocketFrame("success"));
        }else {
            byte[] gzipMsg = ZipUtil.gzip(sendData, StandardCharsets.UTF_8.displayName());
            channel.writeAndFlush(new BinaryWebSocketFrame(Unpooled.wrappedBuffer(gzipMsg)));
        }
    }


    public static ConcurrentHashMap<String, CopyOnWriteArraySet<WebSocketClientInfo>> getWebSocketMap() {
        return webSocketMap;
    }

}
