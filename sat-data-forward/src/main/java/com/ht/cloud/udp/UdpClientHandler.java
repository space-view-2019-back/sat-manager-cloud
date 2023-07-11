package com.ht.cloud.udp;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.ht.cloud.tcp.NettyTcpServer;
import com.ht.cloud.util.CacheUtil;
import com.ht.cloud.util.HexUtil;
import com.ht.cloud.util.HttpUtil;
import com.ht.cloud.vo.UdpConfig;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.socket.DatagramPacket;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import lombok.extern.slf4j.Slf4j;

import java.net.InetSocketAddress;
import java.nio.charset.Charset;
import java.util.HashMap;
import java.util.Map;

@Slf4j
public class UdpClientHandler extends SimpleChannelInboundHandler<DatagramPacket> {

    //头部信息的大小
    private int headerSize = 28;
    private UdpConfig udpConfig;
    private boolean isWriteLog;
    private String filterDataType;

    public UdpClientHandler(UdpConfig udpConfig) {
        super();
        this.udpConfig = udpConfig;
        this.isWriteLog = StrUtil.isNotEmpty(udpConfig.getLogPath());
        FileUtil.mkdir(udpConfig.getLogPath());
        this.filterDataType = HexUtil.reverseHex(udpConfig.getDataType());
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt instanceof IdleStateEvent) {
            /* 发送心跳包 */
            IdleState state = ((IdleStateEvent) evt).state();
            if (IdleState.WRITER_IDLE.equals(state)) {
                writerData(ctx);
            }
        } else {
            super.userEventTriggered(ctx, evt);
        }
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) {
    }

    private void writerData(ChannelHandlerContext ctx) {
        ctx.writeAndFlush(new DatagramPacket(Unpooled.copiedBuffer("22", Charset.forName("UTF-8")), new InetSocketAddress("127.0.0.1", 10098)));
    }

    @Override
    protected void channelRead0(ChannelHandlerContext channelHandlerContext, DatagramPacket datagramPacket) {
        ByteBuf buf = datagramPacket.content();
        int len = buf.readableBytes();
        byte[] data = new byte[len];
        buf.readBytes(data);
        String hexData = HexUtil.bytesToHex(data);
        if (isWriteLog) {
            CacheUtil.writeLog(udpConfig.getLogPath(), hexData);
        }
        log.info("接收数据》》》 {}", hexData);
        if (hexData.length() < headerSize) {
            log.error("数据错误");
            return;
        }
        String dataType = hexData.substring(4 * 2, 8 * 2);
        //解析出错，直接丢掉其他数据域
        if (!filterDataType.equals(dataType)) {
            log.error("{} 错误数据，直接丢弃{}", filterDataType, dataType);
            return;
        }
        String packageData = hexData.substring(28 * 2),
                catalogNumber = hexData.substring(0, 4 * 2);
        NettyTcpServer server = CacheUtil.getServerMap().get(catalogNumber);
        if (ObjectUtil.isNotEmpty(server)) {
//            if (StrUtil.isNotEmpty(udpConfig.getFrameUrl())) {
//                Map<String, Object> paramMap = new HashMap<>();
//                paramMap.put("satelliteId", server.getTcpConfig().getSatelliteId());
//                paramMap.put("packageHexList", packageData);
//                String paramData = HttpUtil.requestByGateway(udpConfig.getFrameUrl(), paramMap);
//                server.writeMsg(paramData);
//            }
            server.writeMsg(packageData);
        } else {
            log.info("{} 未匹配到TCP服务端 {}", catalogNumber, CacheUtil.getServerMap().keySet());
        }
    }

}