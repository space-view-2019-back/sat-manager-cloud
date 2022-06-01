package com.ht.cloud.netty.handler;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.FramePlayBackConfig;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dataHandler.DataTransmissionDataHandler;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.netty.cache.NettyCacheUtil;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.HWOBSUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.RegexUtil;
import com.ht.cloud.utils.ServiceUtil;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.RandomUtil;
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
     * 1分钟未收到数据判断为数据接收真正结束(time=min*60/triggerInterval)
     */
    private final Integer receiveEndJudgeTime = 1 * 60 / 10;

    public BaseClientHandler(BaseClient client) {
        this.client = client;
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, String msg) {
        this.timeCount = 0;
        Long satelliteId = this.client.getProviderTcp().getSatelliteId();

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
        if (!NettyCacheUtil.getReceivingStatus(satelliteId)) {
            try {
                this.onReceiveBegin();
            } catch (Exception e) {
                log.error(this.client.getProviderTcp().getTcpDesc() + "数传数据接收开始失败", e);
            }
        }

        /* 处理数传帧 */
        frames.forEach(frame -> {
            // log.info("{}收到数传帧数据{}", this.client.getProviderTcp().getTcpDesc(), frame);

            /* 判断是否遥测帧数据 */
            String telemetryRegex = "1ACFFC1D44C1(.*)";
            Matcher matcher = RegexUtil.getMatcher(telemetryRegex, frame);
            byte[] frameByte = HexUtil.hexToBytes(frame);
            if (matcher.find()) {
                if (!NettyCacheUtil.getTelemetryReceivingStatus(satelliteId)) {
                    /* 设置随路遥测接收状态为正在接收 */
                    NettyCacheUtil.setTelemetryReceivingStatus(satelliteId, true);
                    /* 通知遥测接收开始 */
                    ServiceUtil.serviceUtil.gateWayService.notifyTelemetryPlanStart(satelliteId);
                }

                /* 更新Redis中的遥测接收时间 */
                try {
                    String receiveKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_TELEMETRY_PROVIDER_SATELLITE, this.client.getProvider().getEnName(), this.client.getSatellite().getEnName());
                    ServiceUtil.getRedisService().set(receiveKey, "1", 10);
                } catch (Exception e) {
                    log.error("Redis异常，更新信息交互遥测接收时间失败！");
                }

                /* 将实时遥测记录到文件 */
                if (ObjectUtil.isNull(NettyCacheUtil.getTelemetryDatFile(satelliteId))
                        || ObjectUtil.isNull(NettyCacheUtil.getTelemetryDatOutputStream(satelliteId))) {
                    /* 若dat文件或输出流为空，则新创建 */
                    BDataTransmissionTask task = NettyCacheUtil.getCurrentTask(satelliteId);
                    String datFileName = String.format(
                            "realtimeFrameData_%s_%s_%s.dat"
                            , task.getId()
                            , DateUtil.format(task.getScheduledStartTime(), "yyyyMMddHHmmss")
                            , RandomUtil.randomInt(10000));
                    File datFile = new File(System.getProperty("java.io.tmpdir") + File.separator + datFileName);
                    FileOutputStream outputStream = null;
                    // 创建文件
                    try {
                        datFile.createNewFile();
                        outputStream = new FileOutputStream(datFile, true);
                    } catch (Exception e) {
                        log.error("实时数传中遥测帧dat文件或输出流创建失败！");
                    }
                    // 记录到cache
                    NettyCacheUtil.setTelemetryDatFile(satelliteId, datFile);
                    NettyCacheUtil.setTelemetryDatOutputStream(satelliteId, outputStream);
                } else {
                    /* dat文件与输出流都不为空，记录遥测帧数据到文件中 */
                    try {
                        NettyCacheUtil.getTelemetryDatOutputStream(satelliteId).write(frameByte);
                    } catch (IOException e) {
                        log.error("实时数传中遥测帧dat输出流写入失败！");
                    }
                }

                /* 实时遥测帧数据发送到遥测微服务解析 */
                log.info("{}数传帧{}中含有遥测帧,准备发送到遥测解析微服务...", this.client.getProviderTcp().getTcpDesc(), frame);
                FramePlayBackConfig config = new FramePlayBackConfig();
                config.setSatelliteId(satelliteId);
                config.setHexData(frame);
                config.setTelemetryPlanId(NettyCacheUtil.getCurrentTask(satelliteId).getId());
                config.setInsertTime(LocalDateTime.now());
                config.setInterval(0);
                config.setNeedPushByWebSocket(true);
                config.setNeedHealthCheck(true);
                config.setNeedCorrectTime(true);
                config.setSkipDelayedPackage(false);
                CommonResponse<Object> response = ServiceUtil.serviceUtil.gateWayService.playBackString(config);
                if (response.isStatus()) {
                    log.info("{}数传帧{}中遥测帧成功发送到遥测解析微服务！！！", this.client.getProviderTcp().getTcpDesc(), frame);
                } else {
                    log.error("{}数传帧{}中遥测帧送到遥测解析微服务失败！原因：{}", this.client.getProviderTcp().getTcpDesc(), frame, response.getMsg());
                }
            }

            /* 数传帧解析 */
            try {
                NettyCacheUtil.getHandler(satelliteId).handleFrame(frameByte);
            } catch (Exception e) {
                e.printStackTrace();
            }
        });

        /* 防内存泄露 手动释放 */
        ReferenceCountUtil.release(msg);
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.error("{}netty异常，{}", this.client.getProviderTcp().getTcpDesc(), cause);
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
                    // do nothing...
                    break;
                default:
            }
        } else {
            super.userEventTriggered(ctx, evt);
        }
    }

    protected void onReaderIdle(ChannelHandlerContext ctx) {
        Long satelliteId = this.client.getProviderTcp().getSatelliteId();
        ++this.timeCount;
        /* 若一定时间未收到消息，发送数传接收结束信息 */
        if (NettyCacheUtil.getReceivingStatus(satelliteId)) {
            this.onReceiveSuspended();
        }

        /* 30s内没收到消息 直接断线重连 */
        if (this.timeCount == 3) {
            this.client.reconnect();
            this.timeCount = 0;
            // log.info("{}30s未收到数据断线重连！", this.client.getProviderTcp().getTcpDesc());
        }

        if (ObjectUtil.isNotNull(NettyCacheUtil.getReceiveStartTime(satelliteId))) {
            NettyCacheUtil.increaseReaderIdleCount(satelliteId);
            Integer readerIdleCount = NettyCacheUtil.getReaderIdleCount(satelliteId);

            String formattedStartTime = DateUtil.formatByDefault(NettyCacheUtil.getReceiveStartTime(satelliteId));
            if (readerIdleCount < this.receiveEndJudgeTime) {
                log.info("{}接收完毕计时{}/{},开始时间为{}", this.client.getProviderTcp().getTcpDesc(), readerIdleCount, this.receiveEndJudgeTime, formattedStartTime);
            } else {
                /* 数传数据接收结束 */
                try {
                    this.onReceiveFinish();
                } catch (Exception e) {
                    log.error(this.client.getProviderTcp().getTcpDesc() + "数传数据接收结束失败", e);
                }
            }
        }
    }

    protected void onWriterIdle(ChannelHandlerContext ctx) {
        /* 发送心跳 */
        ByteBuf byteBuf = Unpooled.copiedBuffer("1", CharsetUtil.UTF_8);
        ByteBuf heartbeatSequence = Unpooled.unreleasableBuffer(byteBuf);
        ctx.writeAndFlush(heartbeatSequence.duplicate());
    }

    /**
     * 数传接收开始
     */
    private void onReceiveBegin() throws Exception {
        Long satelliteId = this.client.getProviderTcp().getSatelliteId();
        /* 设置数传状态为接收开始 && 重置接收空闲计数 */
        NettyCacheUtil.setReceivingStatus(satelliteId, true);
        NettyCacheUtil.setReaderIdleCount(satelliteId, 0);

        LocalDateTime taskStartTime = LocalDateTime.now();
        log.info("{}数传接收开始！", this.client.getProviderTcp().getTcpDesc());

        /* 数传接收首次开始 */
        if (ObjectUtil.isNull(NettyCacheUtil.getReceiveStartTime(satelliteId))) {
            log.info("{}onReaderIdleCount重置！", this.client.getProviderTcp().getTcpDesc());
            NettyCacheUtil.setReceiveStartTime(satelliteId, taskStartTime);
        }

        /* 找到当前圈次对应的数传任务 */
        int threshold = Integer.parseInt(ServiceUtil.serviceUtil.customizedEnumerate23Service.getValue("HandleDataTransmissionFileTaskTimeThreshold"));
        if (ObjectUtil.isNull(NettyCacheUtil.getCurrentTask(satelliteId))) {
            /* 查找是否存在符合条件的任务 */
            List<BDataTransmissionTask> tasks = ServiceUtil.serviceUtil.dataTransmissionTaskService.lambdaQuery()
                    .eq(BDataTransmissionTask::getSatelliteId, this.client.getProviderTcp().getSatelliteId())
                    .between(BDataTransmissionTask::getScheduledStartTime, taskStartTime.minusMinutes(threshold), taskStartTime.plusMinutes(threshold))
                    .orderByDesc(BDataTransmissionTask::getScheduledStartTime)
                    .list();

            if (CollectionUtil.isEmpty(tasks)) {
                /* 计划外的数传圈次 */
                // 创建新的数传任务并持久化
                BDataTransmissionTask task = new BDataTransmissionTask();
                task.setScheduledStartTime(taskStartTime);
                task.setScheduledEndTime(taskStartTime.plusMinutes(30));
                task.setScheduledDuration(30 * 60);
                task.setMaxElevation(0.0F);
                task.setMinElevation(0.0F);
                task.setDescription("实时数传解析自动创建的圈次");
                task.setSatelliteId(this.client.getProviderTcp().getSatelliteId());
                task.setActualStartTime(taskStartTime);
                task.setCreateTime(taskStartTime);
                task.setUpdateTime(taskStartTime);
                task.setDatFileParseFlag(0);
                task.setInstructionSendFlag(0);
                ServiceUtil.serviceUtil.dataTransmissionTaskService.save(task);
                NettyCacheUtil.setCurrentTask(satelliteId, task);
            } else {
                /* 计划中的数传圈次 */
                // 设置当前数传任务
                BDataTransmissionTask currentTask = tasks.get(0);
                NettyCacheUtil.setCurrentTask(satelliteId, currentTask);
                // 更新数传任务信息
                ServiceUtil.serviceUtil.dataTransmissionTaskService.lambdaUpdate()
                        .eq(BDataTransmissionTask::getId, currentTask.getId())
                        .set(ObjectUtil.isNull(currentTask.getActualStartTime()), BDataTransmissionTask::getActualStartTime, taskStartTime)
                        .set(BDataTransmissionTask::getDatFileParseFlag, 0)
                        .set(BDataTransmissionTask::getActualEndTime, null)
                        .set(BDataTransmissionTask::getUpdateTime, taskStartTime)
                        .update();
            }
        }

        /* 建立数传数据处理器 */
        if (ObjectUtil.isNull(NettyCacheUtil.getHandler(satelliteId))) {
            BDataTransmissionTask currentTask = NettyCacheUtil.getCurrentTask(satelliteId);

            String outputFolderPath = ServiceUtil.serviceUtil.customizedEnumerate23Service
                    .getValue("DataTransmissionOutputFolderPath")
                    + DateUtil.format(taskStartTime, "yyyyMMdd") + "/";
            File outputFolder = new File(outputFolderPath);
            if (!outputFolder.exists()) {
                outputFolder.mkdirs();
            }

            NettyCacheUtil.setHandler(satelliteId, new DataTransmissionDataHandler(satelliteId, currentTask.getId(), outputFolderPath));
        }
    }

    /**
     * 实时数传暂停（未收到数据10秒）
     */
    private void onReceiveSuspended() {
        Long satelliteId = this.client.getProviderTcp().getSatelliteId();
        /* 设置随路遥测接收结束 */
        NettyCacheUtil.setTelemetryReceivingStatus(satelliteId, false);
        /* 设置数传接收结束 */
        NettyCacheUtil.setReceivingStatus(satelliteId, false);
        log.info("{}数传接收结束！", this.client.getProviderTcp().getTcpDesc());
    }

    /**
     * 实时数传结束（未收到数据一段时间）
     */
    private void onReceiveFinish() throws Exception {
        Long satelliteId = this.client.getProviderTcp().getSatelliteId();
        Long taskId = NettyCacheUtil.getCurrentTask(satelliteId).getId();

        /* 记录遥测结束时间 */
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime endTime = now.minusSeconds(this.receiveEndJudgeTime * 10);
        ServiceUtil.serviceUtil.dataTransmissionTaskService.lambdaUpdate()
                .eq(BDataTransmissionTask::getId, taskId)
                .set(BDataTransmissionTask::getActualEndTime, endTime)
                .set(BDataTransmissionTask::getUpdateTime, now)
                .set(BDataTransmissionTask::getActualDuration, Duration.between(NettyCacheUtil.getReceiveStartTime(satelliteId), endTime).getSeconds())
                .update();

        // 解析结束
        NettyCacheUtil.getHandler(satelliteId).finish();

        /* 数传解析结束后更改文件名为指定格式，并发送到达通知 */
        ServiceUtil.serviceUtil.dataTransmissionController.changeNameAndNotify(satelliteId, taskId);

        /* 结束实时数传遥测帧的记录并上传到OBS上 */
        FileOutputStream outputStream = NettyCacheUtil.getTelemetryDatOutputStream(satelliteId);
        if (ObjectUtil.isNotNull(outputStream)) {
            try {
                outputStream.close();
            } catch (IOException e) {
                log.error("实时数传中遥测帧dat输出流关闭失败！");
            }
        }
        File datFile = NettyCacheUtil.getTelemetryDatFile(satelliteId);
        if (ObjectUtil.isNotNull(datFile)) {
            String datFileName = datFile.getName();
            String bucketFilePath = "realtime_frame_dat/" + datFileName;
            HWOBSUtil.multipartUpload("qxsjcloud", bucketFilePath, datFile);
            log.info("实时数传中遥测帧dat文件已上传到OBS，文件名{}", datFileName);
        }

        /* 重置状态 */
        NettyCacheUtil.setReceiveStartTime(satelliteId, null);
        NettyCacheUtil.setReaderIdleCount(satelliteId, 0);
        NettyCacheUtil.setCurrentTask(satelliteId, null);
        NettyCacheUtil.setHandler(satelliteId, null);
        NettyCacheUtil.setTelemetryDatFile(satelliteId, null);
        NettyCacheUtil.setTelemetryDatOutputStream(satelliteId, null);

        log.info("{}触发文件解析,数据接收结束时间{}", this.client.getProviderTcp().getTcpDesc(), endTime);

        /* 通知数传任务结束 */
        ServiceUtil.serviceUtil.gateWayService.notifyDataTransmissionTaskEnd(taskId);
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
}