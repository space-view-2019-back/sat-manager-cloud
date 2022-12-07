package com.ht.cloud.netty.handler.receive;

import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.bo.DataTransmissionMessageBO;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.enums.InformationTypeEnum;
import com.ht.cloud.enums.ProviderTcpTypeEnum;
import com.ht.cloud.factory.netty.NettyHandlerFactory;
import com.ht.cloud.netty.client.NettyClient;
import com.ht.cloud.netty.handler.BaseHandler;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.TelemetryUtil;
import com.ht.cloud.vo.NettyMessage;
import io.netty.channel.ChannelHandlerContext;
import io.netty.util.ReferenceCountUtil;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * @program: SatManager
 * @description: 京师一号遥测接收解析客户端
 * @author: JiachengLai
 * @create: 2020-01-14
 **/
@Slf4j
public class DataTransmissionReceiveHandler extends BaseHandler {

    public DataTransmissionReceiveHandler(NettyClient client, BProviderTcp telemetryTcp) {
        super(client);
        this.telemetryReceiveHandler = NettyHandlerFactory.getClient(telemetryTcp.getProviderId(), telemetryTcp.getTempSatellite().getCnName(), ProviderTcpTypeEnum.RECEIVE_TELEMETRY);
    }


    private TelemetryReceiveHandler telemetryReceiveHandler;

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, NettyMessage msg) {
        if (InformationTypeEnum.DATA_TRANS.equals(msg.getTypeEnum())
                && CollectionUtil.isNotEmpty(msg.getTransDatas())) {
            handleDataTrans(ctx, msg);
        }
        /* 释放资源 */
        ReferenceCountUtil.release(msg);
    }

    private void handleDataTrans(ChannelHandlerContext ctx, NettyMessage msg) {
        handlerReceiveData(msg);
        /* 随路遥测推送 */
        List<DataTransmissionMessageBO> transDataList = msg.getTransDatas();
        if (CollectionUtil.isNotEmpty(transDataList)) {
            String frameRegex = (String) msg.getSatellite().getTelemetryParseConfig("遥测帧正则", String.class);
            transDataList.stream()
                    .filter(item -> TelemetryUtil.isSuccessBinFrame(HexUtil.hex2Bin(item.getFrame()), frameRegex))
                    .forEach(telemetryItem ->{
                        log.info("【{}】@ 随路遥测 {} ",msg.getSatellite().getCnName(),telemetryItem.getFrame());
                        telemetryReceiveHandler.channelRead0(ctx, new NettyMessage(InformationTypeEnum.TELEMETRY, msg.getSendSrc(), telemetryItem.getFrame(),msg.getSatellite()));
                    });
        }
    }

}