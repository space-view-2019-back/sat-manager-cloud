package com.ht.cloud.netty.handler.receive;

import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SatInfoGlobalConstant;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.TaskStatusEnum;
import com.ht.cloud.factory.netty.InstructionFactory;
import com.ht.cloud.factory.provider.ProviderFactory;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.netty.handler.BaseHandler;
import com.ht.cloud.netty.server.NettyServer;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.MarkdownUtil;
import com.ht.cloud.utils.ServiceUtil;
import io.netty.channel.ChannelHandlerContext;
import io.netty.util.ReferenceCountUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

/**
 * @program: SatManager
 * @description: 京师一号遥测接收解析客户端
 * @author: JiachengLai
 * @create: 2020-01-14
 **/
@Slf4j
public class BaseReceiveHandler extends BaseHandler {

    public BaseReceiveHandler(BaseClient client) {
        super(client);
    }

    private synchronized boolean putToText(List<String> telemetryDemoDatas, ProviderFactory factory) {
        try {
            File file = new File("C:\\Users\\AA\\Desktop\\test\\0723_TL_XMU.txt");
            BufferedWriter output = new BufferedWriter(new FileWriter(file, true));
            for (String sendData : telemetryDemoDatas) {
                log.info("write to txt....");
                output.write(factory.generateTelemetryDemoData(sendData));
                output.write("\r\n");// 换行
            }
            output.flush();
            output.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
        return true;
    }

    public BaseReceiveHandler(BProviderTcp providerTcp, NettyServer server) {
        super(providerTcp);
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, String msg) {
        ProviderFactory factory = client.getProviderFactory();
//        ThreadUtil.safeSleep(1000);
//        String demoData = factory.generateTelemetryDemoData(SatInfoGlobalConstant.SPLIT_1ACFFC1D+msg);
//        if(!StringUtils.isEmpty(demoData)) {
//            putToText(demoData);
//            return;
//        }

//    List<String> tmpList = FileFix.readFileByBytes("C:\\Users\\AA\\Desktop\\test\\20210714_100000.dat", 26, 523);
//    if(CollectionUtil.isNotEmpty(tmpList)) {
//        putToText(tmpList,factory);
//        return;
//    }
        try {
            factory.parseHexData(HexUtil
                    .toFixedLengthHexString(0L, client.getProviderFactory().getSatelliteConfig().getCodeLength()).concat(msg));
        } catch (Exception e) {
            log.info("{}##{} 遥测接收解析出错  ==》》》　{}", client.getProvider().getName(), client.getProviderTcp().getSatellite().getCnName(), msg);
            log.error(e.getMessage(), e);
            return;
        }

        switch (factory.getInformationType()) {
            /*指令应答处理*/
            case ACK:
                BaseInstructionClient instructionClient = InstructionFactory.getClient(getClient().getProvider().getId(),
                        getClient().getProviderTcp().getSatelliteId());
                if (null != instructionClient) {
                    instructionClient.stationAck(factory.isSuccessAck());
                }
                return;
            /*【心跳】和【小环比对】不需要处理*/
            case HEARTBEAT:
            case SMALL_COMPARE:
                return;
            default:
                break;
        }
        client.setJobConnect(false);
        // 重置计数
        String redCountKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_COUNT, factory.getSatellite().getEnName());
        ServiceUtil.util.redisService.del(redCountKey);

        //标识接收活跃
        String receiveKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_PROVIDER_SATELLITE, factory.getProvider().getEnName(), factory.getSatellite().getEnName());
        ServiceUtil.util.redisService.set(receiveKey, "1", SatInfoGlobalConstant.PLAN_END_JUDGEMENT_TIME);

        //存放最新地面站标识
        String statcionKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION,factory.getSatellite().getId());
        if(!ServiceUtil.util.redisService.hasKey(receiveKey.concat("lock"))) {
            ServiceUtil.util.redisService.set(statcionKey,factory.getStationBitMark());
        }
        /*补全卫星标识占位*/
       /* String satHex =
           HexUtil.toFixedLengthHexString(Long.valueOf(client.getProviderFactory().getSatellite().getCatalogNumber()),
               client.getProviderFactory().getSatelliteConfig().getCodeLength());
       putToText(satHex.concat(msg));*/

        //遥测开始标记
        String satEndKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_TELEMETRY_END, factory.getSatellite().getEnName());
        /* 判读是否已经记录入境 */
        if (null == ServiceUtil.util.redisService.hGet(satEndKey, SatInfoGlobalConstant.START)) {
            String redKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_SERVER_TIME, factory.getSatellite().getEnName());
            /* 卫星记录入境时间*/
            String redVal = DateUtil.formatByDefault(LocalDateTime.now());
            ServiceUtil.util.redisService.hSet(satEndKey, SatInfoGlobalConstant.START, true);
            ServiceUtil.util.redisService.hDel(satEndKey, SatInfoGlobalConstant.END);
            ServiceUtil.util.redisService.set(redKey, redVal);
            this.onReceiveBegin(factory);
        }
        /*查询当前圈次*/
        String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_PROVIDER_SATELLITE_ID_TELEMETRY_PLAN, factory.getProvider().getId(), factory.getSatellite().getId());
        /*异步推送至MQ进行遥测数据解析,默认三秒超时*/
        TcpDataMessage tcpData = new TcpDataMessage(factory.getSatellite().getId()
                , factory.getTelemetryData(), Long.valueOf(ServiceUtil.util.redisService.get(telemetryKey).toString())
                , LocalDateTime.now(), true);
        ServiceUtil.util.rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_TCP_DATA_MSG, tcpData);
        /* 释放资源 */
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

    private void onReceiveBegin(ProviderFactory factory) {
        BSatellite satellite = factory.getSatellite();
        LocalDateTime now = DateUtil.nowWithoutMillisecond();
        /* 发送遥测参数接收开始消息到钉钉 */
        String title = "遥测参数接收开始";
        String warningMsg = MarkdownUtil.generateBoldContent(title);
        DingTalkMessage msg = new DingTalkMessage(satellite.getId(), satellite.getCnName(), warningMsg, DingTalkLogEnum.EXIT_ENTRY.getValue());
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG, msg);
        log.info("{} 发送遥测参数接收开始消息到钉钉", satellite.getCnName());

        BaseInstructionClient instructionClient = InstructionFactory.getClient(getClient().getProvider().getId(), getClient().getProviderTcp().getSatelliteId());

        /*遥测圈次为空*/
        String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_PROVIDER_SATELLITE_ID_TELEMETRY_PLAN,
                factory.getProvider().getId(), factory.getSatellite().getId());
        if (!ServiceUtil.util.redisService.hasKey(telemetryKey)) {
            Long telemetryId = null;
            /* 找到本圈次 */
            List<BTelemetryPlan> plans = ServiceUtil.util.telemetryPlanService.lambdaQuery()
                    .eq(BTelemetryPlan::getSatelliteId, satellite.getId())
                    .between(BTelemetryPlan::getScheduledStartTime, now.minusMinutes(15), now.plusMinutes(15))
                    .eq(BTelemetryPlan::getStatus, TaskStatusEnum.NORMAL.getStatus())
                    .orderByAsc(BTelemetryPlan::getScheduledStartTime).list();
            if (plans.size() == 0) {
                // 该圈次不是计划中圈次
                BTelemetryPlan plan = new BTelemetryPlan();
                plan.setScheduledStartTime(now);
                plan.setScheduledEndTime(now.plusMinutes(30));
                plan.setActualStartTime(now);
                plan.setStationId(telemetryId);
                plan.setIsAutoAdd(true);
                plan.setSatelliteId(satellite.getId());
                plan.setStation("未知");
                BStation station = ServiceUtil.util.stationService.lambdaQuery().eq(BStation::getBitMark, factory.getStationBitMark()).one();
                if (null != station) {
                    plan.setStationId(station.getId());
                    plan.setStation(station.getName().concat("_自动"));
                }
                String enName = satellite.getEnName().toUpperCase();
                plan.setCode(enName + "_" + DateUtil.format(now, "yyMMddHHmm"));
                plan.setUpdateTime(now);
                plan.setIsAutoAdd(true);
                ServiceUtil.util.telemetryPlanService.save(plan);
                log.info("{} ,{}该圈次不是计划中圈次，已自动添加", satellite.getCnName(), plan.getId());
                telemetryId = plan.getId();
            } else {
                BTelemetryPlan currentPlan = plans.get(0);
                // 该圈次是计划中圈次，记录遥测开始时间
                telemetryId = currentPlan.getId();
                ServiceUtil.util.telemetryPlanService.lambdaUpdate().eq(BTelemetryPlan::getId, currentPlan.getId())
                        .set(currentPlan.getActualStartTime() == null, BTelemetryPlan::getActualStartTime, now)
                        .set(BTelemetryPlan::getActualEndTime, null).set(BTelemetryPlan::getUpdateTime, now).update();
                log.info("{} ,{}是计划中圈次，记录遥测开始时间", satellite.getCnName(), currentPlan.getId());
            }
            ServiceUtil.util.redisService.set(telemetryKey, telemetryId);
            /* 唤醒指令发送程序 */
            if (null != instructionClient) {
                instructionClient.getInstructions(satellite, telemetryId);
            }
        }
        try {
            /* 通知 user模块，遥测开始 */
            ServiceUtil.util.satUserFeignService.pushUserSatelliteMsg(satellite.getId(), satellite.getCnName().concat(StringUtils.SPACE).concat(title), "开始时间：".concat(DateUtil.formatByDefault(now)));
        } catch (Exception e) {
            log.info(e.getMessage(), e);
        }
    }
}