package com.ht.info.netty.handler.receive;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

import com.ht.info.constant.RedisGlobalConstant;
import com.ht.info.constant.SystemGlobalConstant;
import com.ht.info.entity.BSatellite;
import com.ht.info.entity.BTelemetryPlan;
import com.ht.info.netty.client.receive.BNU1ReceiveClient;
import com.ht.info.netty.handler.BaseClientHandler;
import com.ht.info.utils.DBUtil;
import com.ht.info.utils.DateUtil;
import com.ht.info.utils.MarkdownUtil;
import com.ht.info.utils.netty.NettyClientUtil;
import com.ht.info.vo.WarningInfo;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import io.netty.util.CharsetUtil;
import io.netty.util.ReferenceCountUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: SatManager
 * @description: 京师一号遥测接收解析客户端
 * @author: JiachengLai
 * @create: 2020-01-14
 **/
@Slf4j
public class BNU1ReceiveClientHandler extends BaseClientHandler {
    private final int satelliteId = 2;
    private boolean isReceiving = false;// 遥测参数接收是否开始
    private int timeCount;// 30s未发生通信断开重连计时
    private BTelemetryPlan currentPlan;

    public BNU1ReceiveClientHandler(BNU1ReceiveClient client, String handlerDesc) {
        super(client, handlerDesc);
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, String msg) {
        log.info(this.handlerDesc + "===>>>  开始解析  ");
        
    	/* 拆包器拆包后加上拆包字符 */
        msg = "1ACFFC1D" + msg;
        /* 根据正则表达式拆分遥测帧 */
//        String regex = "1ACFFC1D\\w{1016}";
       
//        List<String> telemetryFrameList = TelemetryUtil.getFrameListByTcpData(regex, msg);

        /* 解析不出合规数据，释放并返回 */
//        if (telemetryFrameList.isEmpty()) {
            /* 防内存泄露 手动释放 */
//            ReferenceCountUtil.release(msg);
//            return;
//        }

        /* 钉钉提示遥测参数接收开始 */
        if (!this.isReceiving) {
            this.onReceiveBegin();
        }

        //#### call 微服务 进行遥测数据解析
        //service.call(msg);
        
        
        /* 解析遥测帧 */
//        telemetryFrameList.forEach(frame -> {
//            log.info(this.handlerDesc + "收到服务端信息：" + frame);
//            try {
//                TelemetryUtil.handleTelemetryFrame(frame);// 处理接收到的遥测帧数据
//            } catch (Exception e) {
//                log.error(this.handlerDesc + "Netty接收到遥测帧处理异常", e);
//            }
//        });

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
        /* 若一定时间未收到消息，发送遥测参数接收结束 */
        if (this.isReceiving) {
            this.onReceiveFinish();
        }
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
        ByteBuf byteBuf = Unpooled.copiedBuffer("1", CharsetUtil.UTF_8);
        ByteBuf HEARTBEAT_SEQUENCE = Unpooled.unreleasableBuffer(byteBuf);
        ctx.writeAndFlush(HEARTBEAT_SEQUENCE.duplicate());
    }

    @Override
    protected void onAllIdle(ChannelHandlerContext ctx) {
    }

    private void onReceiveBegin() {
        this.isReceiving = true;
        LocalDateTime now = DateUtil.nowWithoutMillisecond();
        /* 发送遥测参数接收开始消息到钉钉 */
        String warningMsg = MarkdownUtil.generateBoldContent("遥测参数接收开始");
//        RobotHelperUtil.sendMessageByMarkdown(satelliteId, DingTalkLogEnum.EXIT_ENTRY
//                , SystemGlobalConstant.DING_TALK_MESSAGE_TITLE_BNU1, warningMsg
//                , null, false, true);
        /* 发送遥测参数接受开始消息到卫星轨道展示页面 */
        WarningInfo warningInfo = new WarningInfo(this.handlerDesc, warningMsg, new Date());
        Object[] objArray = {warningInfo,"trackDisplayPage"};
        DBUtil.dBUtil.redisTemplate.convertAndSend(RedisGlobalConstant.REDIS_SEND_NORMAI_INFO_CHANNEL, objArray);
        
        /* 清空历史错误记录数据 */
        // DataCacheUtil.satelliteIdBParamValueErrorMap.put(satelliteId, new HashMap<>());
        /* 唤醒指令发送程序 */
        NettyClientUtil.bnu1InstructionClient.getInstructions();
        /* 找到本圈次 */
        if (this.currentPlan == null) {
            List<BTelemetryPlan> plans = DBUtil.dBUtil.telemetryPlanService.lambdaQuery()
                    .eq(BTelemetryPlan::getSatelliteId, this.satelliteId)
                    .between(BTelemetryPlan::getScheduledStartTime, now.minusMinutes(15), now.plusMinutes(15))
                    .orderByAsc(BTelemetryPlan::getScheduledStartTime)
                    .list();
            if (plans.size() == 0) {
                // 该圈次不是计划中圈次
                BTelemetryPlan plan = new BTelemetryPlan();
                plan.setScheduledStartTime(now);
                plan.setScheduledEndTime(now.plusMinutes(30));
                plan.setActualStartTime(now);
                plan.setIsAutoAdd(true);
                plan.setSatelliteId(this.satelliteId);
                plan.setStation("未知");
                
                //从Redis 里面获取
                BSatellite satellite = DBUtil.dBUtil.satelliteService.getEntityByCache(this.satelliteId);
                
                String enName = satellite.getEnName().toUpperCase();
                plan.setCode(enName + "_" + DateUtil.format(now, "yyMMddHHmm"));
                plan.setUpdateTime(now);
                plan.setIsAutoAdd(true);
                DBUtil.dBUtil.telemetryPlanService.save(plan);
                this.currentPlan = plan;
            } else {
                // 该圈次是计划中圈次，记录遥测开始时间
                this.currentPlan = plans.get(0);
                DBUtil.dBUtil.telemetryPlanService.lambdaUpdate()
                        .eq(BTelemetryPlan::getId, this.currentPlan.getId())
                        .set(currentPlan.getActualStartTime() == null, BTelemetryPlan::getActualStartTime, now)
                        .set(BTelemetryPlan::getActualEndTime, null)
                        .set(BTelemetryPlan::getUpdateTime, now)
                        .update();
            }
        }
    }

    private void onReceiveFinish() {
        this.isReceiving = false;
        /* 发送遥测参数接收结束消息到钉钉 */
        String warningMsg = MarkdownUtil.generateBoldContent("遥测参数接收结束");
//        RobotHelperUtil.sendMessageByMarkdown(satelliteId, DingTalkLogEnum.EXIT_ENTRY
//                , SystemGlobalConstant.DING_TALK_MESSAGE_TITLE_BNU1, warningMsg
//                , null, false, true);
        /* 发送遥测参数接受开始消息到卫星轨道展示页面 */
        WarningInfo warningInfo = new WarningInfo(this.handlerDesc, warningMsg, new Date());
        Object[] objArray = {warningInfo,"trackDisplayPage"};
        DBUtil.dBUtil.redisTemplate.convertAndSend(RedisGlobalConstant.REDIS_SEND_NORMAI_INFO_CHANNEL, objArray);
        
        
        //@@@@
        //InfoWebSocket.sendNormaIlnfo(JSON.toJSONString(warningInfo), "trackDisplayPage");
        /* 停止指令发送程序 */
        NettyClientUtil.bnu1InstructionClient.interruptSendError("遥测接收结束,指令上注程序停止");
        /* 记录遥测结束时间 */
        LocalDateTime now = DateUtil.nowWithoutMillisecond();
        LocalDateTime actualEndTime = now.minusSeconds(SystemGlobalConstant.PLAN_END_JUDGEMENT_TIME);
        Boolean isAutoAdd = this.currentPlan.getIsAutoAdd();
        DBUtil.dBUtil.telemetryPlanService.lambdaUpdate()
                .eq(BTelemetryPlan::getId, this.currentPlan.getId())
                .set(isAutoAdd, BTelemetryPlan::getScheduledEndTime, actualEndTime)
                .set(BTelemetryPlan::getActualEndTime, actualEndTime)
                .set(BTelemetryPlan::getUpdateTime, now)
                .update();
        this.currentPlan = null;
    }
}