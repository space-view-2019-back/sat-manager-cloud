package com.ht.cloud.netty.client;

import com.ht.cloud.model.entity.BProvider;
import com.ht.cloud.model.entity.BProviderTcp;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.netty.decoder.BytesToHexDecoder;
import com.ht.cloud.netty.handler.BaseClientHandler;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StrUtil;
import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.codec.DelimiterBasedFrameDecoder;
import io.netty.handler.codec.string.StringEncoder;
import io.netty.handler.timeout.IdleStateHandler;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.TimeUnit;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-07-23
 **/
@Slf4j
@Data
public class BaseClient {
    protected BProvider provider;
    protected BSatellite satellite;
    protected BProviderTcp providerTcp;

    protected Channel channel;
    protected Bootstrap bootstrap;
    protected ChannelHandler channelHandler;

    /**
     * 是否已经连接中断，防止连接中断时进行重试时不断连接失败导致的重复多次报警
     */
    protected boolean isConnectInterrupted = false;

    public BaseClient(BProviderTcp providerTcp) {
        this.providerTcp = providerTcp;
        this.channelHandler = new SimpleClientInitializer(this);
        /* 获取运营商信息 */
        Long providerId = providerTcp.getProviderId();
        this.provider = ServiceUtil.serviceUtil.providerService.getById(providerId);
        /* 获取卫星信息 */
        Long satelliteId = providerTcp.getSatelliteId();
        this.satellite = ServiceUtil.serviceUtil.satelliteService.getById(satelliteId);
    }

    /**
     * 连接TCP Server
     */
    public void connect() {
        EventLoopGroup workerGroup = new NioEventLoopGroup();
        String tcpDesc = this.providerTcp.getTcpDesc();
        try {
            bootstrap = new Bootstrap();
            bootstrap.group(workerGroup)
                    .channel(NioSocketChannel.class)
                    .handler(channelHandler);
            log.info("{}与TCPServer连接成功！", tcpDesc);
            this.doConnect();
        } catch (Exception e) {
            log.error(String.format("%s与TCPServer连接失败！", tcpDesc), e);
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

        ChannelFuture channelFuture = bootstrap.connect(this.providerTcp.getHost(), this.providerTcp.getPort());

        channelFuture.addListener((ChannelFutureListener) futureListener -> {
            if (channelFuture.isSuccess()) {
                this.channel = futureListener.channel();
                this.onConnectSuccess();
            } else {
                this.onConnectFail();
                log.info("{}与服务器连接失败，100毫秒后自动重连", this.providerTcp.getTcpDesc());
                futureListener.channel().eventLoop().schedule(this::doConnect, 100, TimeUnit.MILLISECONDS);
            }
        });
    }

    protected void onConnectSuccess() {
        this.isConnectInterrupted = false;
    }

    protected void onConnectFail() {
        if (!this.isConnectInterrupted) {
            log.info("{}与服务器连接失败，服务器异常！", this.providerTcp.getTcpDesc());
        }
        this.isConnectInterrupted = true;
    }

    protected class SimpleClientInitializer extends ChannelInitializer<SocketChannel> {
        private BaseClient client;

        public SimpleClientInitializer(BaseClient client) {
            this.client = client;
        }

        @Override
        protected void initChannel(SocketChannel socketChannel) {
            String splitHeader = "1ACFFC1D44";
            ByteBuf buf = Unpooled.copiedBuffer(HexUtil.hexToBytes(splitHeader));// 自定义拆包字符
            ChannelPipeline pipeline = socketChannel.pipeline();
            /* 若10s没有触发读，则调用userEventTriggered() */
            pipeline.addLast(new DelimiterBasedFrameDecoder(2048, buf)); // 自定义字符拆包，需放在最顶上 否则失效
            pipeline.addLast(new IdleStateHandler(10, 5, 0, TimeUnit.SECONDS));
            pipeline.addLast("encoder", new StringEncoder());
            pipeline.addLast("decoder", new BytesToHexDecoder());
            pipeline.addLast("handler", new BaseClientHandler(client) {
            });
        }
    }
}
