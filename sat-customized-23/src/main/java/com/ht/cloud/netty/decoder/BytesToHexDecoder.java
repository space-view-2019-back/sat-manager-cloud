package com.ht.cloud.netty.decoder;

import com.ht.cloud.utils.HexUtil;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToMessageDecoder;

import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description: 自定义解码器
 * @author: JiachengLai
 * @create: 2027-07-23
 **/

public class BytesToHexDecoder extends MessageToMessageDecoder<ByteBuf> {
    @Override
    protected void decode(ChannelHandlerContext ctx, ByteBuf buffer, List<Object> out) {
        byte[] b = new byte[buffer.readableBytes()];
        buffer.readBytes(b);
        if (b.length == 0) {
            return;
        }
        out.add(HexUtil.bytesToHex(b));
    }
}
