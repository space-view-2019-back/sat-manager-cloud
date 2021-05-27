package com.ht.cloud.netty.handler;

import java.util.concurrent.TimeUnit;

import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.factory.netty.InstructionFactory;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.utils.HexUtil;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.EventLoop;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: SatManager
 * @description:
 * @author: JiachengLai
 * @create: 2020-01-14
 **/
@Slf4j
public abstract class BaseHandler extends SimpleChannelInboundHandler<String> {

    protected BaseClient client;
    protected String handlerDesc;
    protected BaseInstructionClient instructionClient;
    protected int timeCount;// 30s未发生通信断开重连计时

    public BaseHandler(BaseClient client, BaseInstructionClient instructionClient) {
        this.client = client;
        this.handlerDesc = client.getClientDesc();
        this.instructionClient = instructionClient;
    }

    public BaseHandler(BProviderTcp providerTcp) {
        this.client = new BaseClient(providerTcp);
    }

    @Override
    protected abstract void channelRead0(ChannelHandlerContext ctx, String msg);

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.error("Client,exceptionCaught");
        cause.printStackTrace();
    }

    @Override
    public void handlerAdded(ChannelHandlerContext ctx) throws Exception {
        // 服务端
        if (client.getProviderTcp().getIsServer()) {
            String instructionKey = InstructionFactory.getKey(getClient().getProvider().getId(),
                getClient().getProviderTcp().getSatelliteId());
            InstructionFactory.getServerInstance().put(instructionKey, ctx);
            log.error("{} handlerAdded ===>>>{}", instructionKey, ctx.channel().localAddress());
        }
    }

    @Override
    public void handlerRemoved(ChannelHandlerContext ctx) throws Exception {
        // 服务端
        if (client.getProviderTcp().getIsServer()) {
            String instructionKey = InstructionFactory.getKey(getClient().getProvider().getId(),
                getClient().getProviderTcp().getSatelliteId());
            InstructionFactory.getServerInstance().remove(instructionKey);
            log.error("{} handlerRemoved ===>>>{}", instructionKey, ctx.channel().localAddress());
        }
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt instanceof IdleStateEvent) {
            /* 发送心跳包 */
            IdleState state = ((IdleStateEvent)evt).state();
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
        // 客户端需要断线重连
        if (client.getProviderTcp().getIsServer()) {
            final EventLoop eventLoop = ctx.channel().eventLoop();
            eventLoop.schedule(() -> client.doConnect(), 100, TimeUnit.MILLISECONDS);
            super.channelInactive(ctx);
        }
    }

    protected void onWriterIdle(ChannelHandlerContext ctx) {
        ByteBuf byteBuf = Unpooled.buffer();
        byteBuf.writeBytes(HexUtil.hexToBytes(client.getProviderFactory().generateHeartBeatData()));
        ctx.writeAndFlush(byteBuf);
    }

    protected abstract void onReaderIdle(ChannelHandlerContext ctx);

    protected abstract void onAllIdle(ChannelHandlerContext ctx);

    public BaseClient getClient() {
        return client;
    }

}