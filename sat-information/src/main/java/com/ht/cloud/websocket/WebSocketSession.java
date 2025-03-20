package com.ht.cloud.websocket;

import com.ht.cloud.model.bo.WebSocketMessage;
import com.ht.cloud.model.enums.WebSocketPushEnum;
import com.ht.cloud.model.vo.WebSocketClientInfo;
import com.ht.cloud.utils.ParallelGzipUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;

import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * WebSocketSession 类用于管理 WebSocket 客户端会话，包括添加客户端、发送消息等操作。
 */
public class WebSocketSession {

    /**
     * 用来存放每种消费类型客户端对应的 WebSocketClientInfo 集合的线程安全 Map
     */
    private static ConcurrentHashMap<String, CopyOnWriteArraySet<WebSocketClientInfo>> webSocketMap = new ConcurrentHashMap<>();

    static {
        // 初始化Map
        for (WebSocketPushEnum enums : WebSocketPushEnum.values()) {
            webSocketMap.put(enums.getType(), new CopyOnWriteArraySet<>());
        }
    }

    /**
     * 向指定类型的客户端集合中添加一个客户端。
     *
     * @param type   客户端类型
     * @param client 要添加的客户端信息
     */
    public static synchronized void addClient(String type, WebSocketClientInfo client) {
        webSocketMap.get(type).add(client);
    }

    /**
     * 向客户端集合发送消息列表。
     *
     * @param messageList 要发送的消息列表
     */
    public static void sendMessage(List<WebSocketMessage> messageList) {
        WebSocketMessage checkMsg = messageList.get(0);
        for (WebSocketClientInfo infoWebSocket : webSocketMap.get(checkMsg.getType())) {
            for (int index = 0, msgLength = messageList.size(); index < msgLength; index++) {
                WebSocketMessage message = messageList.get(index);
                /*发送途中发现客户端断开连接,后面的直接跳过*/
                if (!infoWebSocket.getChannel().isActive()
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
     * 查询两个集合是否有交集。
     *
     * @param set1 第一个集合
     * @param set2 第二个集合
     * @return 如果两个集合有交集，返回 true；否则返回 false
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

    /**
     * 向指定的 WebSocket 客户端通道发送消息。
     *
     * @param channel  客户端通道
     * @param sendData 要发送的数据
     */
    public static void sendMessage(Channel channel, String sendData) {
        if (null == sendData) {
            channel.writeAndFlush(new TextWebSocketFrame("success"));
        } else {
            channel.writeAndFlush(new TextWebSocketFrame(sendData));
//            byte[] gzipMsg;
//            try {
//                gzipMsg = ParallelGzipUtil.compress(sendData);
//            } catch (Exception e) {
//                throw new RuntimeException(e);
//            }
//            channel.writeAndFlush(new BinaryWebSocketFrame(Unpooled.wrappedBuffer(gzipMsg)));
        }
    }

    /**
     * 获取 WebSocketMap，用于查看当前客户端会话信息。
     *
     * @return WebSocketMap
     */
    public static ConcurrentHashMap<String, CopyOnWriteArraySet<WebSocketClientInfo>> getWebSocketMap() {
        return webSocketMap;
    }
}
