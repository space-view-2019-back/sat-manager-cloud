package com.ht.cloud.netty.client;

import java.util.concurrent.TimeUnit;

import com.ht.cloud.constant.SatInfoGlobalConstant;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.netty.decoder.BytesToHexDecoder;
import com.ht.cloud.netty.handler.instruction.BaseInstructionHandler;
import com.ht.cloud.netty.handler.receive.BaseReceiveHandler;
import com.ht.cloud.utils.HexUtil;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.codec.DelimiterBasedFrameDecoder;
import io.netty.handler.codec.string.StringEncoder;
import io.netty.handler.timeout.IdleStateHandler;

public class BaseClientInitialize extends ChannelInitializer<SocketChannel> {

    private BaseClient client;

    private BaseInstructionClient instructionClient;

    public BaseClientInitialize(BaseClient client, BaseInstructionClient instructionClient) {
        this.client = client;
        this.instructionClient = instructionClient;
    }

    @Override
    protected void initChannel(SocketChannel socketChannel) {
        String satHex =
            HexUtil.toFixedLengthHexString(Long.valueOf(client.getProviderFactory().getSatellite().getCatalogNumber()),
                client.getProviderFactory().getSatelliteConfig().getCodeLength());
        ByteBuf buf = Unpooled.copiedBuffer(HexUtil.hexToBytes(satHex));// 自定义拆包字符
        ChannelPipeline pipeline = socketChannel.pipeline();
        /* 若10s没有触发读，则调用userEventTriggered() */
        pipeline.addLast(new DelimiterBasedFrameDecoder(10240, buf)); // 自定义字符拆包，需放在最顶上 否则失效
        pipeline.addLast(new IdleStateHandler(SatInfoGlobalConstant.PLAN_END_JUDGEMENT_TIME, 5, 0, TimeUnit.SECONDS));
        pipeline.addLast("encoder", new StringEncoder());
        pipeline.addLast("decoder", new BytesToHexDecoder());
        if (client instanceof BaseInstructionClient) {
            pipeline.addLast("handler", new BaseInstructionHandler(client));
        } else {
            pipeline.addLast("handler", new BaseReceiveHandler(client, instructionClient));
        }
    }
}