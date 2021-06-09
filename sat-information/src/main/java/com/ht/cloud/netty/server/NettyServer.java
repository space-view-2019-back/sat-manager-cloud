package com.ht.cloud.netty.server;

import java.util.concurrent.TimeUnit;

import com.ht.cloud.constant.SatInfoGlobalConstant;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.enums.ProviderTcpTypeEnum;
import com.ht.cloud.netty.decoder.BytesToHexDecoder;
import com.ht.cloud.netty.handler.BaseHandler;
import com.ht.cloud.netty.handler.instruction.BaseInstructionHandler;
import com.ht.cloud.netty.handler.receive.BaseReceiveHandler;
import com.ht.cloud.utils.HexUtil;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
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

public class NettyServer {

    public static void initServer(BProviderTcp providerTcp) throws InterruptedException {
        // 启动服务端
        ServerBootstrap server = new ServerBootstrap();
        EventLoopGroup parentGroup = new NioEventLoopGroup();
        EventLoopGroup childGroup = new NioEventLoopGroup();
        // 第1步定义两个线程组，用来处理客户端通道的accept和读写事件
        server.group(parentGroup, childGroup);
        // 用来初始化服务端可连接队列
        server.option(ChannelOption.SO_BACKLOG, 32);
        // 第2步绑定服务端通道
        server.channel(NioServerSocketChannel.class);
        // 第3步绑定handler，处理读写事件，ChannelInitializer是给通道初始化
        server.childHandler(new ChannelInitializer<SocketChannel>() {
            @Override
            protected void initChannel(SocketChannel ch) throws Exception {
                BaseHandler handler = null;
                if (ProviderTcpTypeEnum.SEND_INSTRUCTION.equals(ProviderTcpTypeEnum.getEnum(providerTcp.getType()))) {
                    handler = new BaseInstructionHandler(providerTcp);
                } else {
                    handler = new BaseReceiveHandler(providerTcp);
                }
                ChannelPipeline pipeline = ch.pipeline();
                // 解码器，接收的数据进行解码
                String satHex = handler.getClient().getProviderFactory().getPramaValHex(
                    HexUtil.toFixedLengthHexString(Long.valueOf(providerTcp.getSatellite().getCatalogNumber()),
                        handler.getClient().getProviderFactory().getSatelliteConfig().getCodeLength()));
                ByteBuf buf = Unpooled.copiedBuffer(HexUtil.hexToBytes(satHex));// 自定义拆包字符
                pipeline.addLast(new DelimiterBasedFrameDecoder(10240, buf)); // 自定义字符拆包，需放在最顶上 否则失效
                pipeline.addLast("encoder", new StringEncoder());
                pipeline.addLast("decoder", new BytesToHexDecoder());
                pipeline.addLast(
                    new IdleStateHandler(SatInfoGlobalConstant.PLAN_END_JUDGEMENT_TIME, 5, 0, TimeUnit.SECONDS));
                pipeline.addLast("handler", handler);
            }
        });
        // 第4步绑定端口
        ChannelFuture future = server.bind(providerTcp.getPort()).sync();
        // 当通道关闭了，就继续往下走
        future.channel().closeFuture().sync();
    }

}