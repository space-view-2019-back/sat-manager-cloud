package com.ht.cloud.netty.server;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.SatInfoGlobalConstant;
import com.ht.cloud.factory.netty.NettyServerFactory;
import com.ht.cloud.model.entity.BProvider;
import com.ht.cloud.model.entity.BProviderTcp;
import com.ht.cloud.model.enums.ProviderTcpTypeEnum;
import com.ht.cloud.netty.decoder.MessageDecoder;
import com.ht.cloud.netty.handler.BaseHandler;
import com.ht.cloud.netty.handler.instruction.BaseInstructionHandler;
import com.ht.cloud.netty.handler.receive.TelemetryReceiveHandler;
import com.ht.cloud.utils.CollectionUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StrUtil;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.string.StringEncoder;
import io.netty.handler.timeout.IdleStateHandler;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Slf4j
public class NettyServer {
    
    private Channel channel;
    
    private BProviderTcp serverInfo;

    private EventLoopGroup bossGroup;

    private EventLoopGroup workerGroup;

    public NettyServer(BProviderTcp serverInfo) {
        super();
        this.serverInfo = serverInfo;
        BProvider provider = new BProvider();
        BeanUtil.copyProperties(serverInfo.getProvider(),provider);
        serverInfo.setProvider(provider);
        ServiceUtil.instance.getTcpInfoMap().put(serverInfo.getHost()+ StrUtil.UNDERLINE+serverInfo.getPort(), serverInfo);
    }

    // 维护设备连接的map 用于推送消息
    private Map<String, Channel> channelMap = new HashMap<>();

    public synchronized void setChannel(String name, Channel channel) {
        this.channelMap.put(name, channel);
    }

    // 发送消息给下游设备
    public void writeMsg(String sendData) {
        Set<String> keySet = channelMap.keySet();
        if (CollectionUtil.isEmpty(keySet)) {
            log.error("未发现客户端链接");
            return;
        }
        Set<String> removeSet = new HashSet<>();
        for (String key : keySet) {
            try {
                Channel channel = channelMap.get(key);
                if (!channel.isActive()) {
                    removeSet.add(key);
                    log.error("链路失效{}", channel);
                    continue;
                }
                ByteBuf byteBuf = Unpooled.buffer();
                byteBuf.writeBytes(HexUtil.hexToBytes(sendData));
                channel.writeAndFlush(byteBuf);
                log.info("发送至客户端{}", channel);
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
        if(ObjectUtil.isNotNull(channel)){
            this.channel.close();
            this.bossGroup.shutdownGracefully();
            this.workerGroup.shutdownGracefully();
            clearLinkStatus();
        }
    }

    private void clearLinkStatus(){
        NettyServerFactory.removeServer(serverInfo.getId());
        String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, serverInfo.getProviderId());
        serverInfo.getSatelliteSet().forEach(item->{
            ServiceUtil.instance.getRedisService().hDel(linkKey, item.getId()+"@"+serverInfo.getType());
        });
    }
    
    public void start() {
        new Thread() {
            @Override
            public void run() {
                log.info("{} {}NettyServer 开始启动 {}:{}....", serverInfo.getProvider().getEnName(), serverInfo.getType().getDesc(), serverInfo.getHost(), serverInfo.getPort());
                try {
                    startServer();
                } catch (Exception e) {
                     e.printStackTrace();
                }
            }
        }.start();
    }
    
    public void startServer(){
        NettyServerFactory.putServer(serverInfo.getId(),this);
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
                    if (ProviderTcpTypeEnum.SEND_INSTRUCTION.equals(serverInfo.getType())) {
                        handler = new BaseInstructionHandler(serverInfo, server);
                    } else {
                        handler = new TelemetryReceiveHandler(serverInfo, server);
                    }
                    ChannelPipeline pipeline = socketChannel.pipeline();
                    // 解码器，接收的数据进行解码
                    pipeline.addLast("encoder", new StringEncoder());
                    pipeline.addLast("decoder", new MessageDecoder(serverInfo));
                    pipeline.addLast(
                        new IdleStateHandler(SatInfoGlobalConstant.PLAN_END_JUDGEMENT_TIME, 5, 0, TimeUnit.SECONDS));
                    pipeline.addLast("handler", handler);
                }
            });
        try {
            String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, serverInfo.getProviderId());
            serverInfo.getSatelliteSet().forEach(item->{
                ServiceUtil.instance.getRedisService().hSet(linkKey, item.getId()+"@"+serverInfo.getType(),"1");
            });
            ChannelFuture f = bootstrap.bind(serverInfo.getPort()).sync();
            channel = f.channel();
            channel.closeFuture().sync();
        } catch (InterruptedException e) {
            e.printStackTrace();
            clearLinkStatus();
        } finally {
            bossGroup.shutdownGracefully();
            workerGroup.shutdownGracefully();
        }
    }

}