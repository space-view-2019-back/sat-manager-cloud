package com.ht.cloud.tcp;


import cn.hutool.core.util.StrUtil;
import com.ht.cloud.util.HexUtil;
import com.ht.cloud.util.HttpUtil;
import com.ht.cloud.vo.TcpConfig;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.string.StringEncoder;
import io.netty.handler.logging.LogLevel;
import io.netty.handler.logging.LoggingHandler;
import io.netty.handler.timeout.IdleStateHandler;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Slf4j
public class NettyTcpServer {

    @Getter
    private TcpConfig tcpConfig;
    
    private Channel channel;

    private EventLoopGroup bossGroup;

    private EventLoopGroup workerGroup;

    public NettyTcpServer(TcpConfig tcpConfig) {
        super();
        this.tcpConfig = tcpConfig;
    }

    // 维护设备连接的map 用于推送消息
    private Map<String, Channel> channelMap = new HashMap<>();

    public synchronized void setChannel(String name, Channel channel) {
        this.channelMap.put(name, channel);
    }

    public synchronized void removeChannel(String name) {
        this.channelMap.remove(name);
    }

    // 发送消息给下游设备
    public void writeMsg(String sendData) {
        log.info("数据转发 {}==》{}",tcpConfig.getName(),sendData);
        if(StrUtil.isEmpty(sendData)){
            return;
        }
        Set<String> keySet = channelMap.keySet();
        Set<String> removeSet = new HashSet<>();
        for (String key : keySet) {
            try {
                Channel channel = channelMap.get(key);
                if (!channel.isActive()) {
                    removeSet.add(key);
                    continue;
                }
                ByteBuf byteBuf = Unpooled.buffer();
                byteBuf.writeBytes(HexUtil.hexToBytes(sendData));
                channel.writeAndFlush(byteBuf);
            } catch (Exception e) {
                log.error(e.getMessage(), e);
            }
        }
        if(!removeSet.isEmpty()) {
            for (String setKey : removeSet) {
                channelMap.remove(setKey);
            }
        }
    }

    public void start() {
        new Thread() {
            @Override
            public void run() {
                try {
                    startServer();
                } catch (Exception e) {
                     e.printStackTrace();
                }
            }
        }.start();
    }
    
    public void startServer() {
        log.info("{} #{}服务端启动 {}",tcpConfig.getName(),tcpConfig.getCatalogNumber(),tcpConfig.getPort());
        this.bossGroup = new NioEventLoopGroup();
        this.workerGroup = new NioEventLoopGroup();
        ServerBootstrap bootstrap = new ServerBootstrap();
        NettyTcpServer server = this;
        bootstrap.group(bossGroup, workerGroup).channel(NioServerSocketChannel.class)
            .childOption(ChannelOption.SO_KEEPALIVE, true).option(ChannelOption.SO_BACKLOG, 1024)
            .childHandler(new ChannelInitializer<SocketChannel>() {
                @Override
                protected void initChannel(SocketChannel socketChannel) throws Exception {
                    ChannelPipeline pipeline = socketChannel.pipeline();
                    // 解码器，接收的数据进行解码
                    pipeline.addLast("encoder", new StringEncoder());
                    pipeline.addLast("decoder", new StringEncoder());
                    pipeline.addLast("handler", new TcpServerHandler(server));
                }
            });
        try {
            ChannelFuture f = bootstrap.bind(tcpConfig.getPort()).sync();
            channel = f.channel();
            channel.closeFuture().sync();
        } catch (InterruptedException e) {
            e.printStackTrace();
        } finally {
            bossGroup.shutdownGracefully();
            workerGroup.shutdownGracefully();
        }
    }

}