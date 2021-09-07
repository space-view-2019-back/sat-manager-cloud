package com.ht.cloud.websocket.push;

import java.io.IOException;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.atomic.AtomicInteger;

import javax.websocket.OnClose;
import javax.websocket.OnError;
import javax.websocket.OnMessage;
import javax.websocket.OnOpen;
import javax.websocket.Session;
import javax.websocket.server.PathParam;
import javax.websocket.server.ServerEndpoint;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.vo.WebSocketClientInfo;
import com.ht.cloud.websocket.config.SatEndpointConfigure;

import lombok.extern.slf4j.Slf4j;

/**
 * @program: SatManager
 * @description: 配置WebSocket的各个监听方法
 * @author: JiachengLai
 * @create: 2019-12-26
 **/

@Slf4j
//@Component
//@ServerEndpoint(value = "/infoWebSocket/{clientId}", configurator = SatEndpointConfigure.class,
//    subprotocols = {"chat", ""}) // "chat"是测试工具的子协议
//@Scope("prototype")
public class InfoWebSocket {
    // 静态变量，用来记录当前在线连接数。应该把它设计成线程安全的。
    private static AtomicInteger OnlineCount = new AtomicInteger(0);

    // concurrent包的线程安全Map，用来存放每种消费类型客户端对应的infoWebSocketSet 集合
    private static ConcurrentHashMap<String, CopyOnWriteArraySet<InfoWebSocket>> webSocketMap =
        new ConcurrentHashMap<>();
    static {
        // 初始化Map
        for (WebSocketPushEnum enums : WebSocketPushEnum.values()) {
            webSocketMap.put(enums.getType(), new CopyOnWriteArraySet<>());
        }
    }

    // 与某个客户端的连接会话，需要通过它来给客户端发送数据
    private Session session;

    // 客户端连接信息
    private WebSocketClientInfo clientInfo;

    /**
     * 连接建立成功调用的方法
     */
    @OnOpen
    public void onOpen(@PathParam("clientId") String clientId, Session session) {
        if (StringUtils.isNotEmpty(clientId)) {
            log.info("新客户端连入，用户id：" + clientId);
            this.session = session;
            addOnlineCount(); // 在线数加1
            sendMessage(clientId + "连接成功，当前在线人数为：" + getOnlineCount());
            clientInfo = new WebSocketClientInfo(clientId);
        }
    }

    /**
     * 连接关闭调用的方法
     */
    @OnClose
    public void onClose() {
        log.info("一个客户端关闭连接");
        // 从Map中删除
        if (StringUtils.isNotEmpty(this.getClientInfo().getType()) && ObjectUtils.isNotEmpty(getWebsocketSet())) {
            getWebsocketSet().remove(this);
        }
        subOnlineCount(); // 在线数减1
    }

    /**
     * 收到客户端消息后调用的方法
     *
     * @param message
     *            客户端发送过来的消息
     */
    @OnMessage
    public void onMessage(String message, Session session) {
        WebSocketClientInfo info = JacksonUtil.parseObject(message, WebSocketClientInfo.class);
        // 消息体不符合规则
        if (null == info || StringUtils.isNotEmpty(info.getClientId()) || StringUtils.isEmpty(info.getType())) {
            log.error("message 格式错误" + message);
            sendMessage("message 格式错误");
            return;
        }
        WebSocketPushEnum pushEnum =  WebSocketPushEnum.getEnum(info.getType());
        /* 来自WebSocket的心跳包，暂不进行打印或者处理 */
        if (!WebSocketPushEnum.HEART.equals(pushEnum)) {
            // 先移除掉之前的对象，避免重复添加到不同类型
            if (StringUtils.isNotEmpty(clientInfo.getType())  && !clientInfo.getType().equals(info.getType())  
                && ObjectUtils.isNotEmpty(getWebsocketSet())) {
                getWebsocketSet().remove(this);
            }
            log.info("用户" + clientInfo.getClientId() + "发送过来的消息为：" + message);
            boolean isSuccess = false;
            switch (pushEnum) {
                case USER:
                    // 用户类型，需解析订阅
                    isSuccess = handleUserPush(info);
                    break;
                case PARAM:
                    // 参数类型，需追加订阅
                    isSuccess = handleParamPush(info);
                    break;
                default:
                    //其他类型，直接替换订阅
                    isSuccess = handleOtherPush(info);
                    break;
            }
            if (isSuccess) {
                // 添加至map
                webSocketMap.get(info.getType()).add(this);
            }
        }
        sendMessage("success");
    }
    
    
    private boolean handleOtherPush(WebSocketClientInfo info) {
        clientInfo.getParamsSet().clear();
        clientInfo.getParamsSet().add(info.getParams());
        return true;
    }

    private boolean handleParamPush(WebSocketClientInfo info) {
        if(WebSocketPushEnum.INSTRUCTION.getType().equals(info.getType()) || info.getClearParams()) {
            clientInfo.getParamsSet().clear();
        }else {
            String[] parsms = info.getParams().split(SystemGlobalConstant.COMMA);
            if (null != parsms && parsms.length > 0) {
                clientInfo.getParamsSet().addAll(Arrays.asList(parsms));
                try{
                    final InfoWebSocket pushSocket = this;
                    CachedThreadPoolSingleton.getInstance().execute(()->{
                        pushLastParam(pushSocket,parsms);
                    });
                }catch (Exception e) {
                    log.info("首次推送参数数据失败",e);
                }
            }
        }
        return true;
    }

    private void pushLastParam(InfoWebSocket pushSocket, String[] parsms) {
        Map<Object, Object> paramMap =  ServiceUtil.util.redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID);
        for (int index = 0; index < parsms.length; index++) {
            String paramKey  = parsms[index];
            if(!pushSocket.getSession().isOpen()) {
                break;
            }
            Object dataObj = paramMap.get(paramKey);
            if(null != dataObj) {
                sendMessage(dataObj.toString());
            }
        }
    }

    private boolean handleUserPush(WebSocketClientInfo info) {
        try {
            SUser user = AuthUtil.getUserInfo(info.getParams());
            clientInfo.getParamsSet().add(user.getId().toString());
            log.info("{} 用户ID=====》》》{}", user.getNickname(),user.getId());
        } catch (Exception e) {
            log.error("token 错误 !!!!!!!!");
            sendMessage("token 错误 !!!!!!!!");
            return false;
        }
        return true;
    }

    /**
     * 发生错误时调用
     */
    @OnError
    public void onError(Session session, Throwable error) {
        error.printStackTrace();
        log.error("websocket出现错误,原因为" + error.getMessage());
    }

    /**
     * 推送信息到客户端
     * 
     * @param message
     *            信息内容
     */
    public void sendMessage(String message) {
        try {
            // 解决The remote endpoint was in state [TEXT_FULL_WRITING] which is an invalid
            // state for called method问题 避免同一Session被同时操作
            synchronized (this.session) {
                this.session.getBasicRemote().sendText(message);
            }
        } catch (IOException e) {
            log.error("WebSocket消息推送失败," + e);
        }
    }

    public static synchronized int getOnlineCount() {
        return OnlineCount.get();
    }

    public static synchronized void addOnlineCount() {
        OnlineCount.incrementAndGet(); // 在线数加1
    }

    public static synchronized void subOnlineCount() {
        OnlineCount.decrementAndGet(); // 在线数减1
    }

    public static void onMessage(List<WebSocketMessage> messageList) {
        WebSocketMessage checkMsg = messageList.get(0);
        for (InfoWebSocket infoWebSocket : webSocketMap.get(checkMsg.getType())) {
            for (int index = 0, msgLength = messageList.size(); index < msgLength; index++) {
                WebSocketMessage message = messageList.get(index);
                /*发送途中发现客户端断开连接,后面的直接跳过*/
                if(!infoWebSocket.getSession().isOpen()
                    || StringUtils.isEmpty(message.getContent())) {
                    break;
                }
                Set<String> paramSet = infoWebSocket.getClientInfo().getParamsSet();
                // 向所有客户端发送信息和 向订阅相关参数的客户端送信息
                if (ObjectUtils.isEmpty(message.getTargetSet())
                        || hasRetain(paramSet, message.getTargetSet())) {
                    infoWebSocket.sendMessage(message.getContent());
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

    public WebSocketClientInfo getClientInfo() {
        return clientInfo;
    }

    private CopyOnWriteArraySet<InfoWebSocket> getWebsocketSet() {
        return webSocketMap.get(this.clientInfo.getType());
    }

    public Session getSession() {
        return session;
    }
}
