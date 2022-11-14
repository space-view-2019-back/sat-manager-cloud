package com.ht.cloud.udp;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.ht.cloud.vo.UdpConfig;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.InternetProtocolFamily;
import io.netty.channel.socket.nio.NioDatagramChannel;
import io.netty.handler.timeout.IdleStateHandler;
import io.netty.util.NetUtil;
import lombok.extern.slf4j.Slf4j;

import java.net.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Slf4j
public class UdpClient {

    private UdpConfig udpConfig;

    public UdpClient( UdpConfig udpConfig) {
        super();
        this.udpConfig = udpConfig;
    }

    public void start() {
        new Thread() {
            @Override
            public void run() {
                try {
                    startClient();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }.start();
    }

    private void startClient() {
        log.info("UDP {} 服务端启动", udpConfig.getServerPort());
        EventLoopGroup group = new NioEventLoopGroup();
        try{
            Bootstrap b = new Bootstrap();
            b.group(group)
                    .channel(NioDatagramChannel.class)
                    .option(ChannelOption.SO_BROADCAST,true)
                    .handler(new ChannelInitializer<NioDatagramChannel>() {
                        @Override
                        public void initChannel(NioDatagramChannel ch) throws Exception {
                            // TODO Auto-generated method stub
                            ChannelPipeline pipeline = ch.pipeline();
                            pipeline.addLast(new UdpClientHandler(udpConfig));
                        }
                    });
                b.bind(udpConfig.getServerPort()).sync().channel().closeFuture().await();
        }catch (Exception e){
            e.printStackTrace();
        } finally {
            group.shutdownGracefully();//优雅退出
        }
    }
}