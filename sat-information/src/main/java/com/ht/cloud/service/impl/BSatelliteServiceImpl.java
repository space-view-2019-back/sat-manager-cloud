package com.ht.cloud.service.impl;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.bo.TelemetryInfo;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SatInfoGlobalConstant;
import com.ht.cloud.dao.mapper.BSatelliteMapper;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.factory.netty.InstructionFactory;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.MarkdownUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ServiceUtil;

import lombok.extern.slf4j.Slf4j;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-06-18
 */
@Slf4j
@Service
public class BSatelliteServiceImpl extends ServiceImpl<BSatelliteMapper, BSatellite> implements IBSatelliteService {

    @Autowired
    private IRedisService redisService;
    
    @Autowired
    private IBStationService stationService;
    
    @Autowired
    private IBTelemetryPlanService  telemetryPlanService;

    @Override
    public BSatellite getEntityBySatelliteId(Long satelliteId) {
        Object redisObj =
            redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, String.valueOf(satelliteId));
        if (ObjectUtils.isEmpty(redisObj)) {
            BSatellite ety = lambdaQuery().eq(BSatellite::getId, satelliteId).one();
            String objJson = JacksonUtil.toJsonString(ety);
            redisService.hSet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, String.valueOf(ety.getId()), objJson);
            redisService.hSet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, String.valueOf(ety.getEnName()), objJson);
            redisService.hSet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, String.valueOf(ety.getCatalogNumber()),
                objJson);
            return ety;
        }
        return JacksonUtil.parseObject(redisObj.toString(), BSatellite.class);
    }

    @Override
    public BSatellite getEntityByCatalogNumber(String catalogNumber) {
        Object redisObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, catalogNumber);
        if (ObjectUtils.isEmpty(redisObj)) {
            BSatellite ety = lambdaQuery().eq(BSatellite::getCatalogNumber, catalogNumber).one();
            String objJson = JacksonUtil.toJsonString(ety);
            redisService.hSet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, String.valueOf(ety.getId()), objJson);
            redisService.hSet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, String.valueOf(ety.getEnName()), objJson);
            redisService.hSet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, String.valueOf(ety.getCatalogNumber()),
                objJson);
            return ety;
        }
        return JacksonUtil.parseObject(redisObj.toString(), BSatellite.class);
    }

    @Override
    public BSatellite getEntityByEnName(String enName) {
        Object redisObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, enName);
        if (ObjectUtils.isEmpty(redisObj)) {
            BSatellite ety = lambdaQuery().eq(BSatellite::getEnName, enName).one();
            String objJson = JacksonUtil.toJsonString(ety);
            redisService.hSet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, String.valueOf(ety.getId()), objJson);
            redisService.hSet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, String.valueOf(ety.getEnName()), objJson);
            redisService.hSet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, String.valueOf(ety.getCatalogNumber()),
                objJson);
            return ety;
        }
        return JacksonUtil.parseObject(redisObj.toString(), BSatellite.class);
    }

    @Override
    public void validateSatelliteExit(BProvider provider, BSatellite satellite) {
        // 查询缓存未连接时间
        String redDateKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_SERVER_TIME, satellite.getEnName());
        Object dataInfo = ServiceUtil.util.redisService.get(redDateKey);
        if (null != dataInfo) {
            String redKey =
                String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_COUNT, satellite.getEnName());
            Long checkCount = ServiceUtil.util.redisService.incr(redKey, 1), countSzie = 6*10L;
            log.info("{} 日志计时 {} /{},开始时间为 {}", satellite.getCnName(), checkCount, countSzie, dataInfo);
            if (checkCount >= countSzie) {
                LocalDateTime startTime = DateUtil.parseLocalDateTime(dataInfo.toString());
                /* 减去十分钟才是真正的卫星出境时间 */
                LocalDateTime endTime = DateUtil.nowWithoutMillisecond().minusMinutes(countSzie / 6);
                log.info("{} !!！开始时间：{},结束时间:{}", satellite.getCnName(), dataInfo, DateUtil.formatByDefault(endTime));
                redisService.del(redKey);
                redisService.del(redDateKey);
                /* 通知健康判读微服务，生成对应的观测日志 */
                if ("DES1".equals(satellite.getEnName())) {
                    ServiceUtil.util.satHealthMonitorFeignService.observeLogGenerate(satellite.getId(),
                        satellite.getCnName(), startTime, endTime);
                }
                // 超过十分钟，认为已经出境，需要中断指令发送
                InstructionDataMessage sendData = new InstructionDataMessage();
                sendData.setSatelliteId(satellite.getId());
                // 标识当前卫星过境，保留对应的圈次信息到缓存,等待下一个圈次
                String redisKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_PROVIDER_SATELLITE_ID_TELEMETRY_PLAN,
                  provider.getId(), satellite.getId());
                Object planObj = redisService.get(redisKey);
                if (null != planObj) {
                    sendData.setTelemetryPlanId(Long.valueOf(planObj.toString()));
                    sendData.setSatelliteName(satellite.getCnName());
                    sendData.setQueueDesc("卫星出境，指令队列中止..");
                    sendData.setSendStatus(InstructionStatusEnum.STOP_SEND.getStatus());
                    /* 通知指令微服务，中止执行指令队列*/
                    ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_INSTRUCTION_STATUS_MSG,
                        sendData);
                    log.info("卫星ID {},圈次指令Id  {},已推送至MQ，等待中止操作", sendData.getSatelliteName(),
                        sendData.getTelemetryPlanId());
                    String satEndKey =
                        String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_TELEMETRY_END, satellite.getEnName());
                    redisService.del(satEndKey);
                    redisService.del(redisKey);
                    
                    //存放最新地面站标识
                    String statcionKey =
                        String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_PROVIDER_SATELLITE_STATION,provider.getId(),satellite.getId());
                    Object stationBitObj = redisService.get(statcionKey);
                    Long actSatId = null;
                    if (null != stationBitObj) {
                        BStation station = stationService.lambdaQuery().eq(BStation::getBitMark, stationBitObj.toString()).one();
                        if(null != station) {
                            actSatId = station.getId();
                        }
                    }
                    telemetryPlanService.lambdaUpdate().set(BTelemetryPlan::getActualEndTime, endTime)  
                    .set(null != actSatId,BTelemetryPlan::getActualStationId, actSatId)        
                    .eq(BTelemetryPlan::getId, sendData.getTelemetryPlanId()).update();
                }
            }
        }
    }

    @Override
    public void receiveFinish(BProvider provider, BSatellite satellite) {
        String satEndKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_TELEMETRY_END, satellite.getEnName());
        if (null != redisService.hasKey(satEndKey)) {
            return;
        }
        redisService.set(satEndKey, true);
        /* 发送遥测参数接收结束消息到钉钉 */
        String warningMsg = MarkdownUtil.generateBoldContent("遥测参数接收结束");
        DingTalkMessage msg = new DingTalkMessage(satellite.getId(), satellite.getCnName(), warningMsg,
            DingTalkLogEnum.EXIT_ENTRY.getValue());
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG, msg);
        log.info("{} 发送遥测参数接收结束消息到钉钉", satellite.getCnName());

        BaseInstructionClient instructionClient = InstructionFactory.getClient(provider.getId(),satellite.getId());
        /* 暂停指令发送程序 */
        if (null != instructionClient) {
            // 判读是否有过境圈次
            String redisKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_PROVIDER_SATELLITE_ID_TELEMETRY_PLAN,
              provider.getId(), satellite.getId());
            Object planObj = redisService.get(redisKey);
            if (null != planObj) {
                Long planId = Long.valueOf(planObj.toString());
                instructionClient.suspendSendInstructions(satellite, planId);
                /* 记录遥测结束时间 */
                LocalDateTime now = DateUtil.nowWithoutMillisecond();
                LocalDateTime actualEndTime = now.minusSeconds(SatInfoGlobalConstant.PLAN_END_JUDGEMENT_TIME);

                BTelemetryPlan updatePlan = new BTelemetryPlan();
                updatePlan.setId(planId);
                updatePlan.setActualEndTime(actualEndTime);
                updatePlan.setScheduledEndTime(actualEndTime);
                updatePlan.setUpdateTime(now);
                ServiceUtil.util.telemetryPlanService.receiveFinish(updatePlan);

                // 查询缓存中的入境时间
                String redDateKey =
                    String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_SERVER_TIME, satellite.getEnName());
                Object dataInfo = ServiceUtil.util.redisService.hGet(redDateKey, satellite.getEnName());
                if (null != dataInfo) {
                    LocalDateTime startTime = DateUtil.parseLocalDateTime(dataInfo.toString());
                    TelemetryInfo logInfo =
                        new TelemetryInfo(startTime, now, provider.getName(), satellite.getCnName());
                    // 推送至日志MQ,清除信息
                    SServiceLog serviceLog = ServiceLogUtil.getLogInfo(
                        ServiceLogTypeEnum.INFORMATION_TCP_TELEMETRY_RECEIVE, logInfo, null, satellite.getId());
                    ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG,
                        serviceLog);
                }
                /* 通知 user模块，卫星出境 */
                 ServiceUtil.util.satUserFeignService.pushUserSatelliteMsg(satellite.getId(), 2);
            }
        }
    }

}
