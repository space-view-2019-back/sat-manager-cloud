package com.ht.info.websocket.push;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import com.alibaba.fastjson.JSON;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.info.vo.WebSocketTransVo;
import com.ht.info.websocket.config.SatEndpointConfigure;

import lombok.extern.slf4j.Slf4j;

/**
 * @program: SatManager
 * @description: 配置WebSocket的各个监听方法
 * @author: JiachengLai
 * @create: 2019-12-26
 **/

@Slf4j
@Component
@ServerEndpoint(value = "/infoWebSocket/{userIp}", configurator = SatEndpointConfigure.class)
@RocketMQMessageListener(topic =RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG,consumerGroup = RocketMQGlobalConstant.CONSUMER_WEBSOCKET_PUSH_MSG_GROUP)
@Scope("prototype")
public class InfoWebSocket implements RocketMQListener<WebSocketMessage>{
    // 静态变量，用来记录当前在线连接数。应该把它设计成线程安全的。
    private static final AtomicInteger OnlineCount = new AtomicInteger(0);

    // concurrent包的线程安全Set，用来存放每个客户端对应的infoWebSocket对象。
    private static CopyOnWriteArraySet<InfoWebSocket> webSocketSet = new CopyOnWriteArraySet<>();

    // 与某个客户端的连接会话，需要通过它来给客户端发送数据
    private Session session;

    /* 对应的UserId */
    private String userId;
    
    /* 当前订阅参数 */
//    private List<BParam> bodyList;
    private List<String> bodyList;
    
    /**
     * 连接建立成功调用的方法
     */
    @OnOpen
    public void onOpen(@PathParam("userIp") String userId, Session session) {
        log.info("新客户端连入，用户id：" + userId);
        this.session = session;
        this.setUserId(userId);
        webSocketSet.add(this); // 加入set中
        addOnlineCount(); // 在线数加1
        if (userId != null) {
            List<String> totalPushMsgs = new ArrayList<>();
            totalPushMsgs.add(userId + "连接成功，当前在线人数为：" + getOnlineCount());

            if (totalPushMsgs != null && !totalPushMsgs.isEmpty()) {
                totalPushMsgs.forEach(e -> sendMessage(e));
            }
        }

    }

    /**
     * 连接关闭调用的方法
     */
    @OnClose
    public void onClose() {
        log.info("一个客户端关闭连接");
        webSocketSet.remove(this); // 从set中删除
        subOnlineCount(); // 在线数减1
    }

    /**
     * 收到客户端消息后调用的方法
     *
     * @param message 客户端发送过来的消息
     */
    @OnMessage
    public void onMessage(String message, Session session) {
    	WebSocketTransVo vo  =  JacksonUtil.parseObject(message, WebSocketTransVo.class);
    	if(null == vo) {
			log.error("message 格式错误");
			sendMessage("message_format_error");
			return;
		}
    	 // 参数变更通知 
    	if("changeParam".equals(vo.getType())) {
//        	List<BParam> addList = new LinkedList<>();
//        	for (String paraCode : vo.getParam().split(",")) {
//        		BParam addEty = new BParam();
//        		addEty.setParaCode(paraCode);
//        		addList.add(addEty);
//			}
//        	setBodyList(addList);
    		setBodyList(Arrays.asList(vo.getParam().split(",")));
    		log.info("用户"+userId+"发送过来的消息为：" + message);
    	}
        /* 来自WebSocket的心跳包或其他消息，暂不进行打印或者处理 */
    }

    /**
     * 发生错误时调用
     */
    @OnError
    public void onError(Session session, Throwable error) {
        log.error("websocket出现错误,原因为" + error.getMessage());
    }

    public void sendMessage(String message) {
        try {
            // 解决The remote endpoint was in state [TEXT_FULL_WRITING] which is an invalid state for called method问题 避免同一Session被同时操作
            synchronized (this.session) {
                this.session.getBasicRemote().sendText(message);
            }
            // log.info("推送消息成功，消息为：" + message);
        } catch (IOException e) {
            log.error("WebSocket消息推送失败," + e);
        }
    }

    /**
     * 群发自定义消息
     */
    public static void sendInfo(String message) {
        for (InfoWebSocket infoWebSocket : webSocketSet) {
            infoWebSocket.sendMessage(message);
        }
    }

    /**
     * 群发遥测消息
     */
    public static void sendNormalInfo(String message, String userId) {
        for (InfoWebSocket infoWebSocket : webSocketSet) {
            if (infoWebSocket.getUserId().equals(userId)) {
                infoWebSocket.sendMessage(message);
            }
        }
    }

    /**
     * 群发遥测消息
     */
    public static void sendParamsToSatManager(BParamData param) {
        for (InfoWebSocket infoWebSocket : webSocketSet) {
        	//对应所属卫星，并且选择的参数不能为空
            if(!ObjectUtils.isEmpty(infoWebSocket.getBodyList())
//            		&& !ObjectUtils.isEmpty(infoWebSocket.getBodyList())
            		&& infoWebSocket.getBodyList().contains(param.getParamId().toString())) {
            	CachedThreadPoolSingleton.getInstance().execute(() -> {
            	infoWebSocket.sendMessage(JacksonUtil.toJsonString(param));
//                    List<BParam> bodyList = infoWebSocket.getBodyList();
//                    //这里比较耗时，去除未选择参数
//                	bodyList.retainAll(paramList);
//                	infoWebSocket.sendMessage(JacksonUtil.toJsonString(bodyList));
            	});
            }
        }
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }


//	public List<BParam> getBodyList() {
//		return bodyList;
//	}
//
//	public void setBodyList(List<BParam> bodyList) {
//		this.bodyList = bodyList;
//	}

	public List<String> getBodyList() {
		return bodyList;
	}

	public void setBodyList(List<String> bodyList) {
		this.bodyList = bodyList;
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

	@Override
	public void onMessage(WebSocketMessage message) {
		log.info("websocket_push_msg => "+JSON.toJSONString(message));
		if(WebSocketPushEnum.ALL.getType().equals(message.getType())) {
			sendInfo(message.getContent());
		}else if(WebSocketPushEnum.USER_ID.getType().equals(message.getType())) {
			sendNormalInfo(message.getContent(), message.getUserId());
		}else {
//			List<BParam> paramList = JacksonUtil.parseObject(message.getContent(), new TypeReference<List<BParam>>() {});
			BParamData param = JacksonUtil.parseObject(message.getContent(), BParamData.class);
			sendParamsToSatManager(param);
		}
	}
	
}
