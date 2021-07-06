package com.ht.cloud.netty.decoder;

import com.ht.cloud.utils.HexUtil;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToMessageDecoder;

import java.util.List;

/**
 * @program: SatManager
 * @description: 自定义解码器
 * @author: JiachengLai
 * @create: 2020-01-14
 **/

public class BytesToHexDecoder extends MessageToMessageDecoder<ByteBuf> {
    @Override
    protected void decode(ChannelHandlerContext ctx, ByteBuf buffer, List<Object> out) throws Exception {
        byte[] b = new byte[buffer.readableBytes()];
        buffer.readBytes(b);
        if (b.length == 0) {
            return;
        }
        int hexLen = b.length << 1;
        out.add(HexUtil.bytesToFixedLengthHex(b, hexLen));
    }
}
