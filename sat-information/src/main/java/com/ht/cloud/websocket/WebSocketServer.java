 package com.ht.cloud.websocket;

import java.net.InetSocketAddress;

import com.ht.cloud.factory.CachedThreadPoolSingleton;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.ChannelFuture;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.logging.LogLevel;
import io.netty.handler.logging.LoggingHandler;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class WebSocketServer {
    
     public static void start(int port){
         CachedThreadPoolSingleton.getInstance().execute(()->{
             log.info("WebSocketServer 启动，端口号{}",port);
             EventLoopGroup bossGroup = new NioEventLoopGroup();
             EventLoopGroup wokerGroup = new NioEventLoopGroup();
             try{
                 ServerBootstrap serverBootstrap = new ServerBootstrap();
                 serverBootstrap.group(bossGroup,wokerGroup).channel(NioServerSocketChannel.class)
                         .handler(new LoggingHandler(LogLevel.ERROR))
                         .childHandler(new WebSocketChannelInitializer());
                 ChannelFuture channelFuture = serverBootstrap.bind(new InetSocketAddress(port)).sync();
                 channelFuture.channel().closeFuture().sync();
             }catch (Exception e) {
               log.error(e.getMessage(),e);
             } finally {
                 bossGroup.shutdownGracefully();
                 wokerGroup.shutdownGracefully();
             }
         });
     }
     
}
