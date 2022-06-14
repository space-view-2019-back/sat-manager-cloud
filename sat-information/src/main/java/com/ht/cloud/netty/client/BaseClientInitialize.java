package com.ht.cloud.netty.client;

import java.util.concurrent.TimeUnit;

import com.ht.cloud.constant.SatInfoGlobalConstant;
import com.ht.cloud.enums.ProviderTcpTypeEnum;
import com.ht.cloud.factory.netty.NettyHandlerFactory;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.netty.decoder.MessageDecoder;
import com.ht.cloud.netty.handler.instruction.BaseInstructionHandler;
import com.ht.cloud.netty.handler.receive.DataTransmissionReceiveHandler;
import com.ht.cloud.netty.handler.receive.TelemetryReceiveHandler;

import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.codec.string.StringEncoder;
import io.netty.handler.timeout.IdleStateHandler;

public class BaseClientInitialize extends ChannelInitializer<SocketChannel> {

    private BaseClient client;

    public BaseClientInitialize(BaseClient client) {
        this.client = client;
    }

    @Override
    protected void initChannel(SocketChannel socketChannel) {
        ChannelPipeline pipeline = socketChannel.pipeline();
        pipeline.addLast(new IdleStateHandler(SatInfoGlobalConstant.PLAN_END_JUDGEMENT_TIME, 2, 0, TimeUnit.SECONDS));
        pipeline.addLast("encoder", new StringEncoder());
        pipeline.addLast("decoder", new MessageDecoder(client.getProviderTcp()));
        if (client instanceof BaseInstructionClient) {
            pipeline.addLast("handler", new BaseInstructionHandler(client));
        } else {
            if(ProviderTcpTypeEnum.RECEIVE_DATA.getType().equals(client.getProviderTcp().getType())) {
                pipeline.addLast("handler", new DataTransmissionReceiveHandler(client));
            }else {
                TelemetryReceiveHandler telReiveHandler =  new TelemetryReceiveHandler(client);
                NettyHandlerFactory.putClient(client.getProviderTcp().getProviderId(),client.getProviderTcp().getSatellite().getCnName(), ProviderTcpTypeEnum.RECEIVE_TELEMETRY.getDesc(), telReiveHandler);
                pipeline.addLast("handler", new TelemetryReceiveHandler(client));
            }
        }
    }
}