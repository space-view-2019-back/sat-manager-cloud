package com.ht.info.netty.handler;

import com.ht.info.netty.client.BaseClient;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.EventLoop;
import io.netty.channel.SimpleChannelInboundHandler;
import lombok.extern.log4j.Log4j;

import java.util.concurrent.TimeUnit;

/**
 * @program: SatManager
 * @description:
 * @author: JiachengLai
 * @create: 2020-01-14
 **/
@Log4j
public abstract class BaseClientHandler extends SimpleChannelInboundHandler<String> {
    protected BaseClient client;
    protected String handlerDesc;

    public BaseClientHandler(BaseClient client, String handlerDesc) {
        this.client = client;
        this.handlerDesc = handlerDesc;
    }

    @Override
    protected abstract void channelRead0(ChannelHandlerContext ctx, String msg);

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.error("Client,exceptionCaught");
        cause.printStackTrace();
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        /* 运行中断线重连 */
        final EventLoop eventLoop = ctx.channel().eventLoop();
        eventLoop.schedule(() -> client.doConnect(), 100, TimeUnit.MILLISECONDS);
        super.channelInactive(ctx);
    }

    protected abstract void onReaderIdle(ChannelHandlerContext ctx);

    protected abstract void onWriterIdle(ChannelHandlerContext ctx);

    protected abstract void onAllIdle(ChannelHandlerContext ctx);
}