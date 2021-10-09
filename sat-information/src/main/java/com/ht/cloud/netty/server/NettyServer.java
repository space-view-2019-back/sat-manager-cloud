package com.ht.cloud.netty.server;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.SatInfoGlobalConstant;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.enums.ProviderTcpTypeEnum;
import com.ht.cloud.factory.netty.InstructionFactory;
import com.ht.cloud.netty.decoder.BytesToHexDecoder;
import com.ht.cloud.netty.handler.BaseHandler;
import com.ht.cloud.netty.handler.instruction.BaseInstructionHandler;
import com.ht.cloud.netty.handler.receive.BaseReceiveHandler;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.ServiceUtil;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.DelimiterBasedFrameDecoder;
import io.netty.handler.codec.string.StringEncoder;
import io.netty.handler.timeout.IdleStateHandler;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class NettyServer {
    
    private Channel channel;
    
    private BProviderTcp serverInfo;

    private EventLoopGroup bossGroup;

    private EventLoopGroup workerGroup;

    public NettyServer(BProviderTcp serverInfo) {
        super();
        this.serverInfo = serverInfo;
    }

    // 维护设备连接的map 用于推送消息
    private Map<String, Channel> channelMap = new HashMap<>();

    public synchronized void setChannel(String name, Channel channel) {
        this.channelMap.put(name, channel);
    }

    // 发送消息给下游设备
    public void writeMsg(String sendData) {
        log.info("writeMsg==>> {}",channelMap.keySet());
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
    public void close() {
        log.info("{} 服务关闭。。",serverInfo.getName());
        this.channel.close();
        this.bossGroup.shutdownGracefully();   
        this.workerGroup.shutdownGracefully();
        InstructionFactory.removeServer(serverInfo.getProviderId(),serverInfo.getSatelliteId(),serverInfo.getType());
        String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, serverInfo.getProviderId());
        ServiceUtil.util.redisService.hDel(linkKey, serverInfo.getSatelliteId()+"@"+serverInfo.getType()); 
    }
    
    public void start() {
        new Thread() {
            @Override
            public void run() {
                ProviderTcpTypeEnum tcpTypeEnum = ProviderTcpTypeEnum.getEnum(serverInfo.getType());
                log.info("{} {}NettyServer 开始启动 {}:{}....", serverInfo.getProvider().getEnName(), tcpTypeEnum.getDesc(), serverInfo.getHost(), serverInfo.getPort());
                try {
                    startServer(tcpTypeEnum);
                } catch (Exception e) {
                     e.printStackTrace();
                }
            }
        }.start();
    }
    
    public void startServer(ProviderTcpTypeEnum tcpTypeEnum) throws InterruptedException {
        InstructionFactory.putServer(serverInfo.getProviderId(),serverInfo.getSatelliteId(),serverInfo.getType(), this);
        this.bossGroup = new NioEventLoopGroup();
        this.workerGroup = new NioEventLoopGroup();
        ServerBootstrap bootstrap = new ServerBootstrap();
        NettyServer server = this;
        bootstrap.group(bossGroup, workerGroup).channel(NioServerSocketChannel.class)
            .childOption(ChannelOption.SO_KEEPALIVE, true).option(ChannelOption.SO_BACKLOG, 1024)
            .childHandler(new ChannelInitializer<SocketChannel>() {
                @Override
                protected void initChannel(SocketChannel socketChannel) throws Exception {
                    BaseHandler handler = null;
                    if (ProviderTcpTypeEnum.SEND_INSTRUCTION
                        .equals(tcpTypeEnum)) {
                        handler = new BaseInstructionHandler(serverInfo, server);
                    } else {
                        handler = new BaseReceiveHandler(serverInfo, server);
                    }
                    ChannelPipeline pipeline = socketChannel.pipeline();
                    // 解码器，接收的数据进行解码
                    String satHex = handler.getClient().getProviderFactory().getSatHex();
                    ByteBuf buf = Unpooled.copiedBuffer(HexUtil.hexToBytes(satHex));// 自定义拆包字符
                    pipeline.addLast(new DelimiterBasedFrameDecoder(10240, buf)); // 自定义字符拆包，需放在最顶上 否则失效
                    pipeline.addLast("encoder", new StringEncoder());
                    pipeline.addLast("decoder", new BytesToHexDecoder());
                    pipeline.addLast(
                        new IdleStateHandler(SatInfoGlobalConstant.PLAN_END_JUDGEMENT_TIME, 5, 0, TimeUnit.SECONDS));
                    pipeline.addLast("handler", handler);
                }
            });
        try {
            String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, serverInfo.getProviderId());
            ServiceUtil.util.redisService.hSet(linkKey, serverInfo.getSatelliteId()+"@"+serverInfo.getType(), "1"); 
            ChannelFuture f = bootstrap.bind(serverInfo.getPort()).sync();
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