 package com.ht.cloud.websocket;

 import java.util.Arrays;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.vo.WebSocketClientInfo;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import lombok.extern.slf4j.Slf4j;

 @Slf4j
 public class TextWebSocketFrameHandler extends SimpleChannelInboundHandler<TextWebSocketFrame>{
     // 客户端连接信息
     private WebSocketClientInfo clientInfo;
     
     //读到客户端的内容并且向客户端去写内容
     @Override
     protected void channelRead0(ChannelHandlerContext ctx, TextWebSocketFrame msg) throws Exception {
         String message = msg.text();
         WebSocketClientInfo info = JacksonUtil.parseObject(message, WebSocketClientInfo.class);
         // 消息体不符合规则
         if (null == info || StringUtils.isNotEmpty(info.getClientId()) || StringUtils.isEmpty(info.getType())) {
             log.error("message 格式错误" + message);
             WebSocketSession.sendMessage(ctx.channel(),"message 格式错误");
             return;
         }
         WebSocketPushEnum pushEnum =  WebSocketPushEnum.getEnum(info.getType());
         /* 来自WebSocket的心跳包，暂不进行打印或者处理 */
         if (!WebSocketPushEnum.HEART.equals(pushEnum)) {
             // 先移除掉之前的对象，避免重复添加到不同类型
             if (StringUtils.isNotEmpty(clientInfo.getType())  
                 && !clientInfo.getType().equals(info.getType())) {
//                 CopyOnWriteArraySet<Channel> channelMap = WebSocketSession.getWebSocketMap().get(clientInfo.getType());
//                 for (Channel channel : channelMap) {
//                    if(channel.id().asLongText().equals(ctx.channel().id().asLongText())) {
//                        channelMap.remove(channel);
//                    }
//                 }
                 WebSocketSession.getWebSocketMap().get(clientInfo.getType()).remove(clientInfo);
             }
//             log.info("用户" + clientInfo.getClientId() + "发送过来的消息为：" + message);
             boolean isSuccess = false;
             switch (pushEnum) {
                 case USER:
                     // 用户类型，需解析订阅
                     isSuccess = handleUserPush(info,ctx.channel());
                     break;
                 case PARAM:
                     // 参数类型，需追加订阅
                     isSuccess = handleParamPush(info,ctx.channel());
                     break;
                 default:
                     //其他类型，直接替换订阅
                     isSuccess = handleOtherPush(info);
                     break;
             }
             if (isSuccess) {
                 // 添加至map
                 WebSocketSession.getWebSocketMap().get(info.getType()).add(clientInfo);
             }
         }
         clientInfo.resetChannel(ctx.channel());
         WebSocketSession.sendMessage(ctx.channel(),"success");
     }
     
     
     private boolean handleOtherPush(WebSocketClientInfo info) {
         clientInfo.getParamsSet().clear();
         clientInfo.getParamsSet().add(info.getParams());
         return true;
     }

     private boolean handleParamPush(WebSocketClientInfo info,Channel channel) {
         if(WebSocketPushEnum.INSTRUCTION.getType().equals(info.getType()) || info.getClearParams()) {
             clientInfo.getParamsSet().clear();
         }else {
             String[] parsms = info.getParams().split(SystemGlobalConstant.COMMA);
             if (null != parsms && parsms.length > 0) {
                 clientInfo.getParamsSet().addAll(Arrays.asList(parsms));
                 try{
                     CachedThreadPoolSingleton.getInstance().execute(()->{
                         pushLastParam(channel,parsms);
                     });
                 }catch (Exception e) {
                     log.info("首次推送参数数据失败",e);
                 }
             }
         }
         return true;
     }

     private void pushLastParam(Channel channel, String[] parsms) {
         Map<Object, Object> paramMap =  ServiceUtil.util.redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID);
         for (int index = 0; index < parsms.length; index++) {
             String paramKey  = parsms[index];
             if(!channel.isActive()) {
                 break;
             }
             Object dataObj = paramMap.get(paramKey);
             if(null != dataObj) {
                 WebSocketSession.sendMessage(channel,dataObj.toString());
             }
         }
     }

     private boolean handleUserPush(WebSocketClientInfo info,Channel channel) {
         try {
             SUser user = AuthUtil.getUserInfo(info.getParams());
             clientInfo.getParamsSet().add(user.getId().toString());
//             log.info("{} 用户ID=====》》》{}", user.getNickname(),user.getId());
         } catch (Exception e) {
             log.error("token 错误 !!!!!!!!");
             WebSocketSession.sendMessage(channel,"token 错误 !!!!!!!!");
             return false;
         }
         return true;
     }


     //每个channel都有一个唯一的id值
     @Override
     public void handlerAdded(ChannelHandlerContext ctx) throws Exception {
         clientInfo = new WebSocketClientInfo(ctx.channel());
     }

     @Override
     public void handlerRemoved(ChannelHandlerContext ctx) throws Exception {
         WebSocketSession.getWebSocketMap().get(clientInfo.getType()).remove(clientInfo);
     }

     @Override
     public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
         log.info(cause.getMessage(),cause);
         clientInfo.resetChannel(ctx.channel());
         WebSocketSession.getWebSocketMap().get(clientInfo.getType()).remove(clientInfo);
         ctx.close();
     }
 }