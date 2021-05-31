package com.ht.cloud.netty.handler.receive;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.InformationTypeEnum;
import com.ht.cloud.factory.netty.InstructionFactory;
import com.ht.cloud.factory.provider.ProviderFactory;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.netty.handler.BaseHandler;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.MarkdownUtil;
import com.ht.cloud.utils.ServiceUtil;

import io.netty.channel.ChannelHandlerContext;
import io.netty.util.ReferenceCountUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: SatManager
 * @description: 京师一号遥测接收解析客户端
 * @author: JiachengLai
 * @create: 2020-01-14
 **/
@Slf4j
public class BaseReceiveHandler extends BaseHandler {

    private ConcurrentHashMap<Long, BTelemetryPlan> currentPlanMap = new ConcurrentHashMap<>();

    private boolean isReceiving = false;// 遥测参数接收是否开始

    public BaseReceiveHandler(BaseClient client) {
        super(client);
    }
    
    private synchronized boolean putToText(String telemetryDemoData) {
        try {
            File file = new File("C:\\Users\\AA\\Desktop\\test\\test_new.txt");
            BufferedWriter output = new BufferedWriter(new FileWriter(file, true));
            output.write(telemetryDemoData);
            log.info("write to txt....");
            output.write("\r\n");// 换行
            output.flush();
            output.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
        return true;
    }

    public BaseReceiveHandler(BProviderTcp providerTcp) {
        super(providerTcp);
    }
    @Override
    protected void channelRead0(ChannelHandlerContext ctx, String msg) {
        ProviderFactory factory = client.getProviderFactory();
        /*补全卫星标识占位*/
        factory.parseHexData(HexUtil
            .toFixedLengthHexString(0L, client.getProviderFactory().getSatelliteConfig().getCodeLength()).concat(msg));
        // 重置计数
        String redCountKey =
            String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_COUNT, factory.getSatellite().getEnName());
        ServiceUtil.util.redisService.del(redCountKey);
        /*指令应答*/
        if (InformationTypeEnum.ACK.equals(factory.getInformationType())) {
            BaseInstructionClient instructionClient= InstructionFactory.getClient(getClient().getProvider().getId(),
                getClient().getProviderTcp().getSatelliteId());
            if (null != instructionClient) {
                instructionClient.stationAck(factory.getSatellite().getId(), factory.isSuccessAck());
            }
            return;
            /*心跳不需要处理*/
        } else if (InformationTypeEnum.HEARTBEAT.equals(factory.getInformationType())) {
            return;
        }
        
//        String satHex =
//            HexUtil.toFixedLengthHexString(Long.valueOf(client.getProviderFactory().getSatellite().getCatalogNumber()),
//                client.getProviderFactory().getSatelliteConfig().getCodeLength());
//        putToText(satHex.concat(msg));
//        if(!StringUtils.isEmpty(satHex)) {
//            return;
//        }
        
        /*处理遥测帧和遥测帧回放*/
        String redKey =
            String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_SERVER_TIME, factory.getProvider().getEnName());
        /* 判读是否已经记录入境 */
        if (null == ServiceUtil.util.redisService.hGet(redKey, factory.getSatellite().getEnName())) {
            /* 卫星记录入境时间*/
            String redVal = DateUtil.formatByDefault(LocalDateTime.now());
            ServiceUtil.util.redisService.hSet(redKey, factory.getSatellite().getEnName(), redVal);
            this.onReceiveBegin(factory.getSatellite());
        }
        // 异步推送至MQ进行遥测数据解析,默认三秒超时
        TcpDataMessage tcpData = new TcpDataMessage(factory.getSatellite().getId(),
            factory.getTelemetryData(),currentPlanMap.get(factory.getSatellite().getId()).getId(), true);
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_TCP_DATA_MSG, tcpData);
        /* 释放资源 */
        ReferenceCountUtil.release(msg);
    }

    @Override
    protected void onReaderIdle(ChannelHandlerContext ctx) {
        ++this.timeCount;
        /* 若一定时间未收到消息,需要找出所有供应商下正在过境的卫星,发送遥测参数接收结束 */
        if (this.isReceiving) {
            ServiceUtil.util.satelliteService.receiveFinish(client.getProvider(),
                client.getProviderTcp().getSatellite());
            this.isReceiving = false;
        }
        ServiceUtil.util.satelliteService.validateSatelliteExit(client.getProvider(),
            client.getProviderTcp().getSatellite());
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
    protected void onAllIdle(ChannelHandlerContext ctx) {}

    private void onReceiveBegin(BSatellite satellite) {
        this.isReceiving = true;
        LocalDateTime now = DateUtil.nowWithoutMillisecond();
        /* 发送遥测参数接收开始消息到钉钉 */
        String warningMsg = MarkdownUtil.generateBoldContent("遥测参数接收开始");
        BSatellite satelliteInfo = ServiceUtil.util.satelliteService.getEntityBySatelliteId(satellite.getId());
        DingTalkMessage msg = new DingTalkMessage(satellite.getId(), satelliteInfo.getCnName(), warningMsg,
            DingTalkLogEnum.EXIT_ENTRY.getValue());
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG, msg);
        log.info("{} 发送遥测参数接收开始消息到钉钉", satellite.getCnName());
       
        BaseInstructionClient instructionClient= InstructionFactory.getClient(getClient().getProvider().getId(),
            getClient().getProviderTcp().getSatelliteId());
        
        /* 唤醒指令发送程序 */
        if (null != instructionClient) {
            instructionClient.getInstructions(satellite);
        }
        
        /* 找到本圈次 */
        if (currentPlanMap.get(satellite.getId()) == null) {
            List<BTelemetryPlan> plans = ServiceUtil.util.telemetryPlanService.lambdaQuery()
                .eq(BTelemetryPlan::getSatelliteId, satellite.getId())
                .between(BTelemetryPlan::getScheduledStartTime, now.minusMinutes(15), now.plusMinutes(15))
                .orderByAsc(BTelemetryPlan::getScheduledStartTime).list();
            if (plans.size() == 0) {
                // 该圈次不是计划中圈次
                BTelemetryPlan plan = new BTelemetryPlan();
                plan.setScheduledStartTime(now);
                plan.setScheduledEndTime(now.plusMinutes(30));
                plan.setActualStartTime(now);
                plan.setIsAutoAdd(true);
                plan.setSatelliteId(satellite.getId());
                plan.setStation("未知");
                String enName = satellite.getEnName().toUpperCase();
                plan.setCode(enName + "_" + DateUtil.format(now, "yyMMddHHmm"));
                plan.setUpdateTime(now);
                plan.setIsAutoAdd(true);
                ServiceUtil.util.telemetryPlanService.save(plan);
                log.info("{} ,{}该圈次不是计划中圈次，已自动添加", satellite.getCnName(), plan.getId());
                currentPlanMap.put(satellite.getId(), plan);
            } else {
                BTelemetryPlan currentPlan = plans.get(0);
                // 该圈次是计划中圈次，记录遥测开始时间
                currentPlanMap.put(satellite.getId(), currentPlan);
                ServiceUtil.util.telemetryPlanService.lambdaUpdate().eq(BTelemetryPlan::getId, currentPlan.getId())
                    .set(currentPlan.getActualStartTime() == null, BTelemetryPlan::getActualStartTime, now)
                    .set(BTelemetryPlan::getActualEndTime, null).set(BTelemetryPlan::getUpdateTime, now).update();
                log.info("{} ,{}是计划中圈次，记录遥测开始时间", satellite.getCnName(), currentPlan.getId());
            }
        }

        // 标识当前卫星过境，保留对应的圈次信息到缓存,等待下一个圈次
        String redisKey =
            String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_ID_TELEMETRY_PLAN, satellite.getId());
        ServiceUtil.util.redisService.set(redisKey, currentPlanMap.get(satellite.getId()).getId());

        /* 通知 user模块，卫星过境 */
         ServiceUtil.util.satUserFeignService.pushUserSatelliteMsg(satellite.getId(), 1);
    }

}