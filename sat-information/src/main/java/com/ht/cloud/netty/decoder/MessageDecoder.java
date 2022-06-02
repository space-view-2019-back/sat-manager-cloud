package com.ht.cloud.netty.decoder;

import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.enums.InformationTypeEnum;
import com.ht.cloud.factory.provider.SatProvider;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.vo.NettyMessage;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;

@Slf4j
public class MessageDecoder extends LengthFieldBasedFrameDecoder {

    private SatProvider satProvider = null;

    //头部信息的大小
    private int headerSize = 0;

    private String msgHdr;
  
     public MessageDecoder(BProviderTcp providerTcp) {
         super(1024*20, 0, 0);
         satProvider = new SatProvider(providerTcp);
         headerSize = (satProvider.getDataLenthConfig().getCodeOffset()+satProvider.getDataLenthConfig().getCodeLength() )/2;
         msgHdr = satProvider.getProvider().getName()+""+satProvider.getSatellite().getCnName();
     }
  
     @Override
     protected NettyMessage decode(ChannelHandlerContext ctx, ByteBuf in) throws Exception {
         if (ObjectUtils.isEmpty(in)) {
             log.error("Buffer is null");
             return null;
         }

         int curLength = in.readableBytes();
         if (curLength <= headerSize) {
             log.error("{} 头部长度不够{}，当前长度：{}，等待信息填充",msgHdr,headerSize,curLength);
             return null;
         }
         in.markReaderIndex();
         byte[] dst = new byte[headerSize];
         in.readBytes(dst);
         String hexData = HexUtil.bytesToHex(dst);
         NettyMessage msg =  satProvider.parseHexDataMessage(hexData);
         //解析出错，直接丢掉其他数据域
         if(ObjectUtils.isEmpty(msg)) {
             log.error("{} 错误数据，直接丢弃{}",msgHdr,hexData);
             return null;
         }
         int dataLength = msg.getDataLength();
         // 数据域长度不够，标记等待再次读取
         curLength = in.readableBytes();
         if (curLength < dataLength) {
             // log.error("{} 数据域长度不够{}，当前长度：{}，标记..",msgHdr,dataLength,curLength);
             in.resetReaderIndex();
             return null;
         }
         byte[] data = new byte[dataLength];
         in.readBytes(data);
         //心跳不打印日志，无需逻辑处理
         if (!InformationTypeEnum.HEARTBEAT.equals(msg.getTypeEnum())) {
             if (!InformationTypeEnum.DATA_TRANS.equals(msg.getTypeEnum())) {
                 log.info("解析信息：{}", msg.getLogBuffer().toString());
             }
             satProvider.parseDataContent(hexData, msg, HexUtil.bytesToHex(data));
         }
         return msg;
     }
 }