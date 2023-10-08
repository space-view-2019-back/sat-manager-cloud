package com.ht.cloud.netty.client;

import cn.hutool.core.bean.BeanUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.factory.netty.NettyClientFactory;
import com.ht.cloud.factory.netty.NettyServerFactory;
import com.ht.cloud.factory.provider.SatProvider;
import com.ht.cloud.model.bo.DingTalkMessage;
import com.ht.cloud.model.bo.InstructionData;
import com.ht.cloud.model.bo.InstructionDataMessage;
import com.ht.cloud.model.bo.TelemetryInfo;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.DingTalkLogEnum;
import com.ht.cloud.model.enums.InstructionStatusEnum;
import com.ht.cloud.model.enums.InstructionTypeEnum;
import com.ht.cloud.model.enums.ServiceLogTypeEnum;
import com.ht.cloud.utils.*;
import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioSocketChannel;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * @program: SatManager
 * @description:
 * @author: JiachengLai
 * @create: 2020-01-14
 **/
@Slf4j
@Getter
public class NettyClient {

    private Channel channel;
    private Bootstrap bootstrap;
    private ChannelHandler handler;
    private EventLoopGroup workerGroup;
    private String clientDesc;

    private SatProvider providerFactory = null;

    private BProvider provider;
    private com.ht.cloud.model.entity.BProviderTcp providerTcp;

    private boolean isConnectInterrupted = false;
    private int connectFailTimes = 0;
    private int connectDelayTimes = 100;
    /*  分钟*秒数 */
    private int connectFailMaxTimes = 5 * 60 * 10;

    // 链路保持信息日志
    private TelemetryInfo tcpReceive;

    public NettyClient(com.ht.cloud.model.entity.BProviderTcp providerTcp) {
        ServiceUtil.instance.getTcpInfoMap().put(providerTcp.getHost() + StrUtil.UNDERLINE + providerTcp.getPort(), providerTcp);
        this.provider = new BProvider();
        BeanUtil.copyProperties(providerTcp.getProvider(), provider);
        providerTcp.setProvider(provider);
        this.providerTcp = providerTcp;
        String satelliteSet = StrUtil.join(",", providerTcp.getSatelliteSet().stream().map(item -> item.getEnName()).collect(Collectors.toList()));
        this.clientDesc = provider.getName().concat("==>>").concat(satelliteSet).concat("#").concat(providerTcp.getType().getDesc());
        tcpReceive = new TelemetryInfo(provider.getName());
        providerFactory = new SatProvider(providerTcp);
        log.info("创建Client>>>>>>> {}", this.clientDesc);
    }

    public void connect() {
        setHandler(new NettyClientInitialize(this));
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
        log.info("#{} {} 服务关闭", providerTcp.getId(), clientDesc);
        try {
            channel.close();
            channel.closeFuture();
            channel.eventLoop().shutdownGracefully();
            workerGroup.shutdownGracefully();
            if (!providerTcp.getIsServer() && !channel.isActive()) {
                String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, provider.getId());
                providerTcp.getSatelliteSet().forEach(item -> {
                    ServiceUtil.instance.getRedisService().hDel(linkKey, item.getId() + "@" + providerTcp.getType());
                });
                NettyClientFactory.removeClient(providerTcp);
                // 期间有屏蔽的TCP,也需要设置连接状态
                com.ht.cloud.model.entity.BProviderTcp queryTcp = new com.ht.cloud.model.entity.BProviderTcp();
                queryTcp.setId(providerTcp.getId());
                queryTcp.setHost(providerTcp.getHost());
                queryTcp.setPort(providerTcp.getPort());
                queryTcp.setType(queryTcp.getType());
                queryTcp.setIsDisable(true);
                BProviderTcp checkTcp = ServiceUtil.instance.getProviderTcpService().groupProviderTcp(queryTcp);
                if (ObjectUtils.isNotEmpty(checkTcp)) {
                    checkTcp.getSatelliteSet().forEach(item -> {
                        ServiceUtil.instance.getRedisService().hDel(linkKey, item.getId() + "@" + providerTcp.getType());
                    });
                }
            }
        } catch (Exception e) {
            log.info(clientDesc + " 服务关闭 异常", e);
        }
    }


    /**
     * 先断线后重连
     */
    public void reconnect() {
        if (!providerTcp.getIsServer()) {
            /* 断线后自动会去调用 channelInactive 方法断线重连 */
            this.channel.disconnect();
        }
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
                log.debug("{} 脚本链接==>>>", clientDesc);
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
        Object checkVal = ServiceUtil.instance.getRedisService().get(checkKey);
        if (null == checkVal || !Boolean.valueOf(checkVal.toString())) {
            String info = this.providerTcp.getId() + clientDesc + ",成功与服务器连接 " + this.providerTcp.getHost() + " : " + this.providerTcp.getPort();
            log.info(info);
        }
        String redisKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_LOCK, this.providerTcp.getProviderId() + "@" + this.providerTcp.getSatelliteId());
        // 避免实际启动服务的数量和数据库配置的数量不一致
        ServiceUtil.instance.getRedisService().set(redisKey, "run", 30);
        ServiceUtil.instance.getRedisService().set(checkKey, false);
        // 连接失败后，再次重新连接成功，需要记录日志
        if (ObjectUtils.isNotEmpty(tcpReceive.getStartTime())) {
            tcpReceive.setEndTime(LocalDateTime.now());
            // 推送至日志MQ,清除信息
            SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.INFORMATION_TCP_LINK_RETENTION, tcpReceive,
                    null, getProvider().getId());
            ServiceUtil.instance.getRocketMQService().asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
            tcpReceive.setEndTime(null);
            tcpReceive.setStartTime(null);
        }
        if (!providerTcp.getIsServer()) {
            String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, provider.getId());
            providerTcp.getSatelliteSet().forEach(item -> {
                ServiceUtil.instance.getRedisService().hSet(linkKey, item.getId() + "@" + providerTcp.getType(), "1");
            });
            NettyClientFactory.putClient(providerTcp, this);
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
            ServiceUtil.instance.getRocketMQService().asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(providerTcp.getSatelliteId())), msg);
            connectFailTimes = 0;
            tcpReceive.setStartTime(LocalDateTime.now());
            log.info("##{} {} {}:{} 尝试连接次数{}", this.providerTcp.getId(), clientDesc, this.providerTcp.getHost(), this.providerTcp.getPort(), connectFailTimes);
            String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, provider.getId());
            providerTcp.getSatelliteSet().forEach(item -> {
                ServiceUtil.instance.getRedisService().hDel(linkKey, item.getId() + "@" + providerTcp.getType());
            });
        }
        this.isConnectInterrupted = true;
    }

    public void setHandler(ChannelHandler handler) {
        this.handler = handler;
    }


    public String getAckKey(Long satelliteId) {
        return String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_PROVIDER_ACK, this.providerTcp.getProviderId(), satelliteId);
    }

    public void stationAck(Boolean success, Long satelliteId) {
        String ackKey = getAckKey(satelliteId);
        log.info("{} ==> {}", ackKey, success);
        ServiceUtil.instance.getRedisService().set(ackKey, success.toString());
    }


    public boolean sendInstructions(InstructionDataMessage data, BSatellite satellite) {
        log.info("接收到需要发送指令:\r\n 卫星ID: {} 指令类型:{} 指令描述:{} 发送内容：{}", data.getSatelliteId(), data.getSendType(),
                data.getDescription(), data.getRawContent());
        if (StringUtils.isEmpty(data.getRawContent())) {
            log.error("发送指令为空");
            return false;
        }
        if (!getProviderTcp().getSatelliteSet().contains(satellite)) {
            log.info("{}@指令屏蔽", satellite.getCnName());
            return false;
        }
        BSatellite useSatellite = satellite;
        for (BSatellite bSatellite : getProviderTcp().getSatelliteSet()) {
            if (bSatellite.getId().equals(satellite.getId())) {
                useSatellite = bSatellite;
            }
        }
        ServiceUtil.instance.getRedisService().del(getAckKey(satellite.getId()));
        Object ackObj = null;
        try {
            // 指令发送
            /*格式包装*/
            InstructionData sendDataInfo = this.getProviderFactory().generateInstructionData(data.getRawContent(), useSatellite);
            String sendData = sendDataInfo.getSendData();
            log.info("指令发送至地面站内容{}", sendData);
            if (this.getProviderTcp().getIsServer()) {
                NettyServerFactory.getServer(this.getProviderTcp().getId()).writeMsg(sendData);
            } else {
                this.sendData(sendData);
                if (getProviderFactory().getIsSourceData()) {
                    log.info("供应商直连，直接默认发送成功 >>>>>");
                    stationAck(true, satellite.getId());
                }
            }
            if (data.getIsUploadFlag()) {
                log.info("上注指令圈次，自动响应发送成功 >>>>>");
                stationAck(true, satellite.getId());
            }
            /*更新发送到测控中心的内容(直接指令加密入库)*/
            RTelemetryPlanInstruction instruction = ServiceUtil.instance.getTelemetryPlanInstructionService().getById(data.getTelemetryPlanInstructionId());
            String saveSendData = sendData, saveSendStation = data.getRawContent();
            if (InstructionTypeEnum.DIRECT_INSTRUCTION.getType().equals(instruction.getInstructionType())) {
                saveSendData = AESUtil.encrypt(sendData);
                saveSendStation = AESUtil.encrypt(data.getRawContent());
            }
            ServiceUtil.instance.getTelemetryPlanInstructionService().lambdaUpdate()
                    .set(data.getIsUploadFlag(), RTelemetryPlanInstruction::getTelemetryPlanId, data.getTelemetryPlanId())
                    .set(RTelemetryPlanInstruction::getContentSend, saveSendData)
                    .set(RTelemetryPlanInstruction::getContentBlock, saveSendStation)
                    .set(RTelemetryPlanInstruction::getStationMark, sendDataInfo.getBitMark())
                    .eq(RTelemetryPlanInstruction::getId, data.getTelemetryPlanInstructionId())
                    .update();

            /*3秒内没有拿到应答值，直接认为失败*/
            for (int index = 0; index < 60; index++) {
                ackObj = ServiceUtil.instance.getRedisService().get(getAckKey(satellite.getId()));
                if (null != ackObj) {
                    break;
                }
                ThreadUtil.safeSleep(50);
            }
        } catch (Exception e) {
            log.error("指令发送失败！");
            log.error(e.getMessage(), e);
        }
        boolean isSuccess = false;
        if (null != ackObj) {
            isSuccess = Boolean.valueOf(ackObj.toString());
        } else {
            log.error("未接收到地面站正确响应。。");
        }
        data.setSendStatus(
                isSuccess ? InstructionStatusEnum.SEND_SUCCESS.getStatus() : InstructionStatusEnum.SEND_ERROR.getStatus());
        log.info("指令校验结果====》》》》》！{}", isSuccess);
        // 推送至日志MQ
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.INFORMATION_TCP_INSTRUCTION_SEND, data,
                data.getTelemetryPlanInstructionId(), data.getSatelliteId());
        log.setTelemetryPlanId(data.getTelemetryPlanId());
        ServiceUtil.instance.getRocketMQService().asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        return isSuccess;
    }

}
