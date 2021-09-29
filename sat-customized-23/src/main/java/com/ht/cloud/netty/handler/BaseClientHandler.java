package com.ht.cloud.netty.handler;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.utils.*;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.EventLoop;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import io.netty.util.CharsetUtil;
import io.netty.util.ReferenceCountUtil;
import lombok.extern.slf4j.Slf4j;

import java.io.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-07-21
 **/
@Slf4j
public class BaseClientHandler extends SimpleChannelInboundHandler<String> {
    /**
     * BaseClient
     */
    protected BaseClient client;
    /**
     * 30s未发生通信断开重连计时
     */
    private int timeCount;
    /**
     * 数传接收是否开始
     */
    private boolean isReceiving = false;
    /**
     * 数传接收开始时间
     */
    private LocalDateTime receiveStartTime;
    /**
     * onReaderIdle函数触发次数，设置为10秒无数据触发一次，若onReaderIdleCount==60则代表10分钟未收到数传数据
     */
    private Integer onReaderIdleCount;
    /**
     * 当前数传圈次
     */
    private BDataTransmissionTask currentTask;
    /**
     * 10分钟未收到数据判断为数据接收真正结束
     */
    private final Integer receiveEndJudgeTime = 60;
    /**
     * 输出流
     */
    private BufferedOutputStream outputStream;
    /**
     * 输出文件名称
     */
    private String outputFilePath;

    public BaseClientHandler(BaseClient client) {
        this.client = client;
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, String msg) {
        this.timeCount = 0;

        /* 拆包器拆包后加上拆包字符 */
        msg = "1ACFFC1D44" + msg;

        /* 根据正则表达式拆分数传帧 */
        List<String> frames = this.getFrame(msg);

        /* 解析不出合规数据，释放并返回 */
        if (frames.isEmpty()) {
            /* 防内存泄露 手动释放 */
            ReferenceCountUtil.release(msg);
            return;
        }

        /* 数传接收开始处理事件 */
        if (!this.isReceiving) {
            this.onReceiveBegin();
        }

        /* 处理数传帧 */
        frames.forEach(frame -> {
            log.info("{}收到数传帧数据{}", this.client.getProviderTcp().getTcpDesc(), frame);

            /* 判断是否遥测帧数据 */
            String telemetryRegex = "1ACFFC1D44C1(.*)";
            Matcher matcher = RegexUtil.getMatcher(telemetryRegex, frame);
            if (matcher.find()) {
                /* 是遥测帧数据 */
                log.info("{}数传帧{}中含有遥测帧,已发送到遥测解析微服务", this.client.getProviderTcp().getTcpDesc(), frame);
                TcpDataMessage tcpData = new TcpDataMessage(8L, frame, this.currentTask.getId(), LocalDateTime.now(), true);
                ServiceUtil.serviceUtil.rocketMQTemplate.syncSendOrderly(RocketMQGlobalConstant.TOPIC_TCP_DATA_MSG, JacksonUtil.toJsonString(tcpData), String.valueOf(IdUtil.getSnowflake(1, 1).nextId()));
            }

            try {
                outputStream.write(HexUtil.hexToBytes(frame));
            } catch (IOException e) {
                e.printStackTrace();
            }
        });

        /* 防内存泄露 手动释放 */
        ReferenceCountUtil.release(msg);
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.info("{}netty异常，{}", this.client.getProviderTcp().getTcpDesc(), cause.getMessage());
        cause.printStackTrace();
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        /* 运行中断线重连 */
        final EventLoop eventLoop = ctx.channel().eventLoop();
        eventLoop.schedule(() -> client.doConnect(), 100, TimeUnit.MILLISECONDS);
        super.channelInactive(ctx);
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

    protected void onReaderIdle(ChannelHandlerContext ctx) {
        ++this.timeCount;
        /* 若一定时间未收到消息，发送遥测参数接收结束 */
        if (this.isReceiving) {
            this.onReceiveFinish();
        }
        /* 一定时间内没收到消息 直接断线重连 */
        if (this.timeCount == 12) {
            this.client.reconnect();
            this.timeCount = 0;
        }

        if (this.receiveStartTime != null) {
            ++onReaderIdleCount;

            String formattedStartTime = DateUtil.formatByDefault(this.receiveStartTime);
            if (onReaderIdleCount < this.receiveEndJudgeTime) {
                log.info("{}接收完毕计时{}/{},开始时间为{}", this.client.getProviderTcp().getTcpDesc(), this.onReaderIdleCount, this.receiveEndJudgeTime, formattedStartTime);
            }
            if (onReaderIdleCount >= this.receiveEndJudgeTime) {
                this.closeOutputStream();
                /* 数传文件接收结束，触发数传文件处理 */
                LocalDateTime now = LocalDateTime.now();
                LocalDateTime endTime = now.minusSeconds(this.receiveEndJudgeTime * 10);
                /* 记录遥测结束时间 */
                ServiceUtil.serviceUtil.dataTransmissionTaskService.lambdaUpdate()
                        .eq(BDataTransmissionTask::getId, this.currentTask.getId())
                        .set(BDataTransmissionTask::getActualEndTime, endTime)
                        .set(BDataTransmissionTask::getUpdateTime, now)
                        .set(BDataTransmissionTask::getActualDuration, Duration.between(receiveStartTime, endTime).getSeconds())
                        .update();

                this.receiveStartTime = null;
                this.onReaderIdleCount = 0;
                log.info("{}触发文件解析,数据接收结束时间{},数传文件路径{}", this.client.getProviderTcp().getTcpDesc(), endTime, this.outputFilePath);
                if (this.client.getProviderTcp().getSatelliteId() == 8L) {
                    ServiceUtil.serviceUtil.dataTransmissionController.handleDataTransmissionFile(8L, this.currentTask.getId(), this.outputFilePath);
                    File tempFile = new File(outputFilePath);
                    if (tempFile.exists()) {
                        tempFile.delete();
                    }
                    this.outputStream = null;
                    this.outputFilePath = null;
                    this.currentTask = null;
                }
            }
        }
    }

    protected void onWriterIdle(ChannelHandlerContext ctx) {
        ByteBuf byteBuf = Unpooled.copiedBuffer("1", CharsetUtil.UTF_8);
        ByteBuf HEARTBEAT_SEQUENCE = Unpooled.unreleasableBuffer(byteBuf);
        ctx.writeAndFlush(HEARTBEAT_SEQUENCE.duplicate());
    }

    protected void onAllIdle(ChannelHandlerContext ctx) {

    }

    /**
     * 数传接收开始
     */
    private void onReceiveBegin() {
        this.isReceiving = true;
        LocalDateTime now = LocalDateTime.now();
        log.info("{}数传接收开始！", this.client.getProviderTcp().getTcpDesc());
        /* 重置计数 */
        onReaderIdleCount = 0;
        if (receiveStartTime == null) {
            log.info("{}onReaderIdleCount重置！", this.client.getProviderTcp().getTcpDesc());
            receiveStartTime = LocalDateTime.now();
            try {
                /* 创建创建对应输出流 */
                String outputPath = ServiceUtil.serviceUtil.customizedEnumerate23Service.getValue("TcpDataTransmissionOutputPath") + DateUtil.format(now, "yyyyMMdd") + "/";
                File outputFolder = new File(outputPath);
                if (!outputFolder.exists()) {
                    outputFolder.mkdirs();
                }
                this.outputFilePath = outputPath + String.format("TcpDataTransmissionTempFile%s.dat", DateUtil.format(receiveStartTime, "yyyyMMdd_HHmmss"));
                this.outputStream = new BufferedOutputStream(new FileOutputStream(this.outputFilePath, true));
            } catch (FileNotFoundException e) {
                e.printStackTrace();
            }
        }
        /* 找到本圈次 */
        if (this.currentTask == null) {
            List<BDataTransmissionTask> tasks = ServiceUtil.serviceUtil.dataTransmissionTaskService.lambdaQuery()
                    .eq(BDataTransmissionTask::getSatelliteId, this.client.getProviderTcp().getSatelliteId())
                    .between(BDataTransmissionTask::getScheduledStartTime, now.minusMinutes(10), now.plusMinutes(10))
                    .orderByDesc(BDataTransmissionTask::getScheduledStartTime)
                    .list();

            if (CollectionUtil.isEmpty(tasks)) {
                /* 计划外的数传圈次 */
                BDataTransmissionTask dataTransmissionTask = new BDataTransmissionTask();
                dataTransmissionTask.setScheduledStartTime(this.receiveStartTime);
                dataTransmissionTask.setScheduledEndTime(this.receiveStartTime.plusMinutes(30));
                dataTransmissionTask.setScheduledDuration(1800);
                dataTransmissionTask.setMaxElevation(0.0F);
                dataTransmissionTask.setMinElevation(0.0F);
                dataTransmissionTask.setDescription("系统自动创建的非计划内数传圈次");
                dataTransmissionTask.setSatelliteId(this.client.getProviderTcp().getSatelliteId());
                dataTransmissionTask.setActualStartTime(this.receiveStartTime);
                dataTransmissionTask.setCreateTime(LocalDateTime.now());
                dataTransmissionTask.setUpdateTime(LocalDateTime.now());
                dataTransmissionTask.setDatFileParseFlag(0);
                dataTransmissionTask.setInstructionSendFlag(0);
                dataTransmissionTask.setDatFilePath(this.outputFilePath);
                ServiceUtil.serviceUtil.dataTransmissionTaskService.save(dataTransmissionTask);
                this.currentTask = dataTransmissionTask;
            } else {
                /* 计划中的数传圈次 */
                this.currentTask = tasks.get(0);
                ServiceUtil.serviceUtil.dataTransmissionTaskService.lambdaUpdate()
                        .eq(BDataTransmissionTask::getId, this.currentTask.getId())
                        .set(currentTask.getActualStartTime() == null, BDataTransmissionTask::getActualStartTime, now)
                        .set(BDataTransmissionTask::getDatFileParseFlag, 0)
                        .set(BDataTransmissionTask::getDatFilePath, this.outputFilePath)
                        .set(BDataTransmissionTask::getActualEndTime, null)
                        .set(BDataTransmissionTask::getUpdateTime, now)
                        .update();
            }
        }
    }

    private void onReceiveFinish() {
        this.isReceiving = false;
        log.info("{}数传接收结束！", this.client.getProviderTcp().getTcpDesc());
    }

    /**
     * 从推过来的TCP包中获取数传帧
     */
    private List<String> getFrame(String tcpData) {
        String regex = "1ACFFC1D44\\w{2038}";
        Matcher matcher = RegexUtil.getMatcher(regex, tcpData);

        List<String> frames = new ArrayList<>();
        while (matcher.find()) {
            frames.add(matcher.group());
        }
        return frames;
    }

    /**
     * 关闭文件输出流
     */
    private void closeOutputStream() {
        if (this.outputStream != null) {
            try {
                this.outputStream.flush();
                this.outputStream.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
}