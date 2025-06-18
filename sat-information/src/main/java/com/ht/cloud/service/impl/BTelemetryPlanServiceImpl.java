package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.BooleanUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SatInfoGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.dao.mapper.BTelemetryPlanMapper;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.*;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.*;
import com.ht.cloud.model.vo.NettyMessage;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-09-28
 */
@Slf4j
@Service
public class BTelemetryPlanServiceImpl extends ServiceImpl<BTelemetryPlanMapper, BTelemetryPlan> implements IBTelemetryPlanService {
    @Autowired
    private BTelemetryPlanMapper telemetryPlanMapper;
    @Autowired
    private IRedisService redisService;
    @Autowired
    private IBTaskDataService taskDataService;
    @Autowired
    private IBStationService stationService;
    @Autowired
    private IBSatelliteService satelliteService;

    @Override
    public List<BTelemetryPlan> queryStartTimeIsNullTelemetryPlan(Integer beforMinutes, Integer afterMinutes) {
        LocalDateTime endTime = LocalDateTime.now().plusMinutes(afterMinutes);
        LocalDateTime startTime = LocalDateTime.now().minusMinutes(beforMinutes);
        return telemetryPlanMapper.queryStartTimeIsNullTelemetryPlan(startTime, endTime);
    }

    /**
     * 卫星假出境，暂停指令发送
     *
     * @param planId 当前圈次ID
     */
    @Override
    public void suspendSendInstructions(Long planId, Long providerId, BSatellite satellite) {
        // 获取当前圈次
        InstructionDataMessage sendData = new InstructionDataMessage();
        sendData.setSatelliteId(satellite.getId());
        sendData.setTelemetryPlanId(planId);
        sendData.setProviderId(providerId);
        sendData.setQueueDesc("卫星未接收到测控中心的数据，指令队列暂停..");
        sendData.setSatelliteName(satellite.getCnName());
        sendData.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
        /* 通知指令微服务，暂停执行指令队列*/
        ServiceUtil.instance.getRocketMQService().asyncSend(RocketMQGlobalConstant.TOPIC_INSTRUCTION_STATUS_MSG, sendData);
        log.info("卫星ID {},圈次指令Id  {},已推送至MQ，等待暂停", sendData.getSatelliteName(), sendData.getTelemetryPlanId());
    }

    @Override
    public void sendTelemetrySummary(int count, BSatellite satellite, Long telemetryPlanId, LocalDateTime start, LocalDateTime end) {
        if (count > 5) {
            log.info("微服务调用异常，累计调用{}次,跳过 ", count);
            return;
        }
        CommonResponse<Object> retObj = null;
        try {
            // 获取遥测帧统计信息
            retObj = ServiceUtil.instance.getSatTelemetryConsumerFeignService().getFrameQuality(satellite.getId(), telemetryPlanId);
        } catch (Exception e) {
            log.info("微服务调用异常，3S后再次尝试调用：  " + count, e);
            count++;
            ThreadUtil.safeSleep(3000);
            sendTelemetrySummary(count, satellite, telemetryPlanId, start, end);
            return;
        }
        if (null != retObj && retObj.isStatus() && !(retObj.getInfo() instanceof List)) {
            JSONObject retJson = JSONObject.parseObject(JacksonUtil.toJsonString(retObj.getInfo()));
            if (retJson.containsKey("allTotalCount")) {
                Long emptyCount = retJson.getLong("emptyCount"),
                        rightCount = retJson.getLong("rightCount"),
                        wrongCount = retJson.getLong("errorCount"),
                        allTotalCount = retJson.getLong("allTotalCount");
                StringBuffer content = new StringBuffer();
                content.append("#### " + telemetryPlanId + "圈次统计").append("\n\n")
                        .append(MarkdownUtil.generateBoldContent("开始时间") + "  ").append(DateUtil.formatByDefault(start))
                        .append("\n\n").append(MarkdownUtil.generateBoldContent("结束时间") + "  ")
                        .append(DateUtil.formatByDefault(end)).append("\n\n");
                content.append(MarkdownUtil.generateBoldContent("总收到遥测帧") + "  ").append(allTotalCount).append("\n\n")
                        .append("> 有效帧：").append(NumberUtil.percentage(rightCount, allTotalCount)).append("\n\n")
                        .append("> 空帧：").append(NumberUtil.percentage(emptyCount, allTotalCount)).append("\n\n")
                        .append("> 误码帧：").append(NumberUtil.percentage(wrongCount, allTotalCount)).append("\n\n");
                /*过滤已经移除的，按更新时间，插入时间升序*/
                List<RTelemetryPlanInstruction> insLIst = ServiceUtil.instance.getTelemetryPlanInstructionService().lambdaQuery()
                        .eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlanId)
                        .ne(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.REMOVE.getStatus())
                        .orderByAsc(RTelemetryPlanInstruction::getUpdateTime)
                        .orderByAsc(RTelemetryPlanInstruction::getInsertTime).list();
                if (CollectionUtil.isNotEmpty(insLIst)) {
                    content.append(MarkdownUtil.generateBoldContent("上注指令总数") + "  ").append(insLIst.size())
                            .append("\n\n");
                    for (int index = 0; index < insLIst.size(); index++) {
                        RTelemetryPlanInstruction insInfo = insLIst.get(index);
                        content.append("> ").append(index + 1).append(". ").append(insInfo.getDescription()).append("")
                                .append("  (").append(insInfo.getResendCount()).append(" 次 )\n");
                    }
                } else {
                    content.append(MarkdownUtil.generateBoldContent("当前圈次未发送指令"));
                }
                DingTalkMessage msg = new DingTalkMessage(satellite.getId(), satellite.getCnName(), content.toString(),
                        DingTalkLogEnum.TELEMETRY_SUMMARY.getValue());
                ServiceUtil.instance.getRocketMQService().asyncSend(
                        RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(msg.getSatelliteId())), msg);
            }
        } else {
            log.info("返回数据异常 {} ", JacksonUtil.toJsonString(retObj));
        }
    }

    @Override
    public void uploadTelemetryToObs(Long teTelemetryId, String providerName, BSatellite satellite, String stationMark, LocalDateTime time) throws IOException {
        String redisKey = String.format(RedisGlobalConstant.LIST_SMC_INFORMATION_TELEMETRY_DATA, satellite.getCnName(), stationMark);
        long dataSize = redisService.lSize(redisKey);
        File tempFile = File.createTempFile("temp", ".dat");// 创建临时文件
        BufferedOutputStream outBuffer = new BufferedOutputStream(new FileOutputStream(tempFile));
        if (dataSize > 0) {
            log.info(">>>>正在写入遥测dat..{}条", dataSize);
            List<Object> telemetryDataList = redisService.lRange(redisKey, 0, dataSize - 1);
            for (Object telemetryData : telemetryDataList) {
                outBuffer.write(HexUtil.hexToBytes(telemetryData.toString()));
            }
            redisService.del(redisKey);
        }
        BStation station = stationService.lambdaQuery().eq(BStation::getBitMark, stationMark).last(SystemGlobalConstant.LAST_ONE).one();
        outBuffer.flush();
        outBuffer.close();
        // 上传至OBS
        String frameDatFileName = String.format("planFrameData_%s_%s_%s_%s.dat",
                providerName, (ObjectUtil.isNotNull(station) ? station.getName() : "未知"),
                satellite.getCnName(),
                LocalDateTimeUtil.format(time, DatePattern.CHINESE_DATE_TIME_PATTERN));
        String bucketFilePath = "plan_frame_dat/" + frameDatFileName;
        log.info("遥测dat写入完成,开始上传至OBS##{}", bucketFilePath);
        final String bucketName = "qxsjcloud";
        HWOBSUtil.multipartUpload(bucketName, bucketFilePath, tempFile);
        log.info("{}上传完成,开始写入任务数据表", bucketFilePath);
        // dat信息更新
        BTaskData data = new BTaskData(
                TaskDataTypeEnum.TELEMETRY_FRAME_FILE,
                frameDatFileName, FileUtil.size(tempFile),
                FilePathTypeEnum.OBS, bucketName, bucketFilePath,
                TaskDataStatusEnum.HANDLE_SUCCESS,
                LocalDateTime.now(), LocalDateTime.now(),
                TaskTypeEnum.TELEMETRY_PLAN, teTelemetryId,
                IdUtil.getSnowflake(0, 0).nextId());
        data.setSatelliteId(satellite.getId());
        taskDataService.save(data);
        log.info("{} ##dat信息更新完成", teTelemetryId);
        // 删除临时文件
        tempFile.deleteOnExit();
    }

    @Override
    public void receiveStart(TelemetryReceiveBO receiveInfo, BStation receiveStation, NettyMessage msg) {
        BSatellite satellite = msg.getSatellite();
        BProvider provider = receiveInfo.getProvider();
        com.ht.cloud.model.entity.BProviderTcp providerTcp = receiveInfo.getProviderTcp();
        LocalDateTime now = DateUtil.nowWithoutMillisecond();
        if (ObjectUtil.isEmpty(receiveInfo.getCurrentPlan())) {
            /* 找到本圈次 */
            List<BTelemetryPlan> plans = ServiceUtil.instance.getTelemetryPlanService().lambdaQuery()
                    .eq(BTelemetryPlan::getSatelliteId, satellite.getId())
                    .between(BTelemetryPlan::getScheduledStartTime, now.minusMinutes(15), now.plusMinutes(15))
                    .isNull(BTelemetryPlan::getActualEndTime)
                    .eq(BTelemetryPlan::getStatus, TaskStatusEnum.NORMAL.getStatus())
                    .orderByAsc(BTelemetryPlan::getScheduledStartTime).list();

            BTelemetryPlan currentPlan = null;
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
                if (ObjectUtil.isNotEmpty(receiveStation)) {
                    currentPlan.setReceiveStationId(receiveStation.getId());
                    currentPlan.setSendStationId(receiveStation.getId());
                }
                String enName = satellite.getEnName().toUpperCase();
                currentPlan.setCode(enName + "_" + DateUtil.format(now, "yyMMddHHmm"));
                currentPlan.setUpdateTime(now);
                currentPlan.setIsAutoAdd(true);
                ServiceUtil.instance.getTelemetryPlanService().save(currentPlan);
                log.info("{} ,{}该圈次不是计划中圈次，已自动添加", satellite.getCnName(), currentPlan.getId());
            } else {
                currentPlan = plans.get(0);
                // 该圈次是计划中圈次，记录遥测开始时间
                ServiceUtil.instance.getTelemetryPlanService().lambdaUpdate().eq(BTelemetryPlan::getId, currentPlan.getId())
                        .set(currentPlan.getActualStartTime() == null, BTelemetryPlan::getActualStartTime, now)
                        .set(BTelemetryPlan::getActualEndTime, null).set(BTelemetryPlan::getUpdateTime, now).update();
                log.info("{} ,{}是计划中圈次，记录遥测开始时间", satellite.getCnName(), currentPlan.getId());
            }
            currentPlan.setActualStartTime(now);
            receiveInfo.setCurrentPlan(currentPlan);
            /* 锁定指定遥控站点,避免自动指令发送出现异常 */
            String stationKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION, currentPlan.getSatelliteId());
            BStation station = ServiceUtil.instance.getStationService().getById(currentPlan.getSendStationId());
            if (null != station) {
                ServiceUtil.instance.getRedisService().set(stationKey.concat("lock"), station.getProviderId());
                ServiceUtil.instance.getRedisService().set(stationKey.concat("send"), station.getBitMark());
            }
            String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, satellite.getId());
            ServiceUtil.instance.getRedisService().set(telemetryKey, currentPlan.getId());
        }
        BProviderTcp insInfo = ServiceUtil.instance.getProviderTcpService().getProviderTcp(providerTcp.getProviderId(), satellite.getId(), ProviderTcpTypeEnum.SEND_INSTRUCTION);
        if (ObjectUtil.isNotEmpty(insInfo)) {
            notifySendIns(satellite, provider, receiveInfo.getCurrentPlan());
        }

    }

    @Override
    public void receiveEnd(TelemetryReceiveBO receiveInfo, BStation receiveStation) {
        LocalDateTime endTime = LocalDateTime.now().minusMinutes(SatInfoGlobalConstant.TELEMETRY_EXIT_TIME);
        BSatellite satellite = receiveInfo.getSatellite();
        BTelemetryPlan currentPlan = receiveInfo.getCurrentPlan();
        BProvider provider = receiveInfo.getProvider();
        currentPlan.setActualEndTime(endTime);
        // 超过十分钟，认为已经出境，需要中断指令发送
        InstructionDataMessage sendData = InstructionDataMessage.builder()
                .satelliteId(satellite.getId())
                .telemetryPlanId(currentPlan.getId())
                .satelliteName(satellite.getCnName())
                .queueDesc("卫星出境，指令队列中止..")
                .sendStatus(InstructionStatusEnum.STOP_SEND.getStatus())
                .providerId(provider.getId())
                .build();
        /* 通知指令微服务，中止执行指令队列*/
        ServiceUtil.instance.getRocketMQService().asyncSend(RocketMQGlobalConstant.TOPIC_INSTRUCTION_STATUS_MSG, sendData);
        log.info("卫星ID {},圈次指令Id  {},已推送至MQ，等待中止操作", sendData.getSatelliteName(), currentPlan.getId());

        // 存放最新地面站标识
        String stationKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION, satellite.getId());
        String tStaKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_RECEIVE_STATION, currentPlan.getId());
        String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, satellite.getId());

        ServiceUtil.instance.getTelemetryPlanService().lambdaUpdate()
                .set(BTelemetryPlan::getActualEndTime, endTime)
                .set(ObjectUtil.isNotNull(receiveStation), BTelemetryPlan::getReceiveStationId, ObjectUtil.isNotNull(receiveStation) ? receiveStation.getId() : null)
                .set(BooleanUtil.isTrue(currentPlan.getIsAutoAdd()), BTelemetryPlan::getScheduledEndTime, endTime)
                .eq(BTelemetryPlan::getId, currentPlan.getId()).update();
        String satelliteReceiveKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_MARK, satellite.getId());
        try {
            ServiceUtil.instance.getSecretkeyService().validateChangeSecretKey(provider.getId(), satellite.getId());
        } catch (Exception e) {
            log.error("validateChangeSecretKey", e);
        }
        // 当前时间时候的圈次任务总数。。
        long planCount = ServiceUtil.instance.getTelemetryPlanService().lambdaQuery().eq(BTelemetryPlan::getSatelliteId, satellite.getId()).ge(BTelemetryPlan::getScheduledStartTime, endTime).count();
        if (planCount == 0) {
            try {
                // 提醒运管人员排布任务；
                ServiceUtil.instance.getSatBasicFeignService().taskRemind(satellite.getId(), satellite.getCnName());
            } catch (Exception e) {
                log.info(e.getMessage(), e);
            }
        }
        // 当圈次的遥测统计、上注指令统计等信息
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            ServiceUtil.instance.getTelemetryPlanService().sendTelemetrySummary(1, satellite, currentPlan.getId(), currentPlan.getActualStartTime(), endTime);
        });
        //判断是否需要进行图像生成
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            BSatellite.ALNESFrameParseConfig alnesFrameParseConfig = satelliteService.getById(satellite.getId()).getAlnesFrameParseConfig();
            if (ObjectUtil.isNotNull(alnesFrameParseConfig)
                    && StrUtil.isNotBlank(alnesFrameParseConfig.getImagePackageFlag())) {
                ServiceUtil.instance.getSatTelemetryFeignService().imageGenerate(currentPlan);
            }
        });

        //判断是否需要进行轨道更新
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            ServiceUtil.instance.getSatTelemetryFeignService().autoCalc(currentPlan.getId());
        });

        // 移除订阅
        String subscribeKey = String.format(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_TELEMETRY_SUBSCRIBE, currentPlan.getId());
        Map<Object, Object> subscribeMap = ServiceUtil.instance.getRedisService().hGetAll(subscribeKey);
        if (CollectionUtil.isNotEmpty(subscribeMap)) {
            subscribeMap.values().forEach(item -> {
                ServiceUtil.instance.getSatTelemetryConsumerFeignService().cancelSubscribe(Long.valueOf(item.toString()));
            });
            ServiceUtil.instance.getRedisService().del(subscribeKey);
        }
        ServiceUtil.instance.getRedisService().del(Arrays.asList(telemetryKey
                , stationKey.concat("lock")
                , stationKey.concat("send")
                , stationKey
                , tStaKey
                , satelliteReceiveKey
        ));
        receiveInfo.getStationMap().forEach((stationMark, insertTime) -> {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                try {
                    ServiceUtil.instance.getTelemetryPlanService().uploadTelemetryToObs(currentPlan.getId(), provider.getName(), satellite, stationMark, insertTime);
                } catch (IOException e) {
                    log.error("遥测数据上传失败{}#{}", currentPlan.getId(), stationMark);
                }
            });
        });
    }

    private void notifySendIns(BSatellite satellite, BProvider provider, BTelemetryPlan telemetryPlan) {
        log.info("{} 通知指令MQ，获取圈次指令", satellite.getCnName());
        InstructionDataMessage sendData = new InstructionDataMessage();
        sendData.setProviderId(provider.getId());
        sendData.setSatelliteId(satellite.getId());
        sendData.setTelemetryPlanId(telemetryPlan.getId());
        sendData.setSatelliteName(satellite.getCnName());
        sendData.setDescription("SYS");
        sendData.setSendStatus(InstructionStatusEnum.PREJUDGE_GOING.getStatus());

        // 正常圈次,由信息交互直接唤醒指令发送,自动响应的圈次,由其他R的微服务唤起发送指令
        if (!telemetryPlan.getUploadFlag()) {
            /* 通知指令微服务，开始执行指令队列 */
            ServiceUtil.instance.getRocketMQService().asyncSend(RocketMQGlobalConstant.TOPIC_INSTRUCTION_STATUS_MSG, sendData);
            log.info("普通圈次，卫星ID {},圈次指令Id  {},已推送至MQ，等待前判", sendData.getSatelliteName(), sendData.getTelemetryPlanId());
        } else {
            String redisKey = String.format(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_TELEMETRY_SUBSCRIBE, telemetryPlan.getId());
            // 避免重复订阅
            String exp = ServiceUtil.instance.getSatelliteService().getCommonBeforeExp(satellite.getId());
            Object checkObj = ServiceUtil.instance.getRedisService().hGet(redisKey, Boolean.TRUE.toString());
            if (ObjectUtil.isEmpty(checkObj)) {
                CheckSubscribe startSub = CheckSubscribe.makeSubscribe(satellite.getCnName() + "@指令前判【开始】", exp, true, CheckSubscribe.CallbackTypeEnum.JSON, "/sat-instruction/instruction/operIns", JacksonUtil.toJsonString(sendData));
                sendData.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
                CheckSubscribe suspendSub = CheckSubscribe.makeSubscribe(satellite.getCnName() + "@指令前判【暂停】", exp, false, CheckSubscribe.CallbackTypeEnum.JSON, "/sat-instruction/instruction/operIns", JacksonUtil.toJsonString(sendData));
                CommonResponse<Long> startRet = ServiceUtil.instance.getSatTelemetryConsumerFeignService().subscribe(startSub);
                CommonResponse<Long> suspendRet = ServiceUtil.instance.getSatTelemetryConsumerFeignService().subscribe(suspendSub);
                ServiceUtil.instance.getRedisService().hSet(redisKey, Boolean.TRUE.toString(), startRet.getInfo());
                ServiceUtil.instance.getRedisService().hSet(redisKey, Boolean.FALSE.toString(), suspendRet.getInfo());
                log.info("数据上注圈次，等待唤醒指令微服务");
            }
        }
    }

}
