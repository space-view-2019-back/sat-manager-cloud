package com.ht.info.netty.client.receive;

import com.ht.info.constant.SatInfoGlobalConstant;
import com.ht.info.netty.client.BaseClient;
import com.ht.info.netty.decoder.BytesToHexDecoder;
import com.ht.info.netty.handler.receive.BNU1ReceiveClientHandler;
import com.ht.info.utils.HexUtil;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.codec.DelimiterBasedFrameDecoder;
import io.netty.handler.codec.string.StringEncoder;
import io.netty.handler.timeout.IdleStateHandler;

import java.util.concurrent.TimeUnit;

/**
 * @program: SatManager
 * @description:
 * @author: JiachengLai
 * @create: 2020-01-14
 **/

public class BNU1ReceiveClient extends BaseClient {
	
	protected static int satelliteId =2;
    
	public BNU1ReceiveClient(String host, int port, String clientDesc) {
        super(host, port,satelliteId, clientDesc);
        super.handler = new BNU1ReceiveClient.SimpleClientInitializer(this);
    }

    protected class SimpleClientInitializer extends ChannelInitializer<SocketChannel> {
        private BNU1ReceiveClient client;

        public SimpleClientInitializer(BNU1ReceiveClient client) {
            this.client = client;
        }

        @Override
        protected void initChannel(SocketChannel socketChannel) {
            String splitHeader = "1ACFFC1D";
            ByteBuf buf = Unpooled.copiedBuffer(HexUtil.hexToBytes(splitHeader));//自定义拆包字符
            ChannelPipeline pipeline = socketChannel.pipeline();
            /* 若10s没有触发读，则调用userEventTriggered() */
            pipeline.addLast(new DelimiterBasedFrameDecoder(10240, buf)); // 自定义字符拆包，需放在最顶上 否则失效
            pipeline.addLast(new IdleStateHandler(SatInfoGlobalConstant.PLAN_END_JUDGEMENT_TIME, 5, 0, TimeUnit.SECONDS));
            pipeline.addLast("encoder", new StringEncoder());
            pipeline.addLast("decoder", new BytesToHexDecoder());
            pipeline.addLast("handler", new BNU1ReceiveClientHandler(client, clientDesc));
        }
    }
}
