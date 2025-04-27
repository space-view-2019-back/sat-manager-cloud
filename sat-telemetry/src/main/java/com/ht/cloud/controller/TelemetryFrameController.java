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
import com.ht.cloud.factory.TelemetryFrameFactory;
import com.ht.cloud.factory.VirtualThreadExecutorSingleton;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.FrameExtract;
import com.ht.cloud.model.bo.FramePlaybackConfig;
import com.ht.cloud.model.bo.TelemetryFrameDataMessage;
import com.ht.cloud.model.dto.UpdateAlnesPushChannel;
import com.ht.cloud.model.dto.bds.ReceiveBdsFrameDTO;
import com.ht.cloud.model.entity.BFrameData;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.BTelemetryPlan;
import com.ht.cloud.model.enums.DelayFlagEnum;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import com.ht.cloud.model.enums.TimeTypeEnum;
import com.ht.cloud.model.vo.FrameUnpackResult;
import com.ht.cloud.model.vo.ShowAlnesPushChannel;
import com.ht.cloud.model.vo.TelemetryParseConfig;
import com.ht.cloud.service.*;
import com.ht.cloud.telemetry.FrameQualityData;
import com.ht.cloud.utils.*;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.openjdk.jmh.util.FileUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.text.ParseException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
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

    @Autowired
    private IDEnumerateService enumerateService;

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
        return CommonResponse.error(String.format("正在回放：%s，共 %s 帧 ", satellite.getCnName(), telemetryFrameList.size()));
    }

    private void callMqTelemetryFrame(Long satelliteId, List<String> telemetryFrameList, FramePlaybackConfig playBackConfig) {
        VirtualThreadExecutorSingleton.getInstance().execute(() -> {
            for (String telemetryFrame : telemetryFrameList) {
                TelemetryFrameDataMessage tcpData = new TelemetryFrameDataMessage(satelliteId, HexUtil.hexToBytes(telemetryFrame), playBackConfig.getParseConfig());
                try {
                    /* 修改为走MQ，避免阻塞(区分CAN数据和实时遥测) */
                    if (TelemetryParseConfig.DataTypeEnum.REALTIME.equals(playBackConfig.getParseConfig().dataTypeEnum)) {
                        rocketMQService.syncSendOrderly(RocketMQGlobalConstant.TOPIC_TELEMETRY_FRAME_DATA_MSG.concat(satelliteId.toString()), tcpData);
                    } else {
                        rocketMQService.syncSendOrderly(RocketMQGlobalConstant.TOPIC_TCP_CAN_DATA_MSG, tcpData);
                    }

//                    TelemetryFrameFactory.makeTelemetryFrame(tcpData).unpack();
                } catch (Exception e) {
                    log.error("遥测帧解析异常", e);
                }
                ThreadUtil.safeSleep(playBackConfig.getInterval());
            }
        });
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

  @RequestMapping("/test2")
    public CommonResponse<?> test2(@RequestParam String fileName) throws Exception {
      TelemetryParseConfig parseConfig = new TelemetryParseConfig(
              IdUtil.getSnowflakeNextId(),
              DateUtil.toTimestamp(LocalDateTime.now()),
              TelemetryParseConfig.DataTypeEnum.REALTIME,
              false);

      Collection<String> logsData = FileUtils.readAllLines( new File("C:\\Users\\wh\\Desktop\\logs\\"+fileName));
      logsData.stream().forEach(item -> {
          String[] tiems =item.split("#");
          if("000209".equals(tiems[1].substring(0,6)) ){
              // parseConfig.setTempDate(tiems[0]);
              parseConfig.setPushByWebsocket(true);
              String hexData  = tiems[1].substring(64);
              if("5024".equals(hexData.substring(0,4))){

                  hexData = "00020991000092810000820010060361000062555541000042006200710000725043005B01A81E6C513B0B910CCD0B4E0BD5037F0381038A03CB03C601C2003D0000037D0381038903CC03CA01C8003C00000000000000000000000000000000400F000000000000000020820832140050005000500050000000000101";
                  TelemetryFrameDataMessage tcpData = new TelemetryFrameDataMessage(1873897065939390464L, HexUtil.hexToBytes(hexData), parseConfig);
                  try {
                      // rocketMQService.syncSendOrderly(RocketMQGlobalConstant.TOPIC_TELEMETRY_FRAME_DATA_MSG.concat(tcpData.getSatelliteId().toString()), tcpData);
                   TelemetryFrameFactory.makeTelemetryFrame(tcpData).unpack();
                  } catch (Exception e) {
                      log.error("遥测帧解析异常", e);
                  }
                  try {
                  } catch (Exception e) {
                      log.error("错误数据 {}",hexData);
                  }
              }
          }
      });
      return CommonResponse.success();
    }

    @PostMapping("/updateAlnesPushChannel")
    public CommonResponse<?> updateAlnesPushChannel(@RequestBody @Valid UpdateAlnesPushChannel updateAlnesPushChannel) {
        if(!JacksonUtil.jsonToList(enumerateService.getByLabel("ALNES_PUSH_CHANNEL_USER").getValue(),Long.class).contains(ExtendedStpUtil.getLoginInfo().getId())){
            return CommonResponse.error("无权限更新！");
        }
        boolean updateSuccess= satelliteService.lambdaUpdate().set(BSatellite::getPushChannel,updateAlnesPushChannel.getPushChannel())
                .eq(BSatellite::getId,updateAlnesPushChannel.getSatelliteId())
                .update();
        if(!updateSuccess){
            return CommonResponse.error("更新推送渠道失败！");
        }
        BSatellite satellite = CacheManager.getSatellite(updateAlnesPushChannel.getSatelliteId());
        log.info("{} 切换卫星 推送渠道[{}] ==>> [{}]",ExtendedStpUtil.getLoginInfo().getNickname(),satellite.getPushChannel(),updateAlnesPushChannel.getPushChannel());
        satellite.setPushChannel(updateAlnesPushChannel.getPushChannel());
        return CommonResponse.success();
    }

    @PostMapping("/getAlnesPushChannel")
    public CommonResponse<ShowAlnesPushChannel> getAlnesPushChannel(@RequestBody @Valid UpdateAlnesPushChannel updateAlnesPushChannel) {
        BSatellite satellite = CacheManager.getSatellite(updateAlnesPushChannel.getSatelliteId());
        if(ObjectUtil.isNull(satellite)){
            return CommonResponse.error("更新推送渠道失败！");
        }
        return CommonResponse.success(new ShowAlnesPushChannel(
                JacksonUtil.jsonToList(enumerateService.getByLabel("ALNES_PUSH_CHANNEL_USER").getValue(),Long.class).contains(ExtendedStpUtil.getLoginInfo().getId())
                , satellite.getPushChannel()));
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
    public CommonResponse<?> playBackByRemoteFile(@RequestParam MultipartFile file,
                                                  @RequestParam Integer interval,
                                                  @RequestParam boolean healthCheck,
                                                  @RequestParam boolean pushByWebsocket,
                                                  @RequestParam String insertTime) {
        LocalDateTime checkTime = null;
        try {
            checkTime = LocalDateTimeUtil.parse(insertTime, DatePattern.NORM_DATETIME_PATTERN);
        } catch (Exception e) {
            e.printStackTrace();
            return CommonResponse.error("文件解析失败！");
        }
        CommonResponse<FrameExtract> extractRet = extractFileData(file);
        if (!extractRet.isStatus()) {
            return extractRet;
        }
        FrameExtract frameExtract = extractRet.getInfo();
        TelemetryParseConfig parseConfig = new TelemetryParseConfig(IdUtil.getSnowflakeNextId(),
                Timestamp.from(checkTime.atZone(ZoneId.of("Asia/Shanghai")).toInstant()),
                TelemetryParseConfig.DataTypeEnum.PLAYBACK, Boolean.FALSE);
        parseConfig.setHealthCheck(healthCheck);
        parseConfig.setPushByWebsocket(pushByWebsocket);
        FramePlaybackConfig config = FramePlaybackConfig.makeStringConfig(frameExtract.getSatellite().getId(), frameExtract.getHexData(), interval, parseConfig);
        return playBackByString(config);
    }


    @RequestMapping("/aitFrameExtract")
    public CommonResponse<?> aitFrameExtract(@RequestParam MultipartFile file, HttpServletResponse response) {
        CommonResponse<FrameExtract> extractRet = extractFileData(file);
        if (!extractRet.isStatus()) {
            return extractRet;
        }
        FrameExtract frameExtract = extractRet.getInfo();
        Pattern pattern = Pattern.compile(frameExtract.getSatellite().getRegularFrameParseConfig().getFrameRegex());
        Matcher matcher = pattern.matcher(frameExtract.getHexData());
        AtomicInteger frameCount = new AtomicInteger();
        StringBuilder frameBuilder = new StringBuilder();
        while (matcher.find()) {
            frameCount.incrementAndGet();
            frameBuilder.append(matcher.group());
        }
        /* 校验帧数据是否存在 */
        if (frameCount.get() < 0) {
            return CommonResponse.error("传入数据中不存在遥测帧数据！");
        }
        log.info("{}#提取到遥测帧#{}", frameExtract.getSatellite().getCnName(), frameCount.get());
        String tempName = frameExtract.getSatellite().getEnName() + "_" + UUID.randomUUID() + ".dat";
        writeFile(response, tempName, frameBuilder);
        return CommonResponse.success();
    }

    private void writeFile(HttpServletResponse response, String fileName, StringBuilder frameBuilder) {
        try {
            String utfName = URLEncoder.encode(fileName, "UTF-8");
//            response.setContentType("application/vnd.ms-excel;charset=UTF-8");
            response.setHeader("Content-Disposition", "attachment;filename=" + utfName);
            response.setHeader("File-Name", utfName);
            response.setHeader("Output-Stream", Boolean.TRUE.toString());
            response.setHeader("Access-Control-Expose-Headers", "Content-Disposition,File-Name");
            ServletOutputStream outputStream = response.getOutputStream();
            outputStream.write(HexUtil.hexToBytes(frameBuilder.toString()));
            outputStream.close();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

    }

    private CommonResponse<FrameExtract> extractFileData(MultipartFile file) {
        String syncCode = "1ACFFC1D", hexData = null;
        try {
            hexData = ByteUtil.toHex(IoUtil.readBytes(file.getInputStream()));
        } catch (Exception e) {
            e.printStackTrace();
            return CommonResponse.error("文件解析失败！");
        }
        if (StrUtil.isEmpty(hexData)) {
            return CommonResponse.error("文件过小");
        }
        String frameData = hexData.substring(0, 1024 * 2);
        int syncIdx = frameData.lastIndexOf(syncCode);
        if (syncIdx < 0) {
            return CommonResponse.error("文件不规范");
        }
        syncIdx = syncIdx + syncCode.length();
        String signCode = frameData.substring(syncIdx, syncIdx + 4);
        BSatellite curSat = null;
        List<BSatellite> satelliteList = satelliteService.lambdaQuery().eq(BSatellite::getStatus, Boolean.TRUE)
                .eq(BSatellite::getFrameType, BSatellite.FrameTypeEnum.REGULAR)
                .isNotNull(BSatellite::getSignCode).list();
        for (BSatellite satellite : satelliteList) {
            if (satellite.getSignCode().equals(signCode)) {
                curSat = satellite;
                break;
            }
        }
        if (ObjectUtil.isNull(curSat)) {
            return CommonResponse.error("未适配到卫星进行解析");
        }
        return CommonResponse.success(new FrameExtract(hexData, curSat));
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
        VirtualThreadExecutorSingleton.getInstance().execute(() -> playbackByDat(config));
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

    @RequestMapping("/receiveBds")
    public CommonResponse<String> receiveBds(@RequestBody @Valid ReceiveBdsFrameDTO receiveBdsFrameDTO) {
        TelemetryParseConfig parseConfig = new TelemetryParseConfig(
                IdUtil.getSnowflakeNextId(),
                DateUtil.toTimestamp(LocalDateTime.now()),
                TelemetryParseConfig.DataTypeEnum.REALTIME,
                Boolean.FALSE);
        TelemetryFrameDataMessage tcpData = new TelemetryFrameDataMessage(receiveBdsFrameDTO.getSatelliteId(),
                HexUtil.hexToBytes(receiveBdsFrameDTO.getBdsData()),  parseConfig);
        try {
            tcpData.setBds(Boolean.TRUE);
            rocketMQService.syncSendOrderly(RocketMQGlobalConstant.TOPIC_TELEMETRY_FRAME_DATA_MSG
                    .concat(tcpData.getSatelliteId().toString()), tcpData);
        } catch (Exception e) {
            log.error("遥测帧解析异常", e);
        }
        return CommonResponse.success();
    }

    public static void main(String[] args) throws IOException {

        JacksonUtil.toJsonString(Arrays.asList(1555763313666650114L,1573229338081107970L,1555125913301643265L));

        String filePath = "C:\\Users\\wh\\Desktop\\logs\\",srcName="udp_log_2025年04月24日19时15分28秒.txt";
        Collection<String> logsData = FileUtils.readAllLines( new File(filePath+srcName));
        Map<String, List<String>> outputStreamMap = new HashMap<>();
        AtomicInteger index = new AtomicInteger(0);

        logsData.stream()
                // .filter(item->item.contains("[WLDH]"))
                .forEach(item->{
            String[] tiems =item.split("#");
            // String code = tiems[1].substring(6,14)+"_";
            String code = tiems[1].substring(0,6)+"_";
            try {
                List<String> fileOutputStream =  outputStreamMap.getOrDefault(code,new ArrayList<>());
                outputStreamMap.putIfAbsent(code,fileOutputStream);
                fileOutputStream.add(item);
                // log.info("handle seq =>> {}",index.getAndIncrement());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        BSatellite satellite = new BSatellite();
        satellite.setFrameParseConfig("{\"satelliteInfoBinRegex\":\"(?<week>.{16})(?<second>.{20})(?<millisecond>.{12})\",\"satelliteTimeBaseTime\":\"2017-01-01 08:00:00\"}");
        satellite.setFrameType(BSatellite.FrameTypeEnum.ALNES);

        outputStreamMap.forEach((key, value) -> {
            String fileName = filePath+key+srcName;
            log.info("{} =>> {}",fileName,value.size());
            // FileUtil.appendUtf8Lines(value, fileName);
            if("000209_".equals(key)){
                value.forEach(item->{
                    String[] tiems =item.split("#");
                    // String code = tiems[1].substring(6,14)+"_";
                    String data = tiems[1], code = data.substring(0,6),ch = data.substring(data.length()-4,data.length()-2)
                            ,live = data.substring(data.length()-2),
                    hexData = data.substring(64),
                    pkgFlag = hexData.substring(0,4);
                    if("00".equals(live)
                            && "5004".equals(pkgFlag)
                            // && "06".equals(ch)
                    ){
                        byte[] satelliteTimeBytes = ByteUtil.subByLength(HexUtil.hexToBytes(data.substring(64)), 4, 6); // 信息时间，4B~10B
                        Timestamp timestamp =   parseSatelliteTime(satellite,satelliteTimeBytes);
                        log.info("{} =>> {}#{} 包[{}] 渠道{},实时{}",code,tiems[0],timestamp,pkgFlag,ch,live);
                    }
                });
             }
        });


    }

    /**
     * 将信息时间hex转为星时
     *
     * @param satelliteTimeBytes 时间信息（hex）
     */
     public static Timestamp parseSatelliteTime(BSatellite satellite, byte[] satelliteTimeBytes) {
        BSatellite.ALNESFrameParseConfig parseConfig = satellite.getAlnesFrameParseConfig();
        LocalDateTime baseTime = parseConfig.getSatelliteTimeBaseTime();
        Matcher matcher = RegexUtil.getMatcher(parseConfig.getSatelliteInfoBinRegex(), ByteUtil.toBin(satelliteTimeBytes));
        matcher.find();
        Long week = HexUtil.binToLong(matcher.group("week"));
        Long second = HexUtil.binToLong(matcher.group("second"));
        Long millionSecond = HexUtil.binToLong(matcher.group("millisecond"));
        LocalDateTime satelliteTime = baseTime.plusWeeks(week)
                .plusSeconds(second)
                .plusNanos(millionSecond * 1000000);
        return DateUtil.toTimestamp(satelliteTime);
    }


}
