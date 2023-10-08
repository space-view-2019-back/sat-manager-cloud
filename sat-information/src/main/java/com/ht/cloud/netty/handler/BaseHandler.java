package com.ht.cloud.netty.handler;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.TelemetryReceiveBO;
import com.ht.cloud.model.entity.BProviderTcp;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.enums.InformationTypeEnum;
import com.ht.cloud.model.vo.NettyMessage;
import com.ht.cloud.netty.client.NettyClient;
import com.ht.cloud.thread.TelemetryDataThread;
import com.ht.cloud.utils.*;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.EventLoop;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * @program: SatManager
 * @description:
 * @author: JiachengLai
 * @create: 2020-01-14
 **/
@Slf4j
public abstract class BaseHandler extends SimpleChannelInboundHandler<NettyMessage> {

    protected NettyClient client;
    protected String handlerDesc;
    protected int timeCount;// 30s未发生通信断开重连计时

    public BaseHandler(NettyClient client) {
        this.client = client;
        this.handlerDesc = client.getClientDesc();
    }

    public BaseHandler(BProviderTcp providerTcp) {
        this.client = new NettyClient(providerTcp);
    }

    @Override
    protected abstract void channelRead0(ChannelHandlerContext ctx, NettyMessage msg);

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        try {
            String satelliteSet = StrUtil.join(",", client.getProviderTcp().getSatelliteSet().stream().map(item -> item.getEnName()).collect(Collectors.toList()));
            log.error("{}@@【{}】 ####{}  ==>>>  Client,exceptionCaught #{}, ",
                    client.getProvider().getName(),
                    satelliteSet,
                    client.getProviderTcp().getType().getDesc(), cause.getMessage());
            log.info("Throwable  ==>>>　　{}", JacksonUtil.toJsonString(cause));

            if (!client.getProviderTcp().getIsServer()) {
                ctx.disconnect();
            }
        } catch (Exception e) {
            cause.printStackTrace();
            log.error("disconnect error", e);
        }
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
        // 客户端需要断线重连
        if (!client.getProviderTcp().getIsServer()) {
            final EventLoop eventLoop = ctx.channel().eventLoop();
            eventLoop.schedule(() -> client.doConnect(), 100, TimeUnit.MILLISECONDS);
            super.channelInactive(ctx);
        }
    }

    protected void onWriterIdle(ChannelHandlerContext ctx) {
        /* 不管多星还是单星，拿第一个星发送心跳*/
        BSatellite satellite = client.getProviderTcp().getTempSatellite();
        ByteBuf byteBuf = Unpooled.buffer();
        byteBuf.writeBytes(HexUtil.hexToBytes(client.getProviderFactory().generateHeartBeatData(satellite)));
        ctx.writeAndFlush(byteBuf);
    }

    protected void onReaderIdle(ChannelHandlerContext ctx) {
        ++this.timeCount;
        /* 一定时间内没收到消息 直接断线重连 */
        if (this.timeCount == 3 && !client.getProviderTcp().getIsServer()) {
            // 从redis 里获取对于的值
            String checkKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_LOG, this.handlerDesc);
            ServiceUtil.instance.getRedisService().set(checkKey, true);
            this.client.reconnect();
            this.timeCount = 0;
        }
    }

    protected void onAllIdle(ChannelHandlerContext ctx) {
    }

    public NettyClient getClient() {
        return client;
    }

    private static Map<Long, String> frameRegexMap = new HashMap<>();

    public void handlerReceiveData(NettyMessage msg) {
        //随路遥测不做遥测帧格式校验
        if (InformationTypeEnum.TELEMETRY.equals(msg.getTypeEnum())
                && !BSatellite.FrameTypeEnum.ALNES.equals(msg.getSatellite().getFrameType())) {
            String frameRegex = frameRegexMap.get(msg.getSatellite().getId());
            if (StrUtil.isEmpty(frameRegex)) {
                frameRegex = msg.getSatellite().getRegularFrameParseConfig().getFrameRegex();
                frameRegexMap.put(msg.getSatellite().getId(), frameRegex);
            }
            boolean isSuccessFrame =   RegexUtil.test(msg.getTelemetryData(), frameRegex);
            if (!isSuccessFrame) {
                log.info("{}收到疑似测试数据 #{}", msg, msg.getTelemetryData());
                return;
            }
        }
        /* 确定卫星对应的线程 */
        TelemetryDataThread thread = ServiceUtil.instance.getTelemetryThreadCache().get(msg.getSatellite().getId() + "_" + client.getProviderTcp().getType());
        if (ObjectUtil.isEmpty(thread)) {
            thread = new TelemetryDataThread(TelemetryReceiveBO.builder()
                    .satellite(msg.getSatellite())
                    .providerTcp(this.getClient().getProviderTcp())
                    .provider(this.getClient().getProvider())
                    .build());
            CachedThreadPoolSingleton.getInstance().execute(thread);
        }
        thread.pushReceiveData(msg);
    }

}