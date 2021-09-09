package com.ht.cloud.netty.handler;

import java.util.concurrent.TimeUnit;

import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.enums.ProviderTcpTypeEnum;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.JacksonUtil;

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
    protected int timeCount;// 30s未发生通信断开重连计时
    
    public BaseHandler(BaseClient client) {
        this.client = client;
        this.handlerDesc = client.getClientDesc();
    }

    public BaseHandler(BProviderTcp providerTcp) {
        this.client = new BaseClient(providerTcp);
    }

    @Override
    protected abstract void channelRead0(ChannelHandlerContext ctx, String msg);

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        try {
        	log.error("{} {} ####{}  ==>>>  Client,exceptionCaught #{}, ",client.getProvider().getName()
             		,client.getProviderTcp().getSatellite().getCnName(),ProviderTcpTypeEnum.getEnum(client.getProviderTcp().getType()).getDesc(),cause.getMessage());
            log.info("Throwable  ==>>>　　{}",JacksonUtil.toJsonString(cause));
            if(!client.getProviderTcp().getIsServer()) {
                ctx.disconnect();
            }
        }catch (Exception e) {
        	log.error("disconnect error",e);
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
        if (!client.getProviderTcp().getIsServer()) {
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