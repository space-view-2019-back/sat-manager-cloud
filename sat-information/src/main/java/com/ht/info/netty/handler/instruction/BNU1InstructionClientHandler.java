package com.ht.info.netty.handler.instruction;

import com.ht.info.constant.RedisGlobalConstant;
import com.ht.info.netty.client.instruction.BNU1InstructionClient;
import com.ht.info.netty.handler.BaseClientHandler;
import com.ht.info.utils.DBUtil;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import io.netty.util.CharsetUtil;
import io.netty.util.ReferenceCountUtil;
import lombok.extern.log4j.Log4j;

/**
 * @program: SatManager
 * @description: 京师一号遥测接收解析客户端
 * @author: JiachengLai
 * @create: 2020-01-14
 **/
@Log4j
public class BNU1InstructionClientHandler extends BaseClientHandler {
    private final int satelliteId = 2;
    private boolean isReceiving = false;// 遥测参数接收是否开始
    private int timeCount;// 30s未发生通信断开重连计时

    public BNU1InstructionClientHandler(BNU1InstructionClient client, String handlerDesc) {
        super(client, handlerDesc);
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, String msg) {
        /* 防内存泄露 手动释放 */
        ReferenceCountUtil.release(msg);
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt instanceof IdleStateEvent) {
            /* 发送心跳包 */
            IdleState state = ((IdleStateEvent) evt).state();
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
    protected void onReaderIdle(ChannelHandlerContext ctx) {
        ++this.timeCount;
        /* 一定时间内没收到消息 直接断线重连 */
        if (this.timeCount == 3) {
        	//从redis 里获取对于的值
        	String checkKey = String.format(RedisGlobalConstant.NETTY_CLIENT_DISABLE_LOG_FLAG_KEY, this.handlerDesc);
        	DBUtil.dBUtil.redisTemplate.opsForValue().set(checkKey,true);
        	this.client.reconnect();
            this.timeCount = 0;
        }
    }

    @Override
    protected void onWriterIdle(ChannelHandlerContext ctx) {
        /* 发送心跳包 */
        ByteBuf byteBuf = Unpooled.copiedBuffer("1", CharsetUtil.UTF_8);
        ByteBuf HEARTBEAT_SEQUENCE = Unpooled.unreleasableBuffer(byteBuf);
        ctx.writeAndFlush(HEARTBEAT_SEQUENCE.duplicate());
    }

    @Override
    protected void onAllIdle(ChannelHandlerContext ctx) {
    }
}