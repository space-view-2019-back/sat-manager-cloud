package com.ht.info.netty.client;

import java.util.concurrent.TimeUnit;

import com.ht.info.constant.RedisGlobalConstant;
import com.ht.info.enums.DingTalkLogEnum;
import com.ht.info.utils.DBUtil;
import com.ht.info.utils.HexUtil;
import com.ht.info.vo.DingTalkMessage;

import cn.hutool.core.util.StrUtil;
import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandler;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioSocketChannel;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: SatManager
 * @description:
 * @author: JiachengLai
 * @create: 2020-01-14
 **/
@Slf4j
public class BaseClient {
    protected String host;
    protected int port;
    protected Channel channel;
    protected Bootstrap bootstrap;
    protected ChannelHandler handler;
    protected String clientDesc;
    protected int curSatelliteId;
    private boolean isConnectInterrupted = false;
    private int connectFailTimes = 0;

    public BaseClient(String host, int port, int satelliteId,String clientDesc) {
        this.host = host;
        this.port = port;
        this.curSatelliteId = satelliteId;
        this.clientDesc = clientDesc;
    }

    public void connect() {
        EventLoopGroup workerGroup = new NioEventLoopGroup();
        try {
            bootstrap = new Bootstrap();
            bootstrap.group(workerGroup).channel(NioSocketChannel.class)
                    .handler(handler);
            this.doConnect();
        } catch (Exception e) {
            log.error(clientDesc + "msg", e);
        }
    }

    /**
     * 先断线后重连
     */
    public void reconnect() {
        this.channel.disconnect();
        /* 断线后自动会去调用 channelInactive 方法断线重连 */
    }

    /**
     * 发送数据
     */
    public void sendData(String msg) {
        if (StrUtil.isBlank(msg)) {
            return;
        }
        ByteBuf buf = Unpooled.buffer();//netty需要用ByteBuf传输
        buf.writeBytes(HexUtil.hexToBytes(msg));
        channel.writeAndFlush(buf);
    }

    /**
     * 服务器连接与断线重连
     */
    public void doConnect() {
        if (channel != null && channel.isActive()) {
            return;
        }
        ChannelFuture channelFuture = bootstrap.connect(host, port);

        channelFuture.addListener((ChannelFutureListener) futureListener -> {
            if (channelFuture.isSuccess()) {
                this.channel = futureListener.channel();
                this.onConnectSuccess();
            } else {
                this.onConnectFail();
                log.info(clientDesc + "与服务器连接失败，100毫秒后自动重连");
                futureListener.channel().eventLoop().schedule(this::doConnect, 100, TimeUnit.MILLISECONDS);
            }
        });
    }

    protected void onConnectSuccess() {
        /* 若为一定时间未收到消息程序自动与服务器断开重连则不提示消息 */
    	String checkKey = String.format(RedisGlobalConstant.NETTY_CLIENT_DISABLE_LOG_FLAG_KEY, this.clientDesc);
    	Object checkVal = DBUtil.dBUtil.redisTemplate.opsForValue().get(checkKey);
    	if (null == checkVal
                || !Boolean.valueOf(checkVal.toString())) {
    		String info = clientDesc + ",成功与服务器连接 "+ this.host+" : "+this.port;
            log.info(info);
    	}
    	String redisKey = String.format(RedisGlobalConstant.SAT_INFORMATION_SERVER_LOCK_KEY, clientDesc);
        //避免实际启动服务的数量和数据库配置的数量不一致
		DBUtil.dBUtil.redisTemplate.opsForValue().set(redisKey, clientDesc,30,TimeUnit.SECONDS);
    	DBUtil.dBUtil.redisTemplate.opsForValue().set(checkKey, false);
        this.isConnectInterrupted = false;
    }

    protected void onConnectFail() {
    	connectFailTimes ++;
    	//首次连接失败 或者连接次数超过10次，仍未连接成功
    	log.info(clientDesc +" 尝试连接次数==>>" +connectFailTimes);
        if (!isConnectInterrupted
        		|| connectFailTimes > 10) {
           DingTalkMessage msg = new DingTalkMessage(curSatelliteId,clientDesc, "温馨提示：" + clientDesc + "与服务器连接失败，服务器异常! ", DingTalkLogEnum.SERVICE_DISCONNECT.getValue());
           msg.setLevel(1);
           DBUtil.dBUtil.dingTalkRobotService.sendDingTalkMessage(msg);
           connectFailTimes = 0;
        }
        this.isConnectInterrupted = true;
    }
}
