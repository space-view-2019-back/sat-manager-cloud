package com.ht.cloud.netty.client;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

import org.apache.commons.lang3.ObjectUtils;

import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.bo.TelemetryInfo;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.ProviderTcpTypeEnum;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.factory.netty.InstructionFactory;
import com.ht.cloud.factory.netty.ReceiveFactory;
import com.ht.cloud.factory.provider.ProviderFactory;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.netty.client.receive.BaseReceiveClient;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StrUtil;

import cn.hutool.system.HostInfo;
import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioSocketChannel;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: SatManager
 * @description:
 * @author: JiachengLai
 * @create: 2020-01-14
 **/
@Slf4j
@Getter
public class BaseClient {

    private Channel channel;
    private Bootstrap bootstrap;
    private ChannelHandler handler;
    private EventLoopGroup workerGroup;
    private String clientDesc;
    
    private BaseReceiveClient receiveClient;
    private boolean isReceiveClient = false;
    private BaseInstructionClient instructionClient;

    private ProviderFactory providerFactory = null;

    private BProvider provider;
    private BProviderTcp providerTcp;

    private boolean isConnectInterrupted = false;
    private int connectFailTimes = 0;
    private int connectDelayTimes = 100;
    /*  分钟*秒数 */
    private int connectFailMaxTimes = 5 * 60 * 10;

    private boolean isInstructionSendServer = false;
    
    // 链路保持信息日志
    private TelemetryInfo tcpReceive;
    private String serverHost;
    private boolean isJobConnect = false;

    public BaseClient(BProviderTcp providerTcp) {
        this.provider = providerTcp.getProvider();
        this.providerTcp = providerTcp;
        this.clientDesc =
                provider.getName().concat("==>>").concat(providerTcp.getSatellite().getCnName()).concat("#").concat(ProviderTcpTypeEnum.getEnum(providerTcp.getType()).getDesc());
        tcpReceive = new TelemetryInfo(provider.getName());
        providerFactory = new ProviderFactory(provider);
        providerFactory.setProviderTcp(providerTcp);
        providerFactory.setSatellite(providerTcp.getSatellite());
        isInstructionSendServer = ProviderTcpTypeEnum.SEND_INSTRUCTION.getType().equals(providerTcp.getType());
        serverHost = new HostInfo().getAddress();
    }

    public void connect() {
        this.workerGroup = new NioEventLoopGroup();
        try {
            bootstrap = new Bootstrap();
            bootstrap.option(ChannelOption.SO_KEEPALIVE, true).group(workerGroup).channel(NioSocketChannel.class).handler(handler);
            this.doConnect();
        } catch (Exception e) {
            log.error(clientDesc + "msg", e);
        }
    }
    
    public void close() {
        log.info("#{} {} 服务关闭",providerTcp.getId(), clientDesc);
        try {
            channel.close();
            channel.closeFuture();
            channel.eventLoop().shutdownGracefully();
            workerGroup.shutdownGracefully();
            if(!providerTcp.getIsServer() && !channel.isActive()) {
                String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, provider.getId());
                ServiceUtil.util.redisService.hDel(linkKey,providerTcp.getSatelliteId()+"@"+providerTcp.getType()); 
                if(isReceiveClient) {
                    ReceiveFactory.removeClient(providerTcp.getProviderId(),providerTcp.getSatelliteId());
                }else {
                    InstructionFactory.removeClient(providerTcp.getProviderId(), providerTcp.getSatelliteId());
                }
            }
        } catch (Exception e) {
            log.info("{} 服务关闭 异常",clientDesc);
        }
    }


    /**
     * 先断线后重连
     */
    public void reconnect() {
        if (!providerTcp.getIsServer()) {
            this.channel.disconnect();
        }
        /* 断线后自动会去调用 channelInactive 方法断线重连 */
    }

    public void jobConnect() {
        if (!providerTcp.getIsServer()) {
            try {
                this.channel.disconnect();
            } catch (Exception e) {
                log.error(clientDesc + " jobConnect error", e);
            }
        }
        isJobConnect = true;
    }

    /**
     * 发送数据
     */
    public void sendData(String msg) {
        if (StrUtil.isBlank(msg)) {
            return;
        }
        ByteBuf buf = Unpooled.buffer();// netty需要用ByteBuf传输
        buf.writeBytes(HexUtil.hexToBytes(msg));
        channel.writeAndFlush(buf);
    }

    /**
     * 服务器连接与断线重连
     */
    public void doConnect() {
        if (channel != null && channel.isActive()) {
            return;
        }
        ChannelFuture channelFuture = bootstrap.connect(providerTcp.getHost(), providerTcp.getPort());
        channelFuture.addListener((ChannelFutureListener) futureListener -> {
            if (channelFuture.isSuccess()) {
                this.channel = futureListener.channel();
                this.onConnectSuccess();
            } else {
                log.debug("{}【服务器】连接失败，100毫秒后自动重连", clientDesc);
                this.onConnectFail();
                futureListener.channel().eventLoop().schedule(() -> this.doConnect(), connectDelayTimes, TimeUnit.MILLISECONDS);
            }
        });
    }

    protected void onConnectSuccess() {
        /* 若为一定时间未收到消息程序自动与服务器断开重连则不提示消息 */
        String checkKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_LOG, this.clientDesc);
        Object checkVal = ServiceUtil.util.redisService.get(checkKey);
        if (null == checkVal || !Boolean.valueOf(checkVal.toString())) {
            String info = this.providerTcp.getId() + clientDesc + ",成功与服务器连接 " + this.providerTcp.getHost() + " : " + this.providerTcp.getPort();
            log.info(info);
        }
        String redisKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_LOCK, clientDesc);
        // 避免实际启动服务的数量和数据库配置的数量不一致
        ServiceUtil.util.redisService.set(redisKey, serverHost, 30);
        ServiceUtil.util.redisService.set(checkKey, false);
        // 连接失败后，再次重新连接成功，需要记录日志
        if (ObjectUtils.isNotEmpty(tcpReceive.getStartTime())) {
            tcpReceive.setEndTime(LocalDateTime.now());
            // 推送至日志MQ,清除信息
            SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.INFORMATION_TCP_LINK_RETENTION, tcpReceive,
                    null, getProvider().getId());
            ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
            tcpReceive.setEndTime(null);
            tcpReceive.setStartTime(null);
        }
        if(!providerTcp.getIsServer()) {
            String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, provider.getId());
            ServiceUtil.util.redisService.hSet(linkKey, providerTcp.getSatelliteId()+"@"+providerTcp.getType(), "1"); 
            if(isReceiveClient) {
                ReceiveFactory.putClient(providerTcp.getProviderId(),providerTcp.getSatelliteId(), receiveClient);
            }else {
                InstructionFactory.putClient(providerTcp.getProviderId(),providerTcp.getSatelliteId(), instructionClient);
            }
        }
            //           
        this.isConnectInterrupted = false;
    }

    protected void onConnectFail() {
        connectFailTimes++;
        // 首次连接失败 或者连接次数超过最大次数，仍未连接成功，报警写日志
        if (!isConnectInterrupted || connectFailTimes > connectFailMaxTimes) {
            DingTalkMessage msg = new DingTalkMessage(providerTcp.getSatelliteId(), clientDesc, "温馨提示：" + clientDesc + "与服务器连接失败，服务器异常! ",
                    DingTalkLogEnum.SERVICE_DISCONNECT.getValue());
            msg.setLevel(1);
            ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(providerTcp.getSatelliteId())), msg);
            connectFailTimes = 0;
            tcpReceive.setStartTime(LocalDateTime.now());
            log.info("##{} {} {}:{} 尝试连接次数{}",this.providerTcp.getId(), clientDesc, this.providerTcp.getHost(), this.providerTcp.getPort(), connectFailTimes);
            String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, provider.getId());
            ServiceUtil.util.redisService.hDel(linkKey,providerTcp.getSatelliteId()+"@"+providerTcp.getType()); 
        }
        this.isConnectInterrupted = true;
    }

    public void setHandler(ChannelHandler handler) {
        this.handler = handler;
    }

    public void setReceiveClient(BaseReceiveClient receiveClient) {
        this.receiveClient = receiveClient;
        isReceiveClient = true;
    }

    public void setInstructionClient(BaseInstructionClient instructionClient) {
        this.instructionClient = instructionClient;
    }

    public void setJobConnect(boolean isJobConnect) {
        this.isJobConnect = isJobConnect;
    }
    
    
}
