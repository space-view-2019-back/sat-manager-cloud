package com.ht.cloud.netty.handler;

import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.EventLoop;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import io.netty.util.CharsetUtil;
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
    protected BaseInstructionClient instructionClient;
    protected int timeCount;// 30s未发生通信断开重连计时
    
    public BaseClientHandler(BaseClient client,BaseInstructionClient instructionClient) {
        this.client = client;
        this.handlerDesc = client.getClientDesc();
        this.instructionClient = instructionClient;
    }
    
    @Override
    protected abstract void channelRead0(ChannelHandlerContext ctx, String msg);

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.error("Client,exceptionCaught");
        cause.printStackTrace();
    }
    
    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt instanceof IdleStateEvent) {
            /* 发送心跳包 */
            IdleState state = ((IdleStateEvent) evt).state();
            switch (state) {
                case READER_IDLE:
                    this.onReaderIdle(ctx);
                    break;
                case WRITER_IDLE:
                    this.onWriterIdle(ctx);
                    break;
                case ALL_IDLE:
                    this.onAllIdle(ctx);
                    break;
                default:
            }
        } else {
            super.userEventTriggered(ctx, evt);
        }
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        /* 运行中断线重连 */
        final EventLoop eventLoop = ctx.channel().eventLoop();
        eventLoop.schedule(() -> client.doConnect(), 100, TimeUnit.MILLISECONDS);
        super.channelInactive(ctx);
    }
    
    protected void onWriterIdle(ChannelHandlerContext ctx) {
        ByteBuf byteBuf = Unpooled.copiedBuffer("1", CharsetUtil.UTF_8);
        ByteBuf HEARTBEAT_SEQUENCE = Unpooled.unreleasableBuffer(byteBuf);
        ctx.writeAndFlush(HEARTBEAT_SEQUENCE.duplicate());
    }

    protected abstract void onReaderIdle(ChannelHandlerContext ctx);

    protected abstract void onAllIdle(ChannelHandlerContext ctx);
}