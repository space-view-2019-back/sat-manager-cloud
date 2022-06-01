package com.ht.cloud.service.impl;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.DataTransmissionMessageBO;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.bo.TelemetryInfo;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SatInfoGlobalConstant;
import com.ht.cloud.dao.mapper.BSatelliteMapper;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.BTaskData;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.FilePathTypeEnum;
import com.ht.cloud.enums.InformationTypeEnum;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.enums.TaskDataStatusEnum;
import com.ht.cloud.enums.TaskDataTypeEnum;
import com.ht.cloud.enums.TaskTypeEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBSecretkeyService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IBTaskDataService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.HWOBSUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.MarkdownUtil;
import com.ht.cloud.utils.NumberUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ServiceUtil;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.RandomUtil;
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
    private IBTelemetryPlanService telemetryPlanService;
    
    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;

    @Autowired
    private IBSecretkeyService secretkeyService;

    @Autowired
    private IBTaskDataService taskDataService;
    
    @Autowired
    private BSatelliteMapper satelliteMapper;

    @Override
    public BSatellite getEntityBySatelliteId(Long satelliteId) {
        Object redisObj =
                redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, String.valueOf(satelliteId));
        if (ObjectUtils.isEmpty(redisObj)) {
            BSatellite ety = lambdaQuery().eq(BSatellite::getId, satelliteId).one();
            String objJson = JacksonUtil.toJsonString(ety);
            redisService.hSet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, String.valueOf(ety.getId()), objJson);
            redisService.hSet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, String.valueOf(ety.getEnName()), objJson);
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
            return ety;
        }
        return JacksonUtil.parseObject(redisObj.toString(), BSatellite.class);
    }

    @Override
    public void validateSatelliteExit(BProviderTcp bProviderTcp) {
        BProvider provider = bProviderTcp.getProvider();
        BSatellite satellite = bProviderTcp.getSatellite();
        // 查询缓存未连接时间
        String redDateKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_SERVER_TIME_TELEMETRY, satellite.getEnName());
        Object dataInfo = ServiceUtil.util.redisService.get(redDateKey);
        if (null != dataInfo) {
            String redKey =
                    String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_COUNT_TELEMETRY, satellite.getEnName(),InformationTypeEnum.TELEMETRY.getCode());
            Long checkCount = ServiceUtil.util.redisService.incr(redKey, 1), countSzie = 6 * 10L;
            log.info("实时遥测 {} 出境计时 {} /{},开始时间为 {}, 当前时间 {}", satellite.getCnName(), checkCount, countSzie, dataInfo, DateUtil.formatByDefault(LocalDateTime.now()));
            if (checkCount >= countSzie) {
                /* 减去十分钟才是真正的卫星出境时间 */
                LocalDateTime endTime = DateUtil.nowWithoutMillisecond().minusMinutes(countSzie / 6);
                LocalDateTime now = DateUtil.nowWithoutMillisecond();
                log.info("{} !!！开始时间：{},结束时间:{}", satellite.getCnName(), dataInfo, DateUtil.formatByDefault(endTime));
                redisService.del(redKey);
                redisService.del(redDateKey);
                // 超过十分钟，认为已经出境，需要中断指令发送
                InstructionDataMessage sendData = new InstructionDataMessage();
                sendData.setSatelliteId(satellite.getId());
                // 标识当前卫星过境，保留对应的圈次信息到缓存,等待下一个圈次
                String redisKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, satellite.getId());
                Object planObj = redisService.get(redisKey);
                if (null != planObj) {
                    sendData.setTelemetryPlanId(Long.valueOf(planObj.toString()));
                    sendData.setSatelliteName(satellite.getCnName());
                    sendData.setQueueDesc("卫星出境，指令队列中止..");
                    sendData.setSendStatus(InstructionStatusEnum.STOP_SEND.getStatus());
                    sendData.setProviderId(provider.getId());
                    Long telemetryPlanId = sendData.getTelemetryPlanId();
                    /* 通知指令微服务，中止执行指令队列*/
                    ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_INSTRUCTION_STATUS_MSG,
                            sendData);
                    log.info("卫星ID {},圈次指令Id  {},已推送至MQ，等待中止操作", sendData.getSatelliteName(),
                            telemetryPlanId);
                    String satEndKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_TELEMETRY_END, satellite.getEnName());
                    redisService.hDel(satEndKey, SatInfoGlobalConstant.END, SatInfoGlobalConstant.START);
                    redisService.del(redisKey);
                    //标识圈次开始信息移除
                    ServiceUtil.util.redisService.del(String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_ING_PRO_ID_SAT_ID, provider.getId(), satellite.getId()));
                    //存放最新地面站标识
                    String statcionKey =
                            String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION, satellite.getId());
                    ServiceUtil.util.redisService.del(statcionKey.concat("lock"));
                    ServiceUtil.util.redisService.del(statcionKey.concat("send"));
                    BTelemetryPlan currentPlan = telemetryPlanService.getById(telemetryPlanId);
                    String tStaKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_RECEIVE_STATION, currentPlan.getId());
                    Object stationBitObj = redisService.get(statcionKey);
                    Long actSatId = null;
                    if (null != stationBitObj) {
                        BStation station = stationService.lambdaQuery().eq(BStation::getBitMark, stationBitObj.toString()).one();
                        if (null != station) {
                            actSatId = station.getId();
                        }
                    }
                    Boolean isAutoAdd = currentPlan.getIsAutoAdd();
                    telemetryPlanService.lambdaUpdate()
                            .set(BTelemetryPlan::getActualEndTime, endTime)
                            .set(null != actSatId, BTelemetryPlan::getReceiveStationId, actSatId)
                            .set(ObjectUtil.isNotNull(isAutoAdd) && isAutoAdd, BTelemetryPlan::getScheduledEndTime, endTime)
                            .eq(BTelemetryPlan::getId, telemetryPlanId).update();
                    redisService.del(statcionKey);
                    redisService.del(tStaKey);
                    String markKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_MARK, satellite.getId());
                    redisService.del(markKey);
                    try {
                        secretkeyService.validateChangeSecretKey(provider.getId(), satellite.getId());
                    } catch (Exception e) {
                        log.error("validateChangeSecretKey", e);
                    }
                    //当前时间时候的圈次任务总数。。
                    int planCount = ServiceUtil.util.telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getSatelliteId, satellite.getId()).ge(BTelemetryPlan::getScheduledStartTime, now).count();
                    if (planCount == 0) {
                        try {
                            //提醒运管人员排布任务；
                            ServiceUtil.util.satUserFeignService.taskRemind(satellite.getId(), satellite.getCnName());
                        } catch (Exception e) {
                            log.info(e.getMessage(), e);
                        }
                    }
                    //当圈次的遥测统计、上注指令统计等信息
                    CachedThreadPoolSingleton.getInstance().execute(() -> {
                        sendTelemetrySummary(1, satellite, telemetryPlanId, currentPlan.getActualStartTime(), endTime);
                    });
                    //当圈次的遥测数据，写入到临时文件，并上传到OBS
                    CachedThreadPoolSingleton.getInstance().execute(() -> {
                        try {
                            telemetryDataUploadToObs(currentPlan);
                        } catch (Exception e) {
                            log.error(e.getMessage(), e);
                        }
                    });
                    
                    //移除订阅
                    String subscribeKey = String.format(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_TELEMETRY_SUBSCRIBE, currentPlan.getId());
                    Map<Object,Object> subscribeMap =  ServiceUtil.util.getRedisService().hGetAll(subscribeKey);
                    if(CollectionUtil.isNotEmpty(subscribeMap)) {
                        subscribeMap.values().forEach(item->{
                            ServiceUtil.util.getSatHealthMonitorFeignService().cancelSubscribe(Long.valueOf(item.toString()));
                        });
                        ServiceUtil.util.getRedisService().del(subscribeKey);
                    }
                }
            }
        }
    }

    private void telemetryDataUploadToObs(BTelemetryPlan planInfo) throws Exception {
        String redisKey = String.format(RedisGlobalConstant.LIST_SMC_INFORMATION_TELEMETRY_DATA, planInfo.getId());
        long dataSize = redisService.lSize(redisKey), batchSize = 200;
        File tempFile = File.createTempFile("temp", ".dat");// 创建临时文件
        BufferedOutputStream outBuffer = new BufferedOutputStream(new FileOutputStream(tempFile));
        while (dataSize > 0) {
            long operateSize = Math.min(dataSize, batchSize);
            log.info(">>>>正在写入遥测dat..{}条", operateSize);
            List<Object> telemetryDataList = redisService.lRange(redisKey, 0, operateSize - 1);
            for (Object telemetryData : telemetryDataList) {
                outBuffer.write(HexUtil.hexToBytes(telemetryData.toString()));
            }
            redisService.ltrim(redisKey, operateSize);
            dataSize = redisService.lSize(redisKey);
        }
        outBuffer.flush();
        outBuffer.close();
        // 上传至OBS
        String frameDatFileName = String.format("planFrameData_%s_%s_%04d.dat", planInfo.getId(),
                DateUtil.format(planInfo.getActualStartTime(), "yyyyMMddHHmmss"), RandomUtil.randomInt(10000));
        String bucketFilePath = "plan_frame_dat/" + frameDatFileName;
        log.info("遥测dat写入完成,开始上传至OBS##{}", bucketFilePath);
        final String bucketName = "qxsjcloud";
        HWOBSUtil.multipartUpload(bucketName, bucketFilePath, tempFile);
        log.info("{}上传完成,开始写入任务数据表", bucketFilePath);
        //dat信息更新
        BTaskData data = new BTaskData(
                TaskDataTypeEnum.TELEMETRY_FRAME_FILE,
                frameDatFileName, FileUtil.size(tempFile),
                FilePathTypeEnum.OBS, bucketName, bucketFilePath,
                TaskDataStatusEnum.HANDLE_SUCCESS,
                LocalDateTime.now(), LocalDateTime.now(),
                TaskTypeEnum.TELEMETRY_PLAN, planInfo.getId(),
                IdUtil.getSnowflake(0, 0).nextId());
        data.setSatelliteId(planInfo.getSatelliteId());
        taskDataService.save(data);

        log.info("{} ##dat信息更新完成", planInfo.getId());
        //删除临时文件
        tempFile.deleteOnExit();
    }

    private Long count(JSONArray json, Integer num) {
        Long sum = 0L;
        for (int index = 0; index < json.size(); index++) {
            if (num.equals(json.get(index))) {
                sum++;
            }
        }
        return sum;
    }

    private void sendTelemetrySummary(int count, BSatellite satellite, Long telemetryPlanId, LocalDateTime start,
                                      LocalDateTime end) {
        if (count > 5) {
            log.info("微服务调用异常，累计调用{}次,跳过 ", count);
            return;
        }
        CommonResponse<Object> retObj = null;
        try {
            // 获取遥测帧统计信息
            retObj = ServiceUtil.util.satTelemetryFeignService.queryFrameQualityData(satellite.getId(), telemetryPlanId);
        } catch (Exception e) {
            log.info("微服务调用异常，再次尝试调用,尝试次数 " + count, e);
            count++;
            ThreadUtil.safeSleep(3000);
            sendTelemetrySummary(count, satellite, telemetryPlanId, start, end);
            return;
        }
        if (null != retObj && retObj.isStatus() && !(retObj.getInfo() instanceof List)) {
            JSONObject retJson = JSONObject.parseObject(JacksonUtil.toJsonString(retObj.getInfo()));
            if (retJson.containsKey("emptyCountList")) {
                Long emptyCount = count(retJson.getJSONArray("emptyCountList"), 1),
                        rightCount = count(retJson.getJSONArray("rightCountList"), 1),
                        wrongCount = count(retJson.getJSONArray("wrongCountList"), 1),
                        totoal = emptyCount + rightCount + wrongCount;

                StringBuffer content = new StringBuffer();
                content.append("#### " + telemetryPlanId + "圈次统计").append("\n\n")
                        .append(MarkdownUtil.generateBoldContent("开始时间") + "  ").append(DateUtil.formatByDefault(start))
                        .append("\n\n").append(MarkdownUtil.generateBoldContent("结束时间") + "  ")
                        .append(DateUtil.formatByDefault(end)).append("\n\n");

                // content.append("**遥测帧质量图：**：\n\n");
                // DefaultPieDataset pds = new DefaultPieDataset();
                // pds.setValue("有效帧", rightCount);
                // pds.setValue("空帧", emptyCount);
                // pds.setValue("误码帧", wrongCount);
                // String fileName = telemetryPlanId+".jpg";
                // String filePath = "d:/"+fileName;
                // JFreeChartUtil.createPieChart(pds,telemetryPlanId,filePath);
                // String url= HWOBSUtil.multipartUpload("qxsjcloud", "frame_img/"+fileName, filePath).getObjectUrl();
                // content.append("![screenshot]("+url+")");

                content.append(MarkdownUtil.generateBoldContent("总收到遥测帧") + "  ").append(totoal).append("\n\n")
                        .append("> 有效帧：").append(NumberUtil.percentage(rightCount, totoal)).append("\n\n").append("> 空帧：")
                        .append(NumberUtil.percentage(emptyCount, totoal)).append("\n\n").append("> 误码帧：")
                        .append(NumberUtil.percentage(wrongCount, totoal)).append("\n\n");
                /*过滤已经移除的，按更新时间，插入时间升序*/
                List<RTelemetryPlanInstruction> insLIst = ServiceUtil.util.telemetryPlanInstructionService.lambdaQuery()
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
                ServiceUtil.util.rocketMQService.asyncSend(
                        RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(msg.getSatelliteId())), msg);
            }
        } else {
            log.info("返回数据异常 {} ", JacksonUtil.toJsonString(retObj));
        }

    }

    @Override
    public void receiveFinish(BProviderTcp providerTcp) {
        BProvider provider = providerTcp.getProvider();
        BSatellite satellite = providerTcp.getSatellite();
        String satEndKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_TELEMETRY_END, satellite.getEnName());
        if (null != ServiceUtil.util.redisService.hGet(satEndKey, SatInfoGlobalConstant.END)) {
            return;
        }
        String redisKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, satellite.getId());
        Object planObj = redisService.get(redisKey);
        LocalDateTime now = DateUtil.nowWithoutMillisecond();
        // 必须含有过境圈次
        if (null != planObj) {
            String title = "遥测参数接收结束";
            redisService.hSet(satEndKey, SatInfoGlobalConstant.END, true);
            redisService.hDel(satEndKey, SatInfoGlobalConstant.START);
            /* 发送遥测参数接收结束消息到钉钉 */
            String warningMsg = MarkdownUtil.generateBoldContent(title);
            DingTalkMessage msg = new DingTalkMessage(satellite.getId(), satellite.getCnName(), warningMsg,
                    DingTalkLogEnum.EXIT_ENTRY.getValue());
            ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(msg.getSatelliteId())), msg);
            log.info("{} 发送遥测参数接收结束消息到钉钉", satellite.getCnName());
            BProviderTcp insTcp = ServiceUtil.util.providerTcpService.getProviderTcp(provider.getId(), satellite.getId(), 2, ServiceUtil.util.isTest());
            /* 暂停指令发送程序 */
            if (ObjectUtil.isNotEmpty(insTcp)) {
                Long planId = Long.valueOf(planObj.toString());
                telemetryPlanService.suspendSendInstructions(planId, provider.getId(), satellite);
                // 查询缓存中的入境时间
                String redDateKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_SERVER_TIME_TELEMETRY, satellite.getEnName());
                Object dataInfo = ServiceUtil.util.redisService.get(redDateKey);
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
            }
            try {
                /* 通知 user模块，遥测结束 */
                ServiceUtil.util.satUserFeignService.pushUserSatelliteMsg(satellite.getId(),
                        satellite.getCnName().concat(StringUtils.SPACE).concat(title),
                        "结束时间：".concat(DateUtil.formatByDefault(now)));
            } catch (Exception e) {
                log.info(e.getMessage(), e);
            }
        }
    }
    /*private void updateMergeEndTime(BTelemetryPlan currentPlan,String tStaKey,BSatellite satellite) {
        Map<Object,Object> staInfoMap = redisService.hGetAll(tStaKey);
        if(CollectionUtil.isNotEmpty(staInfoMap)) {
            log.info("实际多站点接收信息集合 {}",JacksonUtil.toJsonString(staInfoMap));
            List<BTelemetryPlan> list =  telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getMergeId, currentPlan.getMergeId())
               .orderByAsc(BTelemetryPlan::getScheduledStartTime).list();
                if(CollectionUtil.isNotEmpty(list)) {
                    List<StationInfo> staList = new ArrayList<>();
                    for(Object staKey:staInfoMap.keySet()) {
                        StationInfo staInfo = JacksonUtil.parseObject(String.valueOf(staInfoMap.get(staKey)), StationInfo.class);
                        staList.add(staInfo);
                    }
                    staList.sort((a,b)->{
                        return a.getStartTime().compareTo(b.getStartTime());
                    });
                    if(staList.size() != staInfoMap.size()) {
                        log.info("！！！！！！！实际多站点接收信息集合和数据库圈次配置不匹配，请留意！！！！！！",JacksonUtil.toJsonString(staInfoMap));
                    }
                    for (StationInfo stationInfo : staList) {
                        BStation station = stationService.lambdaQuery().eq(BStation::getBitMark, stationInfo.getBitMark()).one();
                        if (null != station) {
                            BTelemetryPlan dbPlan = getPlanByStaInfo(list, station, stationInfo,satellite);
                            if(dbPlan != null) {
                                list.remove(dbPlan);
                                dbPlan.setActualStartTime(stationInfo.getStartTime());
                                dbPlan.setActualEndTime(stationInfo.getEndTime());
                                dbPlan.setActualStationId(station.getId());
                                telemetryPlanService.saveOrUpdate(dbPlan);
                            }
                        }
                    }
                } 
        }
    }*/

    @Override
    public String getCommonBeforExp(Long satelliteId) {
         return satelliteMapper.getCommonBeforExp(satelliteId);
    }

    @Override
    public void validateSatelliteExitByDataTrans(BProviderTcp bProviderTcp) {
        BProvider provider = bProviderTcp.getProvider();
        BSatellite satellite = bProviderTcp.getSatellite();
        // 查询缓存未连接时间
        String redDateKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_SERVER_TIME_DATA_TRANS, satellite.getEnName());
        Object dataInfo = ServiceUtil.util.redisService.get(redDateKey);
        if (null != dataInfo) {
            String redKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SERVER_COUNT_DATAT_RANS, satellite.getEnName(),InformationTypeEnum.DATA_TRANS.getCode());
            Long checkCount = ServiceUtil.util.redisService.incr(redKey, 1), countSzie = 6L;
            log.info("实时数传{} 出境计时 {} /{},开始时间为 {}, 当前时间 {}", satellite.getCnName(), checkCount, countSzie, dataInfo, DateUtil.formatByDefault(LocalDateTime.now()));
            if (checkCount >= countSzie) {
                /* 减去十分钟才是真正的卫星出境时间 */
                LocalDateTime endTime = DateUtil.nowWithoutMillisecond().minusMinutes(countSzie / 6);
                LocalDateTime now = DateUtil.nowWithoutMillisecond();
                log.info("{} !!！开始时间：{},结束时间:{}", satellite.getCnName(), dataInfo, DateUtil.formatByDefault(endTime));
                redisService.del(redKey);
                redisService.del(redDateKey);
                // 标识当前卫星过境，保留对应的圈次信息到缓存,等待下一个圈次
                String redisKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_DATA_TRANS, satellite.getId());
                Object planObj = redisService.get(redisKey);
                if (null != planObj) {
                    Long taskDataId = Long.valueOf(planObj.toString());
                     String satEndKey =  String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_DATA_TRANS_END, satellite.getEnName());
                    redisService.hDel(satEndKey, SatInfoGlobalConstant.END, SatInfoGlobalConstant.START);
                    redisService.del(redisKey);
                    
                    //标识圈次开始信息移除
                    ServiceUtil.util.redisService.del(String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_ING_PRO_ID_SAT_ID, provider.getId(), satellite.getId()));
                    BDataTransmissionTask currentTask = dataTransmissionTaskService.getById(taskDataId);
                    
                    long actualDuration =  Duration.between(currentTask.getActualStartTime(),now).toMillis()/1000;
                    
                    dataTransmissionTaskService.lambdaUpdate()
                            .set(BDataTransmissionTask::getActualEndTime, now)
                            .set(BDataTransmissionTask::getActualDuration, actualDuration)
                            .set(BDataTransmissionTask::getUpdateTime, now)
                            .eq(BDataTransmissionTask::getId, taskDataId).update();
                    try {
                        //通知数传任务，实时数传结束
                        log.info("卫星ID {},数传圈次指令Id  {},通知数传任务，实时数传结束", satellite.getCnName(), taskDataId);
                        ServiceUtil.util.getRocketMQService().asyncSendOrderly(RocketMQGlobalConstant.TOPIC_DATA_TRANSMISSION_MSG.concat(satellite.getId().toString()), Arrays.asList(DataTransmissionMessageBO.makeEndNotification(taskDataId)));
                    } catch (Exception e) {
                        log.error("validateChangeSecretKey", e);
                    }
                }
            }
        }
    }

    @Override
    public void receiveFinishByDataTrans(BProviderTcp bProviderTcp) {
        //数传接收暂停，暂时不要做什么逻辑操作
        BSatellite satellite = bProviderTcp.getSatellite();
        String satEndKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_DATA_TRANS_END, satellite.getEnName());
        if (null != ServiceUtil.util.redisService.hGet(satEndKey, SatInfoGlobalConstant.END)) {
            return;
        }
        String redisKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_DATA_TRANS, satellite.getId());
        Object planObj = redisService.get(redisKey);
        // 必须含有过境圈次
        if (null != planObj) {
            redisService.hSet(satEndKey, SatInfoGlobalConstant.END, true);
            redisService.hDel(satEndKey, SatInfoGlobalConstant.START);
        }
    }
    
    public static void main(String[] args) {
        for (int i = 0; i < 1024; i++) {
            System.err.print(0);
        }
    }
}
