package com.ht.cloud.netty.handler;

import java.io.FileInputStream;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;

import com.ht.cloud.bo.CheckSubscribe;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.ProviderTcpTypeEnum;
import com.ht.cloud.factory.netty.NettyServerFactory;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.ThreadUtil;
import com.ht.cloud.vo.NettyMessage;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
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
public abstract class BaseHandler extends SimpleChannelInboundHandler<NettyMessage> {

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
    protected abstract void channelRead0(ChannelHandlerContext ctx, NettyMessage msg);

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        try {
            log.error("{} {} ####{}  ==>>>  Client,exceptionCaught #{}, ", client.getProvider().getName(),
                client.getProviderTcp().getSatellite().getCnName(),
                ProviderTcpTypeEnum.getEnum(client.getProviderTcp().getType()).getDesc(), cause.getMessage());
            log.info("Throwable  ==>>>　　{}", JacksonUtil.toJsonString(cause));
            if (!client.getProviderTcp().getIsServer()) {
                ctx.disconnect();
            }
        } catch (Exception e) {
            log.error("disconnect error", e);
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
    
    
    
    
    @Override
    public void channelActive(ChannelHandlerContext ctx) throws Exception {
        if(client.getProviderTcp().getIsServer() && ServiceUtil.util.isTest() && ProviderTcpTypeEnum.TEST_DATA.getType().equals(client.getProviderTcp().getType())) {
            NettyServerFactory.getServer(client.getProviderTcp().getId()).setChannel(IdUtil.getSnowflake(0).nextIdStr(), ctx.channel());
            int byteIndex = 0,readSize = 1024*1;
            int index = 0;
            byte[] byteContent = new byte[readSize];
            InputStream in = new FileInputStream("G:\\sat_data\\MD1\\MD0101_21520013_SC_20220531_065609_00000_0001.dat");
            while ((byteIndex = in.read(byteContent)) != -1) {
                String hexData = HexUtil.bytesToHex(byteContent);
                String sendData = client.getProviderFactory().generateTransData(hexData);
                NettyServerFactory.getServer(client.getProviderTcp().getId()).writeMsg(sendData);
                ThreadUtil.safeSleep(5);
                byteContent = new byte[readSize];
                index++;
                if(index > 500) {
                    in.close();
                    return;
                }
            }
        }
        super.channelActive(ctx);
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

    /**
     * 获取本圈次指令
     */
    public void getInstructions(BTelemetryPlan currentPlan) {
        BSatellite satellite = client.getProviderFactory().getSatellite();
        log.info("{} 开始获取圈次指令", satellite.getCnName());
        InstructionDataMessage sendData = new InstructionDataMessage();
        sendData.setProviderId(client.getProvider().getId());
        sendData.setSatelliteId(satellite.getId());
        sendData.setTelemetryPlanId(currentPlan.getId());
        sendData.setSatelliteName(satellite.getCnName());
        sendData.setDescription("SYS");
        sendData.setSendStatus(InstructionStatusEnum.PREJUDGE_GOING.getStatus());

        // 正常圈次,由信息交互直接唤醒指令发送,自动响应的圈次,由其他的微服务唤起发送指令
        if (!currentPlan.getUploadFlag()) {
            /* 通知指令微服务，开始执行指令队列 */
            ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_INSTRUCTION_STATUS_MSG, sendData);
            log.info("卫星ID {},Provider ID{}圈次指令Id  {},已推送至MQ，等待前判", sendData.getSatelliteName(),
                client.getProvider().getId(), sendData.getTelemetryPlanId());
        } else {
            String redisKey = String.format(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_TELEMETRY_SUBSCRIBE, currentPlan.getId());
            //避免重复订阅 
            String exp = ServiceUtil.util.satelliteService.getCommonBeforExp(satellite.getId());
            Object checkObj =  ServiceUtil.util.getRedisService().hGet(redisKey, Boolean.TRUE.toString());
            if(ObjectUtil.isEmpty(checkObj)) {
                CheckSubscribe startSub =   CheckSubscribe.makeSubscribe(satellite.getCnName()+"@指令前判【开始】", exp,true, CheckSubscribe.CallbackTypeEnum.JSON, "/sat-instruction/instruction/operIns", JacksonUtil.toJsonString(sendData));
                sendData.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
                CheckSubscribe suspendSub =   CheckSubscribe.makeSubscribe(satellite.getCnName()+"@指令前判【暂停】", exp,false, CheckSubscribe.CallbackTypeEnum.JSON, "/sat-instruction/instruction/operIns", JacksonUtil.toJsonString(sendData));
                CommonResponse<Long> startRet = ServiceUtil.util.getSatHealthMonitorFeignService().subscribe(startSub);
                CommonResponse<Long> suspendRet = ServiceUtil.util.getSatHealthMonitorFeignService().subscribe(suspendSub);
                ServiceUtil.util.getRedisService().hSet(redisKey, Boolean.TRUE.toString(), startRet.getInfo());
                ServiceUtil.util.getRedisService().hSet(redisKey, Boolean.FALSE.toString(), suspendRet.getInfo());
                log.info("数据上注圈次，等待唤醒指令微服务");
            }
        }
    }
}