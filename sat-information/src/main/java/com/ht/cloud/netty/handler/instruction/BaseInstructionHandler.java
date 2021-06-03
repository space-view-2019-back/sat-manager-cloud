package com.ht.cloud.netty.handler.instruction;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.enums.InformationTypeEnum;
import com.ht.cloud.factory.netty.InstructionFactory;
import com.ht.cloud.factory.provider.ProviderFactory;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.netty.handler.BaseHandler;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.ServiceUtil;

import io.netty.channel.ChannelHandlerContext;
import io.netty.util.ReferenceCountUtil;
import lombok.extern.slf4j.Slf4j;

public class BaseInstructionHandler extends BaseHandler {

    public BaseInstructionHandler(BaseClient client) {
        super(client);
    }

    public BaseInstructionHandler(BProviderTcp providerTcp) {
        super(providerTcp);
        InstructionFactory.putClient(getClient().getProvider().getId(),
            getClient().getProviderTcp().getSatelliteId(),  new BaseInstructionClient(providerTcp));
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, String msg) {
        ProviderFactory factory = client.getProviderFactory();
        /*补全卫星标识占位*/
        factory.parseHexData(HexUtil
            .toFixedLengthHexString(0L, client.getProviderFactory().getSatelliteConfig().getCodeLength()).concat(msg));
        // 重置计数
        String redCountKey =
            String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_COUNT, factory.getSatellite().getEnName());
        ServiceUtil.util.redisService.del(redCountKey);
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
}