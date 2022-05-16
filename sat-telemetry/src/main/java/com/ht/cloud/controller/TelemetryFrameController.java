package com.ht.cloud.controller;

import java.io.File;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.FramePlayBackConfig;
import com.ht.cloud.bo.FrameQualityData;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.DEnumerate;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.factory.TelemetryFrameFactory;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.ITDBFrameDataService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.HWOBSUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.RegexUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.utils.ThreadUtil;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.ObjectUtil;
import lombok.extern.slf4j.Slf4j;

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

        List<BFrameData> frameDataList = this.tdFrameDataService.query(satelliteId, timeType, searchTimeRange[0], searchTimeRange[1]);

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
        List<BFrameData> frameDataList = this.tdFrameDataService.query(plan.getSatelliteId(), 2, queryStartTime, queryEndTime);

        long totalCount = frameDataList.size();
        long rightCount = frameDataList.stream().filter(BFrameData::getIsValid).count();
        long errorCount = totalCount - rightCount;

        Map<String, Long> quality = new HashMap<String, Long>() {{
            put("totalCount", totalCount);
            put("rightCount", rightCount);
            put("errorCount", errorCount);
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

        Map<String, Object> echartsDataMap = new HashMap<>();
        BTelemetryPlan plan = this.telemetryPlanService.getById(planId);

        /* 若圈次不存在，返回空数据 */
        if (ObjectUtil.isNull(plan)) {
            return CommonResponse.success(echartsDataMap);
        }

        /* 若圈次未开始，返回空数据 */
        LocalDateTime actualStartTime = plan.getActualStartTime();
        if (ObjectUtil.isNull(actualStartTime)) {
            return CommonResponse.success(echartsDataMap);
        }

        LocalDateTime actualEndTime = plan.getActualEndTime();
        LocalDateTime queryEndTime = ObjectUtil.isEmpty(actualEndTime) ? plan.getScheduledEndTime().plusMinutes(5) : actualEndTime;
        List<BFrameData> frameDataList = this.tdFrameDataService.query(satelliteId, 2, actualStartTime, queryEndTime);
        if (CollectionUtil.isEmpty(frameDataList)) {
            return CommonResponse.success(new ArrayList<>());
        }

        /* 补全时间段内缺失时间 */
        Map<String, List<BFrameData>> insertTimeFrameDataList = frameDataList.stream()
                .collect(Collectors.groupingBy(e -> DateUtil.formatByDefault(e.getInsertTime())));
        List<FrameQualityData> resultList = new ArrayList<>();
        LocalDateTime firstOneTime = frameDataList.get(0).getInsertTime();
        LocalDateTime lastOneTime = frameDataList.get(frameDataList.size() - 1).getInsertTime();
        LocalDateTime currentTime = firstOneTime;

        while (currentTime.isBefore(lastOneTime)) {
            List<BFrameData> list = insertTimeFrameDataList.get(DateUtil.formatByDefault(currentTime));

            FrameQualityData frameQualityData = new FrameQualityData(currentTime, 0, 0, 0);
            if (CollectionUtil.isEmpty(list)) { /* 对应时间无遥测帧数据 */
                frameQualityData.addEmptyCount();
                resultList.add(frameQualityData);
            } else { /* 对应时间包含遥测帧数据 */
                for (BFrameData tempFrameData : list) {
                    if (tempFrameData.getIsValid()) {
                        frameQualityData.addRightCount();
                    } else {
                        frameQualityData.addWrongCount();
                    }
                }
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

        String regex = "1ACFFC1D" + satellite.getSignCode() + "\\w{1012}";
        Matcher matcher = RegexUtil.getMatcher(regex, StrUtil.deleteWhitespace(hexData.toUpperCase()));

        List<String> telemetryFrameList = new ArrayList<>();
        while (matcher.find()) {
            telemetryFrameList.add(matcher.group());
        }

        if (CollectionUtil.isEmpty(telemetryFrameList)) {
            return CommonResponse.error("传入数据中不存在遥测帧数据！");
        }

        LocalDateTime insertTime = config.getInsertTime();
        Long planId = config.getTelemetryPlanId();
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
        Boolean needCorrectTime = config.getNeedCorrectTime();
        if (ObjectUtil.isNull(needCorrectTime)) {
            needCorrectTime = false;
            DEnumerate needCorrectTimeEnum = enumerateService.getByLabel("TelemetryPlaybackNeedCorrectTime");
            if (ObjectUtil.isNotNull(needCorrectTimeEnum)) {
                needCorrectTime = Boolean.valueOf(needCorrectTimeEnum.getValue());
            }
        }
        // 设置是否健康判读
        Boolean needHealthCheck = config.getNeedHealthCheck();
        if (ObjectUtil.isNull(needHealthCheck)) {
            needHealthCheck = false;
            DEnumerate needHealthCheckEnum = enumerateService.getByLabel("TelemetryPlaybackNeedHealthCheck");
            if (ObjectUtil.isNotNull(needHealthCheckEnum)) {
                needHealthCheck = Boolean.valueOf(needHealthCheckEnum.getValue());
            }
        }
        // 设置是WebSocket推送
        Boolean needPushByWebSocket = config.getNeedPushByWebSocket();
        if (ObjectUtil.isNull(needPushByWebSocket)) {
            needPushByWebSocket = false;
            DEnumerate needPushByWebSocketEnum = enumerateService.getByLabel("TelemetryPlaybackNeedPushByWebSocket");
            if (ObjectUtil.isNotNull(needPushByWebSocketEnum)) {
                needPushByWebSocket = Boolean.valueOf(needPushByWebSocketEnum.getValue());
            }
        }

        /* 遥测解析 */
        for (String telemetryFrame : telemetryFrameList) {
            TcpDataMessage tcpData = new TcpDataMessage(satelliteId, telemetryFrame, planId, insertTime,
                    needCorrectTime, needHealthCheck, needPushByWebSocket,
                    config.getSkipDelayedPackage());
            try {
                TelemetryFrameFactory.makeTelemetryFrame(tcpData).unpack();
            } catch (Exception e) {
                log.error("遥测帧解析异常", e);
            }
            ThreadUtil.safeSleep(config.getInterval());
        }

        return CommonResponse.success();
    }

    @RequestMapping("/playBackByDat")
    public CommonResponse<?> playBackByDat(@RequestBody FramePlayBackConfig config) {
        try {
            byte[] bytes = FileUtil.readBytes(config.getFilePath());
            config.setHexData(HexUtil.bytesToHex(bytes));
            if(config.getRemoveSourceFile()) {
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
    public CommonResponse<?> playBackByPlanId(Long telemetryPlanId, Integer interval) {
        BTelemetryPlan plan = this.telemetryPlanService.getById(telemetryPlanId);
        if (ObjectUtil.isNull(plan)) {
            return CommonResponse.error("指定回放的测控圈次不存在！");
        }

        LocalDateTime queryStartTime = plan.getActualStartTime();
        LocalDateTime actualEndTime = plan.getActualEndTime();
        LocalDateTime queryEndTime = ObjectUtil.isNull(actualEndTime) ? plan.getScheduledEndTime() : actualEndTime;
        Long satelliteId = plan.getSatelliteId();
        List<BFrameData> frameDataList =
                this.tdFrameDataService.query(satelliteId, 2, queryStartTime, queryEndTime)
                        .stream()
                        .filter(e -> telemetryPlanId.equals(e.getTelemetryPlanId()))
                        .sorted(Comparator.comparing(BFrameData::getInsertTime))
                        .collect(Collectors.toList());

        for (BFrameData frameData : frameDataList) {
            FramePlayBackConfig config = new FramePlayBackConfig();
            config.setSatelliteId(satelliteId);
            config.setTelemetryPlanId(telemetryPlanId);
            config.setInsertTime(frameData.getInsertTime());
            config.setHexData(frameData.getFrameData());
            telemetryFrameController.playBackByString(config);
            ThreadUtil.safeSleep(interval);
        }
        return CommonResponse.success();
    }
}
