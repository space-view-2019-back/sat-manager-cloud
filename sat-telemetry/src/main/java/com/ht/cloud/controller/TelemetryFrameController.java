package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.FramePlayBackConfig;
import com.ht.cloud.bo.FrameQualityData;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.bo.pkg.AlnesTypeTelemetryPackage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.DEnumerate;
import com.ht.cloud.enums.TaskStatusEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.factory.TelemetryFrameFactory;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.File;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description: 遥测帧相关Controller
 * @author: JiachengLai
 * @create: 2021-03-16
 **/

@Slf4j
@RestController
@RequestMapping("/telemetryFrame")
public class TelemetryFrameController {
    @Autowired
    private IRedisService redisService;

    @Autowired
    private ITDBFrameDataService tdFrameDataService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IDEnumerateService enumerateService;

    @Autowired
    private TelemetryFrameController telemetryFrameController;

    @Autowired
    private IBTelemetryPlanService telemetryPlanService;

    /**
     * 查询遥测帧信息
     *
     * @param satelliteId     卫星id
     * @param timeType        查询时间类型 1-星上时间 2-插入时间
     * @param searchTimeRange 查询时间范围
     */
    @RequestMapping("/query")
    public CommonResponse<? extends Object> queryFrameQualityData(Long satelliteId, Integer timeType
            , @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime[] searchTimeRange) {
        if (satelliteId == null) {
            return CommonResponse.error("传入的satelliteId为空！");
        }
        if (!Arrays.asList(1, 2).contains(timeType)) {
            return CommonResponse.error("传入的TimeType值需为 1-星上时间 或 2-插入时间！");
        }
        if (searchTimeRange.length != 2) {
            return CommonResponse.error("传入的searchTimeRange不为一个时间范围！");
        }
        List<BFrameData> frameDataList = this.tdFrameDataService.query(satelliteId,null, timeType, searchTimeRange[0], searchTimeRange[1]);
        return CommonResponse.success(frameDataList);
    }

    /**
     * 获取对应测控圈次的遥测帧质量
     *
     * @param planId 测控圈次id
     */
    @RequestMapping(value = "/getFrameQuality")
    public CommonResponse<?> getFrameQuality(@RequestParam Long planId) {
        if (ObjectUtil.isNull(planId)) {
            return CommonResponse.validateError("传入的测控圈次id不能为空!");
        }

        BTelemetryPlan plan = this.telemetryPlanService.getById(planId);

        /* 若圈次不存在，返回空数据 */
        if (ObjectUtil.isNull(plan)) {
            return CommonResponse.validateError("测控圈次不存在!");
        }

        LocalDateTime actualStartTime = plan.getActualStartTime();
        LocalDateTime queryStartTime = ObjectUtil.isEmpty(actualStartTime) ? plan.getScheduledStartTime().minusMinutes(5) : actualStartTime;
        LocalDateTime actualEndTime = plan.getActualEndTime();
        LocalDateTime queryEndTime = ObjectUtil.isEmpty(actualEndTime) ? plan.getScheduledEndTime().plusMinutes(5) : actualEndTime;
        List<BFrameData> frameDataList = this.tdFrameDataService.query(plan.getSatelliteId(),plan.getId(),2, queryStartTime, queryEndTime);

        Long totalCount = (long) frameDataList.size();
        Long allTotalCount = Math.abs(LocalDateTimeUtil.between(queryStartTime, queryEndTime, ChronoUnit.SECONDS));
        Long rightCount = frameDataList.stream().filter(BFrameData::getValidFlag).count();
        Long errorCount = frameDataList.stream().filter(item -> !item.getValidFlag()).count();
        Long emptyCount = allTotalCount - rightCount - errorCount;

        Map<String, Long> quality = new HashMap<String, Long>() {{
            put("totalCount", totalCount);
            put("rightCount", rightCount);
            put("allTotalCount", allTotalCount);
            put("errorCount", errorCount);
            put("emptyCount", emptyCount);
        }};

        return CommonResponse.success(quality);
    }

    /**
     * 查询遥测帧质量信息
     *
     * @param satelliteId 卫星id
     * @param planId      圈次id
     */
    @RequestMapping("/queryFrameQualityData")
    public CommonResponse<?> queryFrameQualityData(Long satelliteId, Long planId) {
        if (planId == null) {
            return CommonResponse.error("传入的telemetryPlanId为空！");
        }

        /* 若圈次不存在，返回空数据 */
        Map<String, Object> echartsDataMap = new HashMap<>();
        BTelemetryPlan plan = this.telemetryPlanService.getById(planId);
        if (ObjectUtil.isNull(plan)) {
            return CommonResponse.success(echartsDataMap);
        }

        /* 若圈次未开始，返回空数据 */
        LocalDateTime actualStartTime = plan.getActualStartTime();
        if (ObjectUtil.isNull(actualStartTime)) {
            return CommonResponse.success(echartsDataMap);
        }

        /* 获取圈次遥测帧数据 */
        // 判断Redis中是否存在对应圈次的遥测帧缓存
        List<BFrameData> frameDataList;
        String frameDataRedisKey = String.format(RedisGlobalConstant.LIST_SMC_TELEMETRY_PLAN_FRAMEDATA, planId);
        if (redisService.hasKey(frameDataRedisKey)) {
            // 从Redis中获取对应圈次遥测热点数据
            frameDataList = redisService.lGetAll(frameDataRedisKey)
                    .stream()
                    .map(e -> JacksonUtil.parseObject(e, BFrameData.class))
                    .collect(Collectors.toList());
            // 热点数据续期
            redisService.expire(frameDataRedisKey, 1800);
        } else {
            LocalDateTime actualEndTime = plan.getActualEndTime();
            boolean passing = ObjectUtil.isEmpty(actualEndTime);
            LocalDateTime queryEndTime = passing ? plan.getScheduledEndTime().plusMinutes(5) : actualEndTime;
            frameDataList = this.tdFrameDataService.query(satelliteId,plan.getId(), 2, actualStartTime, queryEndTime);
            if (!passing && CollectionUtil.isNotEmpty(frameDataList)) {
                // 如果过境完毕，将查询出的数据存入Redis缓存中，作为热点数据
                redisService.lPushAll(frameDataRedisKey, 1800L, frameDataList.stream().map(JacksonUtil::toJsonString).toArray());
            }
        }

        if (CollectionUtil.isEmpty(frameDataList)) {
            return CommonResponse.success(echartsDataMap);
        }

        /* 补全时间段内缺失时间 */
        Map<String, List<BFrameData>> insertTimeFrameDatasMap = frameDataList.stream()
                .collect(Collectors.groupingBy(e -> DateUtil.formatByDefault(e.getInsertTime())));
        List<FrameQualityData> resultList = new ArrayList<>();
        LocalDateTime lastOneTime = frameDataList.get(frameDataList.size() - 1).getInsertTime();
        LocalDateTime currentTime = actualStartTime;
        long seconds = Duration.between(currentTime, lastOneTime).getSeconds();

        for (int i = 0; i <= seconds; i++) {
            List<BFrameData> frameDatas = insertTimeFrameDatasMap.get(DateUtil.formatByDefault(currentTime));

            FrameQualityData frameQualityData = new FrameQualityData(currentTime, 0, 0, 0);
            if (CollectionUtil.isEmpty(frameDatas)) { /* 对应时间无遥测帧数据 */
                frameQualityData.addEmptyCount();
                resultList.add(frameQualityData);
            } else { /* 对应时间包含遥测帧数据 */
                frameDatas.forEach(e -> {
                    if (e.getValidFlag()) {
                        frameQualityData.addRightCount();
                    } else {
                        frameQualityData.addWrongCount();
                    }
                });
                resultList.add(frameQualityData);
            }
            currentTime = currentTime.plusSeconds(1);
        }
        /*
         * let timeArr = []
         * let rightArr = []
         * let wrongArr = []
         * let emptyArr = []
         */
        List<String> timeList = new ArrayList<>();
        List<Integer> rightCountList = new ArrayList<>();
        List<Integer> wrongCountList = new ArrayList<>();
        List<Integer> emptyCountList = new ArrayList<>();
        resultList.forEach(item -> {
            timeList.add(DateUtil.formatByDefault(item.getCurrent()));
            rightCountList.add(item.getRightCount());
            wrongCountList.add(item.getWrongCount());
            emptyCountList.add(item.getEmptyCount());
        });
        echartsDataMap.put("timeList", timeList);
        echartsDataMap.put("rightCountList", rightCountList);
        echartsDataMap.put("wrongCountList", wrongCountList);
        echartsDataMap.put("emptyCountList", emptyCountList);

        return CommonResponse.success(echartsDataMap);
    }

    @RequestMapping("/playBackByString")
    public CommonResponse<?> playBackByString(@RequestBody FramePlayBackConfig config) {
        String hexData = config.getHexData();
        if (StrUtil.isEmpty(hexData)) {
            return CommonResponse.error("待回放数据为空！");
        }

        Long satelliteId = config.getSatelliteId();
        BSatellite satellite = this.satelliteService.getById(satelliteId);

        String frameRegex = (String) satellite.getTelemetryParseConfig("遥测帧正则", String.class);
        Matcher matcher = RegexUtil.getMatcher(frameRegex, HexUtil.hex2Bin(hexData));
        List<String> telemetryFrameList = new ArrayList<>();
        while (matcher.find()) {
            telemetryFrameList.add(HexUtil.bin2Hex(matcher.group()));
        }

        if (CollectionUtil.isEmpty(telemetryFrameList)) {
            return CommonResponse.error("传入数据中不存在遥测帧数据！");
        }

        TelemetryParseConfig parseConfig = config.getParseConfig();
        LocalDateTime insertTime = parseConfig.getFrameInsertTime();
        Long planId = parseConfig.getTelemetryPlanId();
        if (ObjectUtil.isNull(insertTime)) {
            BTelemetryPlan telemetryPlan = this.telemetryPlanService.getById(planId);
            if (ObjectUtil.isNotEmpty(telemetryPlan)) {
                insertTime = telemetryPlan.getScheduledStartTime();
            } else {
                insertTime = LocalDateTime.now();
            }
        }

        /* 配置初始化 */
        // 设置是否星时校准
        Boolean needCorrectTime = parseConfig.getCorrectSatelliteTime();
        if (ObjectUtil.isNull(needCorrectTime)) {
            needCorrectTime = false;
            DEnumerate needCorrectTimeEnum = enumerateService.getByLabel("TelemetryPlaybackNeedCorrectTime");
            if (ObjectUtil.isNotNull(needCorrectTimeEnum)) {
                needCorrectTime = Boolean.valueOf(needCorrectTimeEnum.getValue());
            }
        }
        // 设置是否健康判读
        Boolean needHealthCheck = parseConfig.getHealthCheck();
        if (ObjectUtil.isNull(needHealthCheck)) {
            needHealthCheck = false;
            DEnumerate needHealthCheckEnum = enumerateService.getByLabel("TelemetryPlaybackNeedHealthCheck");
            if (ObjectUtil.isNotNull(needHealthCheckEnum)) {
                needHealthCheck = Boolean.valueOf(needHealthCheckEnum.getValue());
            }
        }
        // 设置是WebSocket推送
        Boolean needPushByWebSocket = parseConfig.getPushByWebsocket();
        if (ObjectUtil.isNull(needPushByWebSocket)) {
            needPushByWebSocket = false;
            DEnumerate needPushByWebSocketEnum = enumerateService.getByLabel("TelemetryPlaybackNeedPushByWebSocket");
            if (ObjectUtil.isNotNull(needPushByWebSocketEnum)) {
                needPushByWebSocket = Boolean.valueOf(needPushByWebSocketEnum.getValue());
            }
        }
        // 设置是否跳过延遥解析
        Boolean skipDelayedPackage = parseConfig.getSkipDelayedPackage();
        if (ObjectUtil.isNull(skipDelayedPackage)) {
            skipDelayedPackage = false;
        }
        /* 遥测解析 */
        TelemetryParseConfig telemetryParseConfig = new TelemetryParseConfig(planId, insertTime
                , needCorrectTime, needHealthCheck, needPushByWebSocket, skipDelayedPackage);
        telemetryParseConfig.setParseParam(parseConfig.isParseParam());
        callMqTelemetryFrame(satelliteId,telemetryFrameList,telemetryParseConfig,config);
        return CommonResponse.success();
    }

    private void callMqTelemetryFrame(Long satelliteId, List<String> telemetryFrameList,TelemetryParseConfig telemetryParseConfig,FramePlayBackConfig playBackConfig){
        for (String telemetryFrame : telemetryFrameList) {
            TcpDataMessage tcpData = new TcpDataMessage(satelliteId, telemetryFrame, telemetryParseConfig);
            try {
                /* 修改为走MQ，避免阻塞(区分CAN数据和实时遥测) */
                if(playBackConfig.isCanData()){
                    ServiceUtil.serviceUtil.rocketMQService.syncSendOrderly(RocketMQGlobalConstant.TOPIC_TCP_DATA_MSG, tcpData);
                }else{
                    ServiceUtil.serviceUtil.rocketMQService.syncSendOrderly(RocketMQGlobalConstant.TOPIC_TCP_CAN_DATA_MSG, tcpData);
                }
            } catch (Exception e) {
                log.error("遥测帧解析异常", e);
            }
            ThreadUtil.safeSleep(playBackConfig.getInterval());
        }

    }

    @RequestMapping("/playBackByDat")
    public CommonResponse<?> playBackByDat(@RequestBody FramePlayBackConfig config) {
        try {
            byte[] bytes = FileUtil.readBytes(config.getFilePath());
            config.setHexData(HexUtil.bytesToHex(bytes));
            if (config.getRemoveSourceFile()) {
                FileUtil.del(config.getFilePath());
            }
            return telemetryFrameController.playBackByString(config);
        } catch (Exception e) {
            e.printStackTrace();
            return CommonResponse.error("遥测帧回放失败！");
        }
    }

    @RequestMapping("/playBackObsDat")
    public CommonResponse<?> playBackObsDat(@RequestBody FramePlayBackConfig config) {
        String tempName = UUID.randomUUID() + ".dat";
        String tempPath = System.getProperty("java.io.tmpdir") + File.separator + tempName;
        String obsFilePath = config.getObsFilePath();
        HWOBSUtil.OBSResult result = HWOBSUtil.multipartDownload(config.getBucketName(), obsFilePath, tempPath);
        if (!result.getStatus()) {
            return CommonResponse.error("OBS文件" + obsFilePath + "下载失败!!!");
        }

        config.setFilePath(tempPath);
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            telemetryFrameController.playBackByDat(config);
        });
        return CommonResponse.success();
    }

    /**
     * 回放对应圈次的遥测帧
     */
    @RequestMapping("/playBackByPlanId")
    public CommonResponse<?> playBackByPlanId(@RequestBody FramePlayBackConfig config) {
        TelemetryParseConfig parseConfig = config.getParseConfig();
        Long telemetryPlanId  = parseConfig.getTelemetryPlanId();
        BTelemetryPlan plan = this.telemetryPlanService.getById(telemetryPlanId);
        if (ObjectUtil.isNull(plan)) {
            return CommonResponse.error("指定回放的测控圈次不存在！");
        }
        LocalDateTime queryStartTime = plan.getActualStartTime();
        LocalDateTime actualEndTime = plan.getActualEndTime();
        LocalDateTime queryEndTime = ObjectUtil.isNull(actualEndTime) ? plan.getScheduledEndTime() : actualEndTime;
        Long satelliteId = plan.getSatelliteId();
        List<BFrameData> frameDataList =
                this.tdFrameDataService.query(satelliteId,plan.getId(), 2, queryStartTime, queryEndTime)
                        .stream()
                        .filter(e -> telemetryPlanId.equals(e.getTaskId()))
                        .sorted(Comparator.comparing(BFrameData::getInsertTime))
                        .collect(Collectors.toList());
        config.setSatelliteId(satelliteId);
        frameDataList.forEach(frameData->{
            parseConfig.setFrameInsertTime(frameData.getInsertTime());
            callMqTelemetryFrame(satelliteId,Arrays.asList(frameData.getFrameData()),parseConfig,config);
        });
        return CommonResponse.success();
    }

    /**
     * 将微厘平台遥测信息(hex)重组装为遥测帧(hex)
     */
    @RequestMapping("/repackageToAlnesFrame")
    public CommonResponse<?> repackageToAlnesFrame(Long satelliteId, String[] packageHexList) {
        boolean delayFlag = false;
        BSatellite satellite = ServiceUtil.getCustomRedisService().getSatellite(satelliteId);
        Boolean automaticJudge = (Boolean) satellite.getTelemetryParseConfig("判断遥测类型", Boolean.class);
        if (automaticJudge) {
            /* 获取并设定本圈次初始化星时 */
//            LocalDateTime currentSatTime = parseSatelliteTime(satellite, HexUtil.hex2Bin(packageHexList[0].substring(8, 20)));
//            LocalDateTimeUtil.between(currentSatTime,LocalDateTime.now(),ChronoUnit.)



            String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, satelliteId);
            Object planJsonObj = redisService.get(telemetryKey);
            Long planId = null;
            if (ObjectUtils.isEmpty(planJsonObj)) {
                LocalDateTime now = LocalDateTime.now();
                List<BTelemetryPlan> plans = telemetryPlanService.lambdaQuery()
                        .eq(BTelemetryPlan::getSatelliteId, satelliteId)
                        .between(BTelemetryPlan::getScheduledStartTime, now.minusMinutes(15), now.plusMinutes(15))
                        .isNull(BTelemetryPlan::getActualEndTime)
                        .eq(BTelemetryPlan::getStatus, TaskStatusEnum.NORMAL.getStatus())
                        .orderByAsc(BTelemetryPlan::getScheduledStartTime)
                        .list();
                if (CollectionUtil.isNotEmpty(plans)) {
                    planId = plans.get(0).getId();
                }
            } else {
                planId = JacksonUtil.parseObject(planJsonObj, Long.class);
            }
            /* 获取并设定本圈次初始化星时 */
            LocalDateTime currentSatTime = parseSatelliteTime(satellite, HexUtil.hex2Bin(packageHexList[0].substring(8, 20)));
            log.info("currentSatTime==>>> {} ",LocalDateTimeUtil.formatNormal(currentSatTime));
            if (ObjectUtil.isNotNull(planId)) {
                LocalDateTime planInitSatTime;
                String planIdStr = planId.toString();
                Object planInitSatTimeObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_TELEMETRY_PLAN_INITSATTIME, planIdStr);
                if (ObjectUtil.isNull(planInitSatTimeObj)) {
                    BFrameData lastFrame = ServiceUtil.serviceUtil.tdFrameDataService.queryLast(satelliteId);
                    planInitSatTime = ObjectUtil.isNull(lastFrame) ? currentSatTime : lastFrame.getSatelliteTime();
                    redisService.hSet(RedisGlobalConstant.HASH_SMC_TELEMETRY_PLAN_INITSATTIME, planIdStr, DateUtil.formatAccurately(planInitSatTime), 1800);
                } else {
                    planInitSatTime = DateUtil.toLocalDateTime(planInitSatTimeObj.toString(), "yyyy-MM-dd HH:mm:ss.SSS");
                }
                planInitSatTime = planInitSatTime.minusMinutes(10);
                if (currentSatTime.isBefore(planInitSatTime)) {
                    delayFlag = true;
                }
            }
        }
        return CommonResponse.success(AlnesTypeTelemetryPackage.repackageToFrame(satelliteId, delayFlag, Arrays.asList(packageHexList)));
    }

    /**
     * 将信息时间bin转为星时
     */
    private LocalDateTime parseSatelliteTime(BSatellite satellite, String bin) {
        LocalDateTime baseTime = (LocalDateTime) satellite.getTelemetryParseConfig("星时基准时间", LocalDateTime.class);
        String satTimeRegex = (String) satellite.getTelemetryParseConfig("信息时间正则", String.class);
        Matcher matcher = RegexUtil.getMatcher(satTimeRegex, bin);
        matcher.find();
        Long week = HexUtil.bin2Long(matcher.group(1));
        Long second = HexUtil.bin2Long(matcher.group(2));
        Long millionSecond = HexUtil.bin2Long(matcher.group(3));
        return baseTime.plusWeeks(week)
                .plusSeconds(second)
                .plusNanos(millionSecond * 1000000)
                .plusHours(8);
    }

}
