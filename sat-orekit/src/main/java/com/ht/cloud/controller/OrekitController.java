package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.comparator.CompareUtil;
import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.exceptions.InvalidEventException;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.geo.AreaVisibleDetail;
import com.ht.cloud.model.bo.geo.GeoJson;
import com.ht.cloud.model.bo.geo.Location;
import com.ht.cloud.model.bo.geo.StationVisibilityResult;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.BStation;
import com.ht.cloud.model.entity.BTle;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.utils.*;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * @program: sat_manager
 * @description: Orekit Controller
 * @author: JiachengLai
 * @create: 2020-06-28
 **/

@Slf4j
@RestController
@RequestMapping("/orekit")
public class OrekitController {

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private PropagateController propagateController;

    /**
     * 根据卫星id、地面站id数组、开始结束时间批量分析可见性
     *
     * @param stationsJson 地面站List Json
     * @param startTime    可见性分析开始时间
     * @param endTime      可见性分析结束时间
     * @param tleJson      两行数JSON
     * @return 可见性分析结果
     */
    @RequestMapping("/analyseStationVisibility")
    public CommonResponse<List<StationVisibilityResult>> analyseStationVisibility(
            @RequestParam("stations") String stationsJson,
            @RequestParam("startTime") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
            @RequestParam("endTime") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime,
            @RequestParam("tle") String tleJson,
            @RequestParam("satelliteId") Long satelliteId) {
        /* 获取卫星和地面站ID List */
        List<BStation> stationList = JacksonUtil.parseObject(stationsJson, new TypeReference<List<BStation>>() {
        });
        int stationNum = stationList.size();
        if (CollectionUtil.isEmpty(stationList)) {
            return CommonResponse.validateError("地面站分析目标不能为空！");
        }
        /* 转换TLE */
        BTle tle = JacksonUtil.parseObject(tleJson, BTle.class);
        if (ObjectUtil.isEmpty(tle)) {
            return CommonResponse.validateError("两行数不能为空！");
        }

        /* 地面站数据校验 */
        List<String> taskTypeCollection = new ArrayList<String>() {{
            add("测控");
            add("数传");
        }};
        for (BStation station : stationList) {
            String taskType = station.getTaskType();
            if (StrUtil.isBlank(taskType)) {
                return CommonResponse.error("存在任务类型为空的地面站分析目标！");
            }
            if (!taskTypeCollection.contains(taskType)) {
                return CommonResponse.error("存在任务类型不为 测控/数传 的地面站分析目标！");
            }
            Double minElevation = station.getMinElevation();
            if (minElevation == null) {
                return CommonResponse.error("存在最低仰角为空的地面站分析目标！");
            }
        }

        /* 北京时间转UTC */
        startTime = startTime.minusHours(8);
        endTime = endTime.minusHours(8);
        /* 进行站点批量可见性分析 */
        List<StationVisibilityResult> stationVisibilityResults = new ArrayList<>();
        final CountDownLatch latch = new CountDownLatch(stationNum);

        for (int i = 0; i < stationNum; i++) {
            int finalI = i;
            LocalDateTime finalStartTime = startTime;
            LocalDateTime finalEndTime = endTime;
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                BStation station = stationList.get(finalI);
                String taskType = station.getTaskType();

                /* 可见性分析 */
                List<StationVisibilityResult> planList = new StationVisibilityAnalysisUtil().analysisStation(tle, station, finalStartTime, finalEndTime);

                /* 去除因超出可见性分析时间，而缺少开始时间、结束时间的任务 */
                Iterator<StationVisibilityResult> planIterator = planList.iterator();
                while (planIterator.hasNext()) {
                    StationVisibilityResult next = planIterator.next();
                    if (next.getStartTime() == null || next.getEndTime() == null) {
                        planIterator.remove();
                    }
                    next.setTaskType(taskType);
                    next.setMinElevation(station.getMinElevation());
                    CommonResponse<Integer> response = propagateController.propagatePeriodNumber(satelliteId,next.getStartTime());
                    next.setPeriodNum(response.getInfo().toString());
                }
                stationVisibilityResults.addAll(planList);
                latch.countDown();
            });
        }
        try {
            latch.await();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        /* 站点可见性按分析结果按开始时间排序 */
        stationVisibilityResults.sort((v1, v2) -> CompareUtil.compare(v1.getStartTime(), v2.getStartTime()));
        return CommonResponse.success(stationVisibilityResults);
    }

    /**
     * 成像区域可见性分析
     */
    @PostMapping("/analyseAreaVisibility")
    public CommonResponse<?> analyseAreaVisibility(@RequestBody AnalyseConditions condition) {
        List<Long> satelliteIds = condition.getSatelliteIds();
        LocalDateTime scheduledStartTime = condition.getScheduledStartTime();
        LocalDateTime scheduledEndTime = condition.getScheduledEndTime();
        GeoJson target = condition.getTarget();
        Map<Long, BTle> satelliteIdTleMap = condition.getSatelliteIdTleMap();
        Map<Long, Double> satelliteIdYawAngleMap = condition.getSatelliteIdYawAngleMap();

        if (CollectionUtil.isEmpty(satelliteIds)) {
            return CommonResponse.error("传入的卫星id为空！");
        }

        if (ObjectUtil.isNull(scheduledStartTime) || ObjectUtil.isNull(scheduledEndTime)) {
            return CommonResponse.error("预计开始时间或预计结束时间为空！");
        }

        if (target.getFeatures().size() == 0) {
            return CommonResponse.error("成像可见性分析目标点为空！");
        }

        /* 北京时间转UTC */
        scheduledStartTime = scheduledStartTime.minusHours(8);
        scheduledEndTime = scheduledEndTime.minusHours(8);

        /* 卫星数据校验 */
        Map<Long, BSatellite> idSatelliteMap = this.satelliteService.list().stream().collect(Collectors.toMap(BSatellite::getId, e -> e));
        for (Long satelliteId : satelliteIds) {
            BSatellite satellite = idSatelliteMap.get(satelliteId);
            String satelliteCnName = satellite.getCnName();
            Double yawAngle = satelliteIdYawAngleMap.get(satelliteId);
            BTle tle = satelliteIdTleMap.get(satelliteId);
            if (ObjectUtil.isNull(yawAngle)) {
                return CommonResponse.error(String.format("%s卫星侧摆角为空！", satelliteCnName));
            }
            if (ObjectUtil.isNull(tle)) {
                return CommonResponse.error(String.format("%s卫星分析轨道为空！", satelliteCnName));
            }
            Double verticalAngle = satellite.getVerticalAngle();
            Double horizontalAngle = satellite.getHorizontalAngle();
            if (ObjectUtil.isNull(horizontalAngle) || ObjectUtil.isNull(verticalAngle)) {
                return CommonResponse.error(String.format("%s卫星视场横向角或视场纵向角为空！", satelliteCnName));
            }
        }

        /* 成像可见性分析 */
        CountDownLatch countDownLatch = new CountDownLatch(satelliteIds.size());
        Map<Long, List<AreaVisibleDetail>> satIdVisibleDetailsMap = new HashMap<>();
        final String[] errorMessage = {""};
        for (Long satelliteId : satelliteIds) {
            LocalDateTime finalScheduledStartTime = scheduledStartTime;
            LocalDateTime finalScheduledEndTime = scheduledEndTime;
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                try {
                    Double yawAngle = satelliteIdYawAngleMap.get(satelliteId);
                    BTle tle = satelliteIdTleMap.get(satelliteId);
                    BSatellite satellite = idSatelliteMap.get(satelliteId);
                    Double verticalAngle = satellite.getVerticalAngle();
                    Double horizontalAngle = satellite.getHorizontalAngle();
                    List<AreaVisibleDetail> visibleDetails = AreaVisibilityAnalysisUtil.analysis(yawAngle, verticalAngle, horizontalAngle, target, tle, finalScheduledStartTime, finalScheduledEndTime);
                    visibleDetails.stream().forEach(e -> e.setSatelliteId(satelliteId));
                    satIdVisibleDetailsMap.put(satelliteId, visibleDetails);
                } catch (InvalidEventException e) {
                    errorMessage[0] = e.getMessage();
                } catch (Exception e) {
                    e.printStackTrace();
                } finally {
                    countDownLatch.countDown();
                }
            });
        }

        try {
            countDownLatch.await();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        if (StrUtil.isNotEmpty(errorMessage[0])) {
            return CommonResponse.error(errorMessage[0]);
        }

        return CommonResponse.success(satIdVisibleDetailsMap);
    }

    /**
     * 成像区域可见性分析批量
     */
    @PostMapping("/analyseAreaVisibilityWidelyBatch")
    public CommonResponse<?> analyseAreaVisibilityWidelyBatch(@RequestBody List<AnalyseConditions> conditions) {
        int size = conditions.size();
        Map<String, Map<Long, List<AreaVisibleDetail>>> targetSatVisibleDetailMap = new HashMap<>();
        CountDownLatch countDownLatch = new CountDownLatch(size);
        final String[] errorMsg = {null};
        for (AnalyseConditions condition : conditions) {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                CommonResponse<?> response = analyseAreaVisibilityWidely(condition);
                if (response.isStatus()) {
                    targetSatVisibleDetailMap.put(condition.getKey(), (Map<Long, List<AreaVisibleDetail>>) response.getInfo());
                } else {
                    errorMsg[0] = response.getMsg();
                }
                countDownLatch.countDown();
            });
        }

        try {
            countDownLatch.await();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        if (StrUtil.isNotBlank(errorMsg[0])) {
            return CommonResponse.error(errorMsg[0]);
        }

        return CommonResponse.success(targetSatVisibleDetailMap);
    }

    /**
     * 成像区域可见性分析
     */
    @PostMapping("/analyseAreaVisibilityWidely")
    public CommonResponse<?> analyseAreaVisibilityWidely(@RequestBody AnalyseConditions condition) {
        TimeInterval timer = DateUtil.timer();
        List<Long> satelliteIds = condition.getSatelliteIds();
        GeoJson target = condition.getTarget();
        Map<Long, BTle> satelliteIdTleMap = condition.getSatelliteIdTleMap();
        LocalDateTime scheduledStartTime = condition.getScheduledStartTime();
        LocalDateTime scheduledEndTime = condition.getScheduledEndTime();

        /* 入参校验 */
        if (CollectionUtil.isEmpty(satelliteIds)) {
            return CommonResponse.error("传入的卫星id为空！");
        }
        if (ObjectUtil.isNull(scheduledStartTime) || ObjectUtil.isNull(scheduledEndTime)) {
            return CommonResponse.error("预计开始时间或预计结束时间为空！");
        }
        if (CollectionUtil.isEmpty(target.getFeatures())) {
            return CommonResponse.error("成像可见性分析目标点为空！");
        }

        /* 卫星数据库成像配置与轨道校验 */
        Map<Long, BSatellite> idBSatelliteMap = this.satelliteService
                .lambdaQuery()
                .in(BSatellite::getId, satelliteIds)
                .list()
                .stream()
                .collect(Collectors.toMap(BSatellite::getId, e -> e));
        for (Long id : idBSatelliteMap.keySet()) {
            BSatellite satellite = idBSatelliteMap.get(id);
            Double horizontalAngle = satellite.getHorizontalAngle();
            Double verticalAngle = satellite.getVerticalAngle();
            Double maxYawAngle = satellite.getMaxYawAngle();
            if (ObjectUtil.isNull(horizontalAngle)) {
                return CommonResponse.error(String.format("%s卫星未配置视场纵向角度", satellite.getCnName()));
            }
            if (ObjectUtil.isNull(verticalAngle)) {
                return CommonResponse.error(String.format("%s卫星未配置视场横向角度", satellite.getCnName()));
            }
            if (ObjectUtil.isNull(maxYawAngle)) {
                return CommonResponse.error(String.format("%s卫星未配置视场最大侧摆角", satellite.getCnName()));
            }
            BTle tle = satelliteIdTleMap.get(id);
            if (ObjectUtil.isNull(tle)) {
                return CommonResponse.error(String.format("%s卫星可见性分析轨道为空！", satellite.getCnName()));
            }
        }

        /* 北京时间转UTC */
        scheduledStartTime = scheduledStartTime.minusHours(8);
        scheduledEndTime = scheduledEndTime.minusHours(8);

        /* 成像可见性分析 */
        CountDownLatch countDownLatch = new CountDownLatch(satelliteIds.size());
        Map<Long, List<AreaVisibleDetail>> satIdVisibleDetailsMap = new HashMap<>();
        final String[] errorMessage = {""};
        for (Long satelliteId : satelliteIds) {
            LocalDateTime finalScheduledStartTime = scheduledStartTime;
            LocalDateTime finalScheduledEndTime = scheduledEndTime;
            ExecutorService fixedThreadPool = Executors.newFixedThreadPool(30);
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                BTle tle = satelliteIdTleMap.get(satelliteId);
                BSatellite satellite = idBSatelliteMap.get(satelliteId);

                List<AreaVisibleDetail> visibleDetails = Collections.synchronizedList(new ArrayList<>());
                List<LocalDateTime[]> splitByInterval = DateUtil.splitByHour(finalScheduledStartTime, finalScheduledEndTime, 12);
                CountDownLatch dayCountDownLatch = new CountDownLatch(splitByInterval.size());

                for (int splitIndex = 0; splitIndex < splitByInterval.size(); splitIndex++) {
                    int finalSplitIndex = splitIndex;
                    fixedThreadPool.execute(() -> {
                        try {
                            visibleDetails.addAll(AreaVisibilityAnalysisUtil.smartAnalysisWidely(
                                    satellite.getMaxYawAngle(),
                                    satellite.getVerticalAngle(),
                                    satellite.getHorizontalAngle(),
                                    target,
                                    tle,
                                    splitByInterval.get(finalSplitIndex)[0].minusMinutes(10),
                                    splitByInterval.get(finalSplitIndex)[1].plusMinutes(10)));
                        } catch (Exception e) {
                            errorMessage[0] = e.getMessage();
                        }
                        dayCountDownLatch.countDown();
                    });
                }
                try {
                    dayCountDownLatch.await();
                } catch (InterruptedException e) {
                    errorMessage[0] = e.getMessage();
                }

                /* 根据预计开始时间排序，并设置其卫星id */
                try {
                    for (AreaVisibleDetail visibleDetail : visibleDetails) {
                        if (visibleDetail.getStartTime() == null) {
                            System.out.println(visibleDetail);
                        }
                    }
                    List<AreaVisibleDetail> sortedVisibleDetails = visibleDetails.stream()
                            .sorted(Comparator.comparing(AreaVisibleDetail::getStartTime))
                            .collect(Collectors.toList());
                    sortedVisibleDetails.forEach(e -> e.setSatelliteId(satelliteId));

                    satIdVisibleDetailsMap.put(satelliteId, sortedVisibleDetails);
                    countDownLatch.countDown();
                } catch (Exception e) {
                    e.printStackTrace();
                    errorMessage[0] = e.getMessage();
                }
            });
        }

        try {
            countDownLatch.await();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        log.info("粗分析结束，耗时{}", timer.intervalMs());
        if (StrUtil.isNotEmpty(errorMessage[0])) {
            return CommonResponse.error(errorMessage[0]);
        }

        return CommonResponse.success(satIdVisibleDetailsMap);
    }

    /**
     * 获取某时间段内卫星视场轨迹
     */
    @PostMapping("/analyseFovTrack")
    public CommonResponse<?> analyseFovTrack(@RequestBody AnalyseConditions condition) {
        List<Long> satelliteIds = condition.getSatelliteIds();
        LocalDateTime scheduledStartTime = condition.getScheduledStartTime();
        LocalDateTime scheduledEndTime = condition.getScheduledEndTime();
        GeoJson target = condition.getTarget();
        Map<Long, BTle> satelliteIdTleMap = condition.getSatelliteIdTleMap();
        Map<Long, Double> satelliteIdYawAngleMap = condition.getSatelliteIdYawAngleMap();

        if (CollectionUtil.isEmpty(satelliteIds)) {
            return CommonResponse.error("传入的卫星id为空！");
        }

        if (ObjectUtil.isNull(scheduledStartTime) || ObjectUtil.isNull(scheduledEndTime)) {
            return CommonResponse.error("预计开始时间或预计结束时间为空！");
        }

        Integer intervalSecond = condition.getIntervalSecond();
        if (ObjectUtil.isNull(intervalSecond)) {
            return CommonResponse.error("分析间隔时间为空！");
        }

        /* 北京时间转UTC */
        scheduledStartTime = scheduledStartTime.minusHours(8);
        scheduledEndTime = scheduledEndTime.minusHours(8);

        /* 卫星数据校验 */
        Map<Long, BSatellite> idSatelliteMap = this.satelliteService.list().stream().collect(Collectors.toMap(BSatellite::getId, e -> e));
        for (Long satelliteId : satelliteIds) {
            BSatellite satellite = idSatelliteMap.get(satelliteId);
            String satelliteCnName = satellite.getCnName();
            Double yawAngle = satelliteIdYawAngleMap.get(satelliteId);
            BTle tle = satelliteIdTleMap.get(satelliteId);
            if (ObjectUtil.isNull(yawAngle)) {
                return CommonResponse.error(String.format("%s卫星侧摆角为空！", satelliteCnName));
            }
            if (ObjectUtil.isNull(tle)) {
                return CommonResponse.error(String.format("%s卫星分析轨道为空！", satelliteCnName));
            }
            Double verticalAngle = satellite.getVerticalAngle();
            Double horizontalAngle = satellite.getHorizontalAngle();
            if (ObjectUtil.isNull(horizontalAngle) || ObjectUtil.isNull(verticalAngle)) {
                return CommonResponse.error(String.format("%s卫星视场横向角或视场纵向角为空！", satelliteCnName));
            }
        }

        /* 卫星可见轨迹分析 */
        CountDownLatch countDownLatch = new CountDownLatch(satelliteIds.size());
        Map<Long, GeoJson> satIdVisibleDetailsMap = new HashMap<>();
        final String[] errorMessage = {""};
        for (Long satelliteId : satelliteIds) {
            LocalDateTime finalScheduledStartTime = scheduledStartTime;
            LocalDateTime finalScheduledEndTime = scheduledEndTime;
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                try {
                    Double yawAngle = satelliteIdYawAngleMap.get(satelliteId);
                    BTle tle = satelliteIdTleMap.get(satelliteId);
                    BSatellite satellite = idSatelliteMap.get(satelliteId);
                    Double verticalAngle = satellite.getVerticalAngle();
                    Double horizontalAngle = satellite.getHorizontalAngle();

                    List<double[][]> analysis = VisibleAreaAnalysisUtil.analysis(yawAngle, verticalAngle, horizontalAngle, tle, finalScheduledStartTime, finalScheduledEndTime, intervalSecond);
                    satIdVisibleDetailsMap.put(satelliteId, GeoJson.constructGeoJson(1, AreaUtil.concat(analysis)));
                } catch (Exception e) {
                    e.printStackTrace();
                } finally {
                    countDownLatch.countDown();
                }
            });
        }

        try {
            countDownLatch.await();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        if (StrUtil.isNotEmpty(errorMessage[0])) {
            return CommonResponse.error(errorMessage[0]);
        }

        return CommonResponse.success(satIdVisibleDetailsMap);
    }

    /**
     * 分析卫星对目标区域的可见侧摆角范围
     */
    @PostMapping("/analysisLateralSwingAngleRange")
    public CommonResponse<?> analysisLateralSwingAngleRange(@RequestBody AnalyseCondition condition) {
        Long satelliteId = condition.getSatelliteId();
        double[][] coordinate = condition.getTarget().getFeatures().get(0).getGeometry().getCoordinates()[0];
        BSatellite satellite = this.satelliteService.getById(satelliteId);

        /* 生成targetLocation */
        List<Location> targetLocations = Arrays
                .stream(coordinate)
                .map(position -> new Location(position[0], position[1]))
                .collect(Collectors.toList());
        targetLocations.remove(targetLocations.size() - 1);

        /* 北京时间转UTC */
        LocalDateTime scheduledStartTime = condition.getScheduledStartTime().minusHours(8).minusMinutes(5);
        LocalDateTime scheduledEndTime = condition.getScheduledEndTime().minusHours(8).plusMinutes(5);

        List<Integer> visibleYawAngles = Collections.synchronizedList(new ArrayList<>());
        ExecutorService fixedThreadPool = Executors.newFixedThreadPool(25);
        CountDownLatch countDownLatch = new CountDownLatch(100);
        for (int yawAngle = -50; yawAngle <= 50; yawAngle++) {
            int finalYawAngle = yawAngle;
            fixedThreadPool.execute(() -> {
                try {
                    BTle tle = condition.getTle();
                    Double verticalAngle = satellite.getVerticalAngle();
                    Double horizontalAngle = satellite.getHorizontalAngle();

                    /* 分析各侧摆角的卫星视场轨迹 */
                    List<double[][]> analysis = VisibleAreaAnalysisUtil.analysis(
                            (double) finalYawAngle,
                            verticalAngle,
                            horizontalAngle,
                            tle,
                            scheduledStartTime,
                            scheduledEndTime,
                            5);
                    double[][] visibleArea = AreaUtil.concat(analysis);

                    /* 转LocationList */
                    List<Location> visibleAreaLocations = Arrays
                            .stream(visibleArea)
                            .map(position -> new Location(position[0], position[1]))
                            .collect(Collectors.toList());
                    visibleAreaLocations.remove(visibleAreaLocations.size() - 1);

                    /* 计算是否存在重合 */
                    boolean isCoincide = AreaUtil.isCoincide(targetLocations, visibleAreaLocations);
                    if (isCoincide) {
                        // System.out.println(condition.getTarget().getGeoJson());
                        // System.out.println(GeoJson.constructGeoJson(1, visibleArea).getGeoJson());
                        // System.out.println(String.format("侧摆角%s可见！", yawAngle));
                        visibleYawAngles.add(finalYawAngle);
                    }
                } finally {
                    countDownLatch.countDown();
                }
            });
        }

        try {
            countDownLatch.await();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        List<Integer> sortedVisibleYawAngles = visibleYawAngles.stream()
                .sorted(Comparator.comparing(e -> e))
                .collect(Collectors.toList());
        return CommonResponse.success(ArrayUtil.getContinuousRange(sortedVisibleYawAngles.toArray(new Integer[sortedVisibleYawAngles.size()])));
    }

    @Data
    public static class AnalyseCondition {

        /**
         * 前端target对应的唯一id
         */
        private String key;

        private Long satelliteId;

        private BTle tle;

        private Double yawAngle;

        private GeoJson target;

        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
        private LocalDateTime scheduledStartTime;

        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
        private LocalDateTime scheduledEndTime;

        /**
         * 每次分析的间隔时长
         */
        private Integer intervalSecond;

    }


    @Data
    public static class AnalyseConditions {

        /**
         * 前端target对应的唯一id
         */
        private String key;

        private List<Long> satelliteIds;

        private Map<Long, BTle> satelliteIdTleMap;

        private Map<Long, Double> satelliteIdYawAngleMap;

        private GeoJson target;

        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
        private LocalDateTime scheduledStartTime;

        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
        private LocalDateTime scheduledEndTime;

        /**
         * 每次分析的间隔时长
         */
        private Integer intervalSecond;

    }
}
