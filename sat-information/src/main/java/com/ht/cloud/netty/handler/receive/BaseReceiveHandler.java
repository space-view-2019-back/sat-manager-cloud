package com.ht.cloud.netty.handler.receive;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.commons.lang3.StringUtils;

import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.bo.StationInfo;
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
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.MarkdownUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.TelemetryUtil;

import cn.hutool.core.util.ObjectUtil;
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

    public BaseReceiveHandler(BaseClient client) {
        super(client);
    }

    public BaseReceiveHandler(BProviderTcp providerTcp, NettyServer server) {
        super(providerTcp);
    }
    
    @Override
    protected void channelRead0(ChannelHandlerContext ctx, String msg) {
        ProviderFactory factory = client.getProviderFactory();
        try {
            factory.parseHexData(HexUtil
                    .toFixedLengthHexString(0L, client.getProviderFactory().getSatelliteConfig().getCodeLength()).concat(msg));
        } catch (Exception e) {
            log.info("{}##{} 遥测接收解析出错  ==》》》　{}", client.getProvider().getName(), client.getProviderTcp().getSatellite().getCnName(), msg);
            log.error(e.getMessage(), e);
            return;
        }
        switch (factory.getInformationType()) {
            /*【心跳】和【小环比对】,【应答】不需要处理*/
            case HEARTBEAT:
            case ACK:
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
            boolean isSuccessFrame = TelemetryUtil.isSuccessFrame(factory.getTelemetryData(), factory.getSatellite().getSignCode());
            log.info("校验数据 #{},code#{}》》》》结果为#{}",factory.getTelemetryData(), factory.getSatellite().getSignCode(),isSuccessFrame);
            if(!isSuccessFrame) {
                log.info("校验失败,疑似测试数据");
                ServiceUtil.util.redisService.hDel(satEndKey, SatInfoGlobalConstant.START);
                return;
            }
            try {
                this.onReceiveBegin(factory);
            }catch (Exception e) {
                log.error(e.getMessage(),e);
                ServiceUtil.util.redisService.hDel(satEndKey, SatInfoGlobalConstant.START);
            }
        }
        //存放最新地面站标识
        String statcionKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION,factory.getSatellite().getId());
        ServiceUtil.util.redisService.set(statcionKey,factory.getStationBitMark());
        /*查询当前圈次*/
        String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_ID_TELEMETRY_PLAN,factory.getSatellite().getId());
        String telemetryId = ServiceUtil.util.redisService.get(telemetryKey).toString();
        
        String tStaKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_RECEIVE_STATION, telemetryId);
        Object satInfo = ServiceUtil.util.redisService.hGet(tStaKey,factory.getStationBitMark());
        StationInfo info = null;
        if (ObjectUtil.isEmpty(satInfo)) {
            info = new StationInfo(factory.getStationBitMark(), LocalDateTime.now());
        } else {
            info = JacksonUtil.parseObject(satInfo.toString(), StationInfo.class);
        }
        info.setEndTime(LocalDateTime.now());
        info.setAlreadyPushMsg(false);
        ServiceUtil.util.redisService.hSet(tStaKey, factory.getStationBitMark(), JacksonUtil.toJsonString(info));
        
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
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(factory.getSatellite().getId())), msg);
        log.info("{}#{} 发送遥测参数接收开始消息到钉钉",factory.getProvider().getName(),satellite.getCnName());
        //标识当前卫星所属的接收serviceID
        ServiceUtil.util.redisService.set(String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_MARK,satellite.getId()),factory.getServiceId());
        
        BProviderTcp recInfo =   getClient().getProviderTcp();
        BProviderTcp insInfo = ServiceUtil.util.providerTcpService.getProviderTcp(recInfo.getProviderId(), recInfo.getSatelliteId(), 2, recInfo.getIsTest());
        BaseInstructionClient instructionClient = InstructionFactory.getClient(insInfo.getId());
        /*遥测圈次为空*/
        String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_ID_TELEMETRY_PLAN,factory.getSatellite().getId());
        Object keyObj = ServiceUtil.util.redisService.get(telemetryKey);
        Long telemetryId = null;
        if (ObjectUtil.isEmpty(keyObj)) {
            //标识圈次开始信息
            ServiceUtil.util.redisService.set(String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_ING_PRO_ID_SAT_ID,factory.getProvider().getId(),satellite.getId()),"1");
            BTelemetryPlan currentPlan = null;
            /* 找到本圈次 */
            List<BTelemetryPlan> plans = ServiceUtil.util.telemetryPlanService.lambdaQuery()
                    .eq(BTelemetryPlan::getSatelliteId, satellite.getId())
                    .between(BTelemetryPlan::getScheduledStartTime, now.minusMinutes(15), now.plusMinutes(15))
                    .isNull(BTelemetryPlan::getActualEndTime)
                    .eq(BTelemetryPlan::getStatus, TaskStatusEnum.NORMAL.getStatus())
                    .orderByAsc(BTelemetryPlan::getScheduledStartTime).list();
            BStation bitMarkStation = ServiceUtil.util.stationService.lambdaQuery().eq(BStation::getBitMark, factory.getStationBitMark()).one();
            if(bitMarkStation == null) {
                String staMsgFmt = " %s【%s】出现未知地面站标识【%s】";
                String staWarningMsg = String.format(staMsgFmt,factory.getProvider().getName(),factory.getSatellite().getCnName(), factory.getStationBitMark()) ;
                DingTalkMessage staMsg = new DingTalkMessage(satellite.getId(), "检测到未知地面站", staWarningMsg, DingTalkLogEnum.STATION_EXCEPTION.getValue());
                ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(factory.getSatellite().getId())), staMsg);
            }
            if (plans.size() == 0) {
                // 该圈次不是计划中圈次
                currentPlan = new BTelemetryPlan();
                currentPlan.setScheduledStartTime(now);
                currentPlan.setScheduledEndTime(now.plusMinutes(30));
                currentPlan.setActualStartTime(now);
                currentPlan.setIsAutoAdd(true);
                currentPlan.setSatelliteId(satellite.getId());
                currentPlan.setReceiveStationId(0L);
                currentPlan.setSendStationId(0L);
                if (null != bitMarkStation) {
                    currentPlan.setReceiveStationId(bitMarkStation.getId());
                    currentPlan.setSendStationId(bitMarkStation.getId());
                }
                String enName = satellite.getEnName().toUpperCase();
                currentPlan.setCode(enName + "_" + DateUtil.format(now, "yyMMddHHmm"));
                currentPlan.setUpdateTime(now);
                currentPlan.setIsAutoAdd(true);
                ServiceUtil.util.telemetryPlanService.save(currentPlan);
                log.info("{} ,{}该圈次不是计划中圈次，已自动添加", satellite.getCnName(), currentPlan.getId());
                telemetryId = currentPlan.getId();
            } else {
                currentPlan = plans.get(0);
                // 该圈次是计划中圈次，记录遥测开始时间
                telemetryId = currentPlan.getId();
                ServiceUtil.util.telemetryPlanService.lambdaUpdate().eq(BTelemetryPlan::getId, currentPlan.getId())
                        .set(currentPlan.getActualStartTime() == null, BTelemetryPlan::getActualStartTime, now)
                        .set(BTelemetryPlan::getActualEndTime, null).set(BTelemetryPlan::getUpdateTime, now).update();
                log.info("{} ,{}是计划中圈次，记录遥测开始时间", satellite.getCnName(), currentPlan.getId());
            }
            /* 锁定指定遥控站点,避免自动指令发送出现异常 */
            String statcionKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION, currentPlan.getSatelliteId());
            BStation station =  ServiceUtil.util.stationService.getById(currentPlan.getSendStationId());
            if(null != station) {
                ServiceUtil.util.redisService.set(statcionKey.concat("lock"), station.getProviderId());
                ServiceUtil.util.redisService.set(statcionKey.concat("send"), station.getBitMark());
            }
            ServiceUtil.util.redisService.set(telemetryKey, telemetryId);
        }else {
            telemetryId = Long.valueOf(keyObj.toString());
        }
        /*队列可能暂停，唤醒指令发送程序 */
        if (null != instructionClient && null != telemetryId) {
            instructionClient.getInstructions(satellite, telemetryId);
        }
        try {
            /* 通知 user模块，遥测开始 */
            ServiceUtil.util.satUserFeignService.pushUserSatelliteMsg(satellite.getId(), satellite.getCnName().concat(StringUtils.SPACE).concat(title), "开始时间：".concat(DateUtil.formatByDefault(now)));
        } catch (Exception e) {
            log.info(e.getMessage(), e);
        }
    }
}