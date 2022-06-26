package com.ht.cloud.netty.handler.receive;

import java.time.LocalDateTime;
import java.util.List;

import com.ht.cloud.bo.DataTransmissionMessageBO;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SatInfoGlobalConstant;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.InformationTypeEnum;
import com.ht.cloud.enums.ProviderTcpTypeEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.factory.netty.NettyHandlerFactory;
import com.ht.cloud.factory.provider.SatProvider;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.netty.handler.BaseHandler;
import com.ht.cloud.netty.server.NettyServer;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.TelemetryUtil;
import com.ht.cloud.vo.NettyMessage;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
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
public class DataTransmissionReceiveHandler extends BaseHandler {

    public DataTransmissionReceiveHandler(BaseClient client) {
        super(client);
        this.telemetryReceiveHandler = NettyHandlerFactory.getClient(client.getProviderTcp().getProviderId(),client.getProviderTcp().getSatellite().getCnName(), ProviderTcpTypeEnum.RECEIVE_TELEMETRY.getDesc());
    }
    
    public DataTransmissionReceiveHandler(BProviderTcp providerTcp, NettyServer server) {
        super(providerTcp);
    }

    private TelemetryReceiveHandler telemetryReceiveHandler;

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, NettyMessage msg) {
        SatProvider factory = client.getProviderFactory();
        if (InformationTypeEnum.DATA_TRANS.equals(msg.getTypeEnum())) {
            handleDataTrans(ctx, factory, msg);
        }
        /* 释放资源 */
        ReferenceCountUtil.release(msg);
    }

    private void handleDataTrans(ChannelHandlerContext ctx, SatProvider factory, NettyMessage msg) {
        client.setJobConnect(false);
        // 重置计数
        String redCountKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_COUNT_DATAT_RANS, factory.getSatellite().getEnName());
        ServiceUtil.util.redisService.del(redCountKey);

        //标识接收活跃
        String receiveKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_DATA_TRANS_PROVIDER_SATELLITE, factory.getProvider().getEnName(), factory.getSatellite().getEnName());
        ServiceUtil.util.redisService.set(receiveKey, "1", SatInfoGlobalConstant.PLAN_END_JUDGEMENT_TIME);

        //遥测开始标记
        String satEndKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_DATA_TRANS_END, factory.getSatellite().getEnName());
        List<DataTransmissionMessageBO> transDataList = msg.getTransDatas();

        /* 判读是否已经记录入境 */
        if (null == ServiceUtil.util.redisService.hGet(satEndKey, SatInfoGlobalConstant.START)) {
            String redKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_SERVER_TIME_DATA_TRANS, factory.getSatellite().getEnName());
            /* 卫星记录入境时间*/
            String redVal = DateUtil.formatByDefault(LocalDateTime.now());
            ServiceUtil.util.redisService.hSet(satEndKey, SatInfoGlobalConstant.START, true);
            ServiceUtil.util.redisService.hDel(satEndKey, SatInfoGlobalConstant.END);
            ServiceUtil.util.redisService.set(redKey, redVal);
            try {
                this.onReceiveBegin(factory, msg);
            } catch (Exception e) {
                log.error(e.getMessage(), e);
                ServiceUtil.util.redisService.hDel(satEndKey, SatInfoGlobalConstant.START);
            }
        }
        /*查询当前圈次*/
        Long taskId = Long.valueOf(ServiceUtil.util.redisService.hGet(RedisGlobalConstant.HASH_SMC_INFORMATION_SATELLITE_DATA_TRANS, factory.getSatellite().getId().toString()).toString());
        if (CollectionUtil.isNotEmpty(transDataList)) {
            transDataList.forEach(item -> {
                item.setTaskId(taskId);
            });

            /* 遥测数据先缓存至Redis*/
            pushTransDataToRedis(transDataList);
        }

        /* 随路遥测推送 */
        CachedThreadPoolSingleton.getInstance().execute(() ->
                msg.getTransDatas()
                        .stream()
                        .filter(item -> TelemetryUtil.isSuccessFrame(item.getFrame(), factory.getSatellite().getSignCode()))
                        .forEach(telemetryItem -> telemetryReceiveHandler.channelRead0(ctx, new NettyMessage(InformationTypeEnum.TELEMETRY, msg.getSendSrc(), telemetryItem.getFrame()))));
    }

    private void pushTransDataToRedis(List<DataTransmissionMessageBO> transDataList) {
        transDataList.forEach(transData -> {
            String redisKey = String.format(RedisGlobalConstant.LIST_SMC_INFORMATION_TRANS_DATA, transData.getTaskId());
            ServiceUtil.util.redisService.lPush(redisKey, JacksonUtil.toJsonString(transData));
        });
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

    private void onReceiveBegin(SatProvider factory, NettyMessage nettyMsg) {
        BSatellite satellite = factory.getSatellite();
        LocalDateTime now = DateUtil.nowWithoutMillisecond();
        /*遥测圈次为空*/
        Object keyObj = ServiceUtil.util.redisService.hGet(RedisGlobalConstant.HASH_SMC_INFORMATION_SATELLITE_DATA_TRANS, factory.getSatellite().getId().toString());
        Long telemetryId = null;
        BDataTransmissionTask addTask = null;
        if (ObjectUtil.isEmpty(keyObj)) {
            //标识圈次开始信息
            ServiceUtil.util.redisService.set(String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_ING_PRO_ID_SAT_ID, factory.getProvider().getId(), satellite.getId()), "1");
            /* 找到本圈次 */
            List<BDataTransmissionTask> plans = ServiceUtil.util.dataTransmissionTaskService.lambdaQuery()
                    .eq(BDataTransmissionTask::getSatelliteId, satellite.getId())
                    .between(BDataTransmissionTask::getScheduledStartTime, now.minusMinutes(30), now.plusMinutes(30))
                    .isNull(BDataTransmissionTask::getActualEndTime)
                    .orderByAsc(BDataTransmissionTask::getScheduledStartTime).list();
            BStation bitMarkStation = ServiceUtil.util.stationService.lambdaQuery().eq(BStation::getBitMark, nettyMsg.getSendSrc()).eq(BStation::getProviderId, factory.getProvider().getId()).one();
            if (bitMarkStation == null) {
                String staMsgFmt = " %s【%s】出现未知地面站标识【%s】";
                String staWarningMsg = String.format(staMsgFmt, factory.getProvider().getName(), factory.getSatellite().getCnName(), nettyMsg.getSendSrc());
                DingTalkMessage staMsg = new DingTalkMessage(satellite.getId(), "实时数传接收检测到未知地面站", staWarningMsg, DingTalkLogEnum.STATION_EXCEPTION.getValue());
                ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(factory.getSatellite().getId())), staMsg);
            }
            if (plans.size() == 0) {
                addTask = new BDataTransmissionTask();
                // 该圈次不是计划中圈次
                addTask.setScheduledStartTime(now);
                addTask.setScheduledEndTime(now.plusMinutes(30));
                addTask.setScheduledDuration(30 * 60);
                addTask.setMaxElevation(0.0F);
                addTask.setMinElevation(0.0F);
                addTask.setDescription("实时数传解析自动创建的圈次");
                addTask.setCode(String.format("%s_%s", satellite.getEnName(), LocalDateTimeUtil.format(now, "yyyyMMddHHmm")));
                addTask.setSatelliteId(this.client.getProviderTcp().getSatelliteId());
                addTask.setActualStartTime(now);
                addTask.setCreateTime(now);
                addTask.setUpdateTime(now);
                addTask.setDatFileParseFlag(0);
                addTask.setInstructionSendFlag(0);
                if (null != bitMarkStation) {
                    addTask.setStationId(bitMarkStation.getId());
                }
                ServiceUtil.util.dataTransmissionTaskService.save(addTask);
                log.info("{} ,{}该数传圈次不是计划中圈次，已自动添加", satellite.getCnName(), addTask.getId());
                telemetryId = addTask.getId();
            } else {
                addTask = plans.get(0);
                // 该圈次是计划中圈次，记录遥测开始时间
                telemetryId = addTask.getId();
                ServiceUtil.util.dataTransmissionTaskService.lambdaUpdate().eq(BDataTransmissionTask::getId, addTask.getId())
                        .set(ObjectUtil.isEmpty(addTask.getActualStartTime()), BDataTransmissionTask::getActualStartTime, now)
                        .set(BDataTransmissionTask::getActualEndTime, null).set(BDataTransmissionTask::getUpdateTime, now).update();
                log.info("{} ,{}是计划中数传圈次，记录数传开始接收时间", satellite.getCnName(), addTask.getId());
            }
            ServiceUtil.util.redisService.hSet(RedisGlobalConstant.HASH_SMC_INFORMATION_SATELLITE_DATA_TRANS, factory.getSatellite().getId().toString(), telemetryId.toString());
        } else {
            telemetryId = Long.valueOf(keyObj.toString());
            addTask = ServiceUtil.util.dataTransmissionTaskService.getById(telemetryId);
        }
    }
}