package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.io.IoUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.cache.CacheManager;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.FramePlaybackConfig;
import com.ht.cloud.model.bo.TelemetryFrameDataMessage;
import com.ht.cloud.model.entity.BFrameData;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.BTelemetryPlan;
import com.ht.cloud.model.enums.DelayFlagEnum;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import com.ht.cloud.model.enums.TimeTypeEnum;
import com.ht.cloud.model.vo.TelemetryParseConfig;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IRocketMQService;
import com.ht.cloud.service.ITDBFrameDataService;
import com.ht.cloud.telemetry.FrameQualityData;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
    private IRocketMQService rocketMQService;

    @Autowired
    private ITDBFrameDataService tdFrameDataService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IBTelemetryPlanService telemetryPlanService;

    /**
     * 获取对应测控圈次的遥测帧质量
     *
     * @param planId 测控圈次id
     */
    @RequestMapping(value = "/getFrameQuality")
    @SaCheckPermission(value = {"instructionSend:display", "screen:screen"}, mode = SaMode.OR)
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
        List<BFrameData> frameDataList = this.tdFrameDataService.query(
                plan.getSatelliteId(), plan.getId(),
                TimeTypeEnum.INSERT_TIME, false,
                queryStartTime, queryEndTime);

        Long totalCount = (long) frameDataList.size();
        Long allTotalCount = Math.abs(LocalDateTimeUtil.between(queryStartTime, queryEndTime, ChronoUnit.SECONDS));
        Long rightCount = frameDataList.stream().filter(BFrameData::getValid).count();
        Long errorCount = frameDataList.stream().filter(item -> !item.getValid()).count();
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
    @SaCheckPermission(value = {"instructionSend:display", "taskManagement:display"})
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
        List<BFrameData> frameDataList = CacheManager.getTaskFrameDataList(planId);
        if (frameDataList == null) {
            LocalDateTime actualEndTime = plan.getActualEndTime();
            boolean passing = ObjectUtil.isEmpty(actualEndTime);
            LocalDateTime queryEndTime = passing ? plan.getScheduledEndTime().plusMinutes(5) : actualEndTime;
            frameDataList = this.tdFrameDataService.query(satelliteId, plan.getId(), TimeTypeEnum.INSERT_TIME, false, actualStartTime, queryEndTime);
            if (!passing && CollectionUtil.isNotEmpty(frameDataList)) {
                // 如果过境完毕，将查询出的数据存入Redis缓存中，作为热点数据
                CacheManager.cacheTaskFrameDataList(planId, frameDataList);
            }
        }

        if (CollectionUtil.isEmpty(frameDataList)) {
            return CommonResponse.success(echartsDataMap);
        }

        /* 补全时间段内缺失时间 */
        Map<String, List<BFrameData>> insertTimeFrameDatasMap = frameDataList.stream()
                .collect(Collectors.groupingBy(e -> DateUtil.formatByDefault(e.getInsertTime())));
        List<FrameQualityData> resultList = new ArrayList<>();
        LocalDateTime lastOneTime = DateUtil.toLocalDateTime(frameDataList.get(frameDataList.size() - 1).getInsertTime());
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
                    if (e.getValid()) {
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
    @SaCheckPermission(value = "taskManagement:manage")
    public CommonResponse<?> playBackByString(@RequestBody FramePlaybackConfig config) {
        String hexData = config.getHexData();
        if (StrUtil.isEmpty(hexData)) {
            return CommonResponse.error("待回放数据为空！");
        }

        Long satelliteId = config.getSatelliteId();
        BSatellite satellite = this.satelliteService.getById(satelliteId);
        List<String> telemetryFrameList = new ArrayList<>();
        Pattern pattern;
        /* 如果属于常规帧，则使用正则表达式匹配帧数据 */
        if (BSatellite.FrameTypeEnum.REGULAR.equals(satellite.getFrameType())) {
            pattern = Pattern.compile(satellite.getRegularFrameParseConfig().getFrameRegex());
        } else {
            pattern = CacheManager.getAlnesPkgPattern(satelliteId);
        }
        Matcher matcher = pattern.matcher(hexData);
        while (matcher.find()) {
            telemetryFrameList.add(matcher.group());
        }

        /* 校验帧数据是否存在 */
        if (CollectionUtil.isEmpty(telemetryFrameList)) {
            return CommonResponse.error("传入数据中不存在遥测帧数据！");
        }
        /* 遥测解析 */
        callMqTelemetryFrame(satelliteId, telemetryFrameList, config);
        return CommonResponse.error("正在回放： " + satellite.getCnName());
    }

    private void callMqTelemetryFrame(Long satelliteId, List<String> telemetryFrameList, FramePlaybackConfig playBackConfig) {
        for (String telemetryFrame : telemetryFrameList) {
            TelemetryFrameDataMessage tcpData = new TelemetryFrameDataMessage(satelliteId, HexUtil.hexToBytes(telemetryFrame), playBackConfig.getParseConfig());
            try {
                /* 修改为走MQ，避免阻塞(区分CAN数据和实时遥测) */
                if (TelemetryParseConfig.DataTypeEnum.REALTIME.equals(playBackConfig.getParseConfig().dataTypeEnum)) {
                    rocketMQService.syncSendOrderly(RocketMQGlobalConstant.TOPIC_TELEMETRY_FRAME_DATA_MSG.concat(satelliteId.toString()), tcpData);
                } else {
                    rocketMQService.syncSendOrderly(RocketMQGlobalConstant.TOPIC_TCP_CAN_DATA_MSG, tcpData);
                }
            } catch (Exception e) {
                log.error("遥测帧解析异常", e);
            }
            ThreadUtil.safeSleep(playBackConfig.getInterval());
        }

    }

    @RequestMapping("/playBackByDat")
    @SaCheckPermission(value = "taskManagement:manage")
    public CommonResponse<?> playbackByDat(@RequestBody FramePlaybackConfig config) {
        try {
            byte[] bytes = FileUtil.readBytes(config.getFilePath());
            config.setHexData(ByteUtil.toHex(bytes));
            if (ObjectUtil.isNotNull(config.getRemoveSourceFile())
                    && config.getRemoveSourceFile()) {
                FileUtil.del(config.getFilePath());
            }
            return playBackByString(config);
        } catch (Exception e) {
            e.printStackTrace();
            return CommonResponse.error("遥测帧回放失败！");
        }
    }

    @RequestMapping("/playBackByFile")
    @SaCheckPermission(value = "taskManagement:manage")
    public CommonResponse<?> playBackByFile(@RequestBody FramePlaybackConfig config) {
        try {
            config.setHexData(FileUtil.readUtf8String(config.getFilePath()));
            if (ObjectUtil.isNotNull(config.getRemoveSourceFile())
                    && config.getRemoveSourceFile()) {
                FileUtil.del(config.getFilePath());
            }
            return playBackByString(config);
        } catch (Exception e) {
            e.printStackTrace();
            return CommonResponse.error("遥测帧回放失败！");
        }
    }

    /**
     * @param file            文件流
     * @param interval        回放间隔
     * @param healthCheck     是否参数健康判读
     * @param pushByWebsocket 是否WebSocket推送
     * @param insertTime      插入时间（yyyy-MM-dd HH:mm:ss）
     * @return
     */
    @RequestMapping("/playBackByRemoteFile")
    @SaCheckPermission(value = "taskManagement:manage")
    public CommonResponse<?> playBackByRemoteFile(@RequestParam MultipartFile file,
                                                  @RequestParam Integer interval,
                                                  @RequestParam boolean healthCheck,
                                                  @RequestParam boolean pushByWebsocket,
                                                  @RequestParam String insertTime) {
        LocalDateTime checkTime = null;
        String syncCode = "1ACFFC1D", hexData = null;
        try {
            checkTime = LocalDateTimeUtil.parse(insertTime, DatePattern.NORM_DATETIME_PATTERN);
            hexData = ByteUtil.toHex(IoUtil.readBytes(file.getInputStream()));
        } catch (Exception e) {
            e.printStackTrace();
            return CommonResponse.error("文件解析失败！");
        }
        if (StrUtil.isEmpty(hexData)) {
            return CommonResponse.error("文件过小");
        }
        String frameData = hexData.substring(0, 1024 * 2);
        if (frameData.lastIndexOf(syncCode) != 0) {
            frameData = frameData.substring(0, 512 * 2);
        }
        BSatellite curSat = null;
        List<BSatellite> satelliteList = satelliteService.lambdaQuery().eq(BSatellite::getStatus, Boolean.TRUE)
                .eq(BSatellite::getFrameType, BSatellite.FrameTypeEnum.REGULAR)
                .isNotNull(BSatellite::getFrameParseConfig).list();
        for (BSatellite satellite : satelliteList) {
            Pattern pattern = Pattern.compile(satellite.getRegularFrameParseConfig().getFrameRegex());
            Matcher matcher = pattern.matcher(frameData);
            if (matcher.find()) {
                curSat = satellite;
                break;
            }
        }
        if (ObjectUtil.isNull(curSat)) {
            return CommonResponse.error("未适配到卫星进行解析");
        }
        TelemetryParseConfig parseConfig = new TelemetryParseConfig(IdUtil.getSnowflakeNextId(),
                Timestamp.from(checkTime.atZone(ZoneId.of("Asia/Shanghai")).toInstant()),
                TelemetryParseConfig.DataTypeEnum.PLAYBACK, Boolean.FALSE);
        parseConfig.setHealthCheck(healthCheck);
        parseConfig.setPushByWebsocket(pushByWebsocket);
        FramePlaybackConfig config = FramePlaybackConfig.makeStringConfig(curSat.getId(), hexData, interval, parseConfig);
        return playBackByString(config);
    }

    @RequestMapping("/playBackObsDat")
    @SaCheckPermission(value = "taskManagement:manage")
    public CommonResponse<?> playbackObsDat(@RequestBody FramePlaybackConfig config) {
        String tempName = UUID.randomUUID() + ".dat";
        String tempPath = System.getProperty("java.io.tmpdir") + tempName;
        String obsFilePath = config.getObsFilePath();
        HWOBSUtil.OBSResult result = HWOBSUtil.multipartDownload(config.getBucketName(), obsFilePath, tempPath);
        if (!result.getStatus()) {
            return CommonResponse.error("OBS文件" + obsFilePath + "下载失败!!!");
        }
        config.setFilePath(tempPath);
        CachedThreadPoolSingleton.getInstance().execute(() -> playbackByDat(config));
        return CommonResponse.success("开始回放》》" + obsFilePath);
    }

    /**
     * 获取卫星当前解析帧星时
     *
     * @param satelliteId 卫星id
     * @param delay       延遥标识，true-延遥 false-实遥
     */
    @RequestMapping("/getSatelliteTime")
    @SaCheckPermission(value = "内部使用")
    public CommonResponse<String> getSatelliteTime(Long satelliteId, Long taskId, Boolean delay) {
        Timestamp satelliteTime = CacheManager.getSatelliteTime(satelliteId, taskId, DelayFlagEnum.getEnum(delay));
        String formattedTime = DateUtil.format(satelliteTime, "yyyy-MM-dd HH:mm:ss.SSS");
        return CommonResponse.success(formattedTime);
    }

    /**
     * 根据遥测帧表获取里指定星时最近的数据星时
     */
    @RequestMapping("/queryLatestSatelliteTime")
    @SaCheckPermission(value = "内部使用")
    public CommonResponse<LocalDateTime> queryLatestSatelliteTime(Long satelliteId, TelemetryTypeEnum[] typeEnums, LocalDateTime t0) {
        BFrameData bFrameData = tdFrameDataService.queryLatestSatelliteTime(satelliteId, typeEnums, t0);
        if (bFrameData == null) {
            return CommonResponse.error("不存在指定时间段数据");
        }
        return CommonResponse.success(DateUtil.toLocalDateTime(bFrameData.getSatelliteTime()));
    }

}
