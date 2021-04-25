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

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.WebSocketTransVo;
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
@ServerEndpoint(value = "/infoWebSocket/{userIp}", configurator = SatEndpointConfigure.class, subprotocols = { "chat",
		"" })//"chat"是测试工具的子协议
@Scope("prototype")
public class InfoWebSocket {
	// 静态变量，用来记录当前在线连接数。应该把它设计成线程安全的。
	private static AtomicInteger OnlineCount = new AtomicInteger(0);

	// concurrent包的线程安全Set，用来存放每个客户端对应的infoWebSocket对象。
	private static CopyOnWriteArraySet<InfoWebSocket> webSocketSet = new CopyOnWriteArraySet<>();

	// 与某个客户端的连接会话，需要通过它来给客户端发送数据
	private Session session;

	/* 对应的UserId */
	private String userId;

	/* 当前订阅参数 */
	private String params;

	/**
	 * 连接建立成功调用的方法
	 */
	@OnOpen
	public void onOpen(@PathParam("userIp") String userId, Session session) {
		if (StringUtils.isNotEmpty(userId)) {
			log.info("新客户端连入，用户id：" + userId);
			this.session = session;
			this.setUserId(userId);
			webSocketSet.add(this); // 加入set中
			addOnlineCount(); // 在线数加1
			sendMessage(userId + "连接成功，当前在线人数为：" + getOnlineCount());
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
		WebSocketTransVo vo = JacksonUtil.parseObject(message, WebSocketTransVo.class);
		if (null == vo) {
			log.error("message 格式错误" + message);
			sendMessage("message_format_error");
			return;
		}
		// 参数变更通知
		if ("changeParam".equals(vo.getType())) {
			setParams(vo.getParams());
			log.info("用户" + userId + "发送过来的消息为：" + message);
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
			// 解决The remote endpoint was in state [TEXT_FULL_WRITING] which is an invalid
			// state for called method问题 避免同一Session被同时操作
			synchronized (this.session) {
				this.session.getBasicRemote().sendText(message);
			}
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
	 * 给固定，且已经订阅了对应卫星的渠道，发送消息
	 */
	public static void sendNormalInfo(WebSocketMessage message) {
		for (InfoWebSocket infoWebSocket : webSocketSet) {
			//渠道一致
			if (infoWebSocket.getUserId().equals(message.getUserId())) {
				//给匹配渠道ID发消息
				if(ObjectUtils.isEmpty(message.getSatelliteId())) {
					infoWebSocket.sendMessage(message.getContent());
				}else {
					//给对应的卫星发信息
					if(message.getSatelliteId().toString().equals(infoWebSocket.getParams())) {
						infoWebSocket.sendMessage(message.getContent());
					}
				}
			}
		}
	}

	/**
	 * 群发遥测消息
	 */
	public static void sendParamsToSatManager(WebSocketMessage message) {
		BParamData param = JacksonUtil.parseObject(message.getContent(), BParamData.class);
		for (InfoWebSocket infoWebSocket : webSocketSet) {
			// 对应所属卫星，并且选择的参数不能为空
			if (StringUtils.isNotEmpty(infoWebSocket.getParams())
					&& infoWebSocket.getParams().contains(param.getParamId().toString())) {
				infoWebSocket.sendMessage(message.getContent());
			}
		}
	}

	public String getUserId() {
		return userId;
	}

	public void setUserId(String userId) {
		this.userId = userId;
	}

	public static synchronized int getOnlineCount() {
		return OnlineCount.get();
	}

	public String getParams() {
		return params;
	}

	public void setParams(String params) {
		this.params = params;
	}

	public static synchronized void addOnlineCount() {
		OnlineCount.incrementAndGet(); // 在线数加1
	}

	public static synchronized void subOnlineCount() {
		OnlineCount.decrementAndGet(); // 在线数减1
	}

	public static void onMessage(WebSocketMessage message) {
		try {
			log.info("websocket_push_msg => "+JacksonUtil.toJsonString(message));
			switch (WebSocketPushEnum.getEtyByType(message.getType())) {
			case ALL:
				sendInfo(message.getContent());
				break;
			case USER_ID:
				sendNormalInfo(message);
				break;
			default:
				sendParamsToSatManager(message);
				break;
			} 
		} catch (Exception e) {
			log.error(e.getMessage());
		}

	}

}
