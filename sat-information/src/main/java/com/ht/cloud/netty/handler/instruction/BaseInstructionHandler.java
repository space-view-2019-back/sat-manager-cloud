package com.ht.cloud.netty.handler.instruction;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.enums.InformationTypeEnum;
import com.ht.cloud.factory.netty.InstructionFactory;
import com.ht.cloud.factory.provider.ProviderFactory;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.netty.handler.BaseHandler;
import com.ht.cloud.netty.server.NettyServer;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.ServiceUtil;

import io.netty.channel.ChannelHandlerContext;
import io.netty.util.ReferenceCountUtil;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class BaseInstructionHandler extends BaseHandler {

    private NettyServer server;
    
    public BaseInstructionHandler(BaseClient client) {
        super(client);
    }

    public BaseInstructionHandler(BProviderTcp providerTcp,NettyServer server) {
        super(providerTcp);
        this.server = server;
        InstructionFactory.putClient(getClient().getProvider().getId(),
            getClient().getProviderTcp().getSatelliteId(),  new BaseInstructionClient(providerTcp));
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, String msg) {
        ProviderFactory factory = client.getProviderFactory();
         try {
             /*补全卫星标识占位*/
             factory.parseHexData(HexUtil
                 .toFixedLengthHexString(0L, client.getProviderFactory().getSatelliteConfig().getCodeLength()).concat(msg));
         } catch (Exception e) {
            log.info("{}##{} 指令发送解析出错  ==》》》　{}", client.getProvider().getName(), client.getProviderTcp().getSatellite().getCnName(), msg);
            log.error(e.getMessage(), e);
            return;
        }
        /*只处理指令应答*/
        if (InformationTypeEnum.ACK.equals(factory.getInformationType())) {
            BaseInstructionClient instructionClient= InstructionFactory.getClient(getClient().getProvider().getId(),
                getClient().getProviderTcp().getSatelliteId());
            if (null != instructionClient) {
                instructionClient.stationAck(factory.isSuccessAck());
            }
        }
        /* 防内存泄露 手动释放 */
        ReferenceCountUtil.release(msg);
    }

    @Override
    protected void onReaderIdle(ChannelHandlerContext ctx) {
        ++this.timeCount;
        /* 一定时间内没收到消息 直接断线重连 */
        if (this.timeCount == 3 && !client.getProviderTcp().getIsServer()) {
            // 从redis 里获取对于的值
            String checkKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_LOG, this.handlerDesc);
            ServiceUtil.util.redisService.set(checkKey, true);
            this.client.reconnect();
            this.timeCount = 0;
        }
    }

    @Override
    protected void onAllIdle(ChannelHandlerContext ctx) {

    }
    
    @Override
    public void channelActive(ChannelHandlerContext ctx) throws Exception {
        if (client.getProviderTcp().getIsServer() && client.isInstructionSendServer()) {
            String clientName = ctx.channel().remoteAddress().toString();
            log.info("{} 连接{} ->{}指令发送",clientName,client.getProvider().getEnName(),client.getProviderTcp().getSatellite().getEnName());
            server.setChannel(clientName,ctx.channel());
            super.channelActive(ctx);
        }
    }
}