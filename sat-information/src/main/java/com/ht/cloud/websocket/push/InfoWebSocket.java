package com.ht.cloud.websocket.push;

import java.io.IOException;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.atomic.AtomicInteger;

import javax.websocket.OnClose;
import javax.websocket.OnError;
import javax.websocket.OnMessage;
import javax.websocket.OnOpen;
import javax.websocket.Session;
import javax.websocket.server.PathParam;
import javax.websocket.server.ServerEndpoint;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.utils.JacksonUtil;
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
@Component
@ServerEndpoint(value = "/infoWebSocket/{clientId}", configurator = SatEndpointConfigure.class, subprotocols = { "chat",
		"" }) // "chat"是测试工具的子协议
@Scope("prototype")
public class InfoWebSocket {
	// 静态变量，用来记录当前在线连接数。应该把它设计成线程安全的。
	private static AtomicInteger OnlineCount = new AtomicInteger(0);

	// concurrent包的线程安全Set，用来存放每个客户端对应的infoWebSocket对象。
	private static CopyOnWriteArraySet<InfoWebSocket> webSocketSet = new CopyOnWriteArraySet<>();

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
			webSocketSet.add(this); // 加入set中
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
		WebSocketClientInfo info = JacksonUtil.parseObject(message, WebSocketClientInfo.class);
		// 消息体不符合规则
		if (null == info || StringUtils.isNotEmpty(info.getClientId())
				|| StringUtils.isEmpty(info.getType())) {
			log.error("message 格式错误" + message);
			sendMessage("message_format_error");
			return;
		}
		/* 来自WebSocket的心跳包，暂不进行打印或者处理 */
		if (!WebSocketPushEnum.HEART.getType().equals(info.getType())) {
			BeanUtils.copyProperties(info, clientInfo,"clientId");
			log.info("用户" + clientInfo.getClientId() + "发送过来的消息为：" + message);
			// 用户类型，这里需要把param 里的token解析为具体的ID
			if (WebSocketPushEnum.USER.getType().equals(info.getType())) {
				try {
					clientInfo.setParams(AuthUtil.getUserInfo(clientInfo.getParams()).getId().toString());
					log.info("用户ID=====》》》{}",clientInfo.getParams());
				}catch (Exception e) {
					log.error("token 错误 !!!!!!!!");
				}
			}
		}
	}
	
	/**
	 * 发生错误时调用
	 */
	@OnError
	public void onError(Session session, Throwable error) {
		log.error("websocket出现错误,原因为" + error.getMessage());
	}

	/**
	 * 推送信息到客户端
	 * 
	 * @param message 信息内容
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

	public static void onMessage(WebSocketMessage message) {
		log.info("websocket_push_msg => " + JacksonUtil.toJsonString(message));

		for (InfoWebSocket infoWebSocket : webSocketSet) {
			String clientParam = infoWebSocket.getClientInfo().getParams();
			//推送渠道一致
			if (infoWebSocket.getClientInfo().getType().equals(message.getType())) {
				//向所有客户端发送信息
				if(StringUtils.isEmpty(message.getTarget())) {
					infoWebSocket.sendMessage(message.getContent());
				//向订阅相关参数的客户端送信息
				}else if(StringUtils.isNotEmpty(clientParam)&& clientParam.contains(message.getTarget())) {
					infoWebSocket.sendMessage(message.getContent());
				}
			}
		}

	}

	public WebSocketClientInfo getClientInfo() {
		return clientInfo;
	}

}
