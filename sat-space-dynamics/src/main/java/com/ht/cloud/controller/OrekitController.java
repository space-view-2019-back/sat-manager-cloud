package com.ht.cloud.controller;

import cn.hutool.core.comparator.CompareUtil;
import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.cache.CacheManager;
import com.ht.cloud.exceptions.InvalidEventException;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.geo.AreaVisibleDetail;
import com.ht.cloud.model.bo.geo.GeoJson;
import com.ht.cloud.model.bo.geo.Location;
import com.ht.cloud.model.bo.geo.StationVisibilityResult;
import com.ht.cloud.model.dto.ImagingAnalysisConditionDTO;
import com.ht.cloud.model.dto.StationVisibilityAnalysisDTO;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.BStation;
import com.ht.cloud.model.entity.BTle;
import com.ht.cloud.utils.*;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.text.MessageFormat;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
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
    private PropagateController propagateController;

    /**
     * 根据卫星id、地面站数组、开始/结束时间批量分析可见性
     *
     * @param analysisDTO 可见性分析条件，包含卫星id、地面站数组、开始/结束时间等
     * @return 可见性分析结果
     */
    @RequestMapping("/analyseStationVisibility")
    public CommonResponse<List<StationVisibilityResult>> analyseStationVisibility(@RequestBody StationVisibilityAnalysisDTO analysisDTO) {
        /* 地面站校验 */
        List<BStation> stations = analysisDTO.getStations();
        if (stations.isEmpty()) {
            return CommonResponse.validateError("地面站分析目标不能为空！");
        }
        List<String> taskTypeCollection = new ArrayList<>() {{
            add("测控");
            add("数传");
        }};
        for (BStation station : stations) {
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

        /* 获取合适的两行数 */
        Long satelliteId = analysisDTO.getSatelliteId();
        LocalDateTime startTime = analysisDTO.getStartTime();
        LocalDateTime endTime = analysisDTO.getEndTime();
        LocalDateTime middleTime = DateUtil.getMiddleTime(startTime, endTime);
        BTle closestTle = CacheManager.getClosestTle(satelliteId, middleTime);
        if (closestTle == null) {
            return CommonResponse.error(MessageFormat.format("卫星{0}找不到合适的两行", satelliteId));
        }

        /* 进行站点批量可见性分析 */
        int stationNum = stations.size();
        final CountDownLatch latch = new CountDownLatch(stationNum);
        List<StationVisibilityResult> stationVisibilityResults = new ArrayList<>();

        for (int i = 0; i < stationNum; i++) {
            int finalI = i;
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                BStation station = stations.get(finalI);
                String taskType = station.getTaskType();

                /* 可见性分析 */
                List<StationVisibilityResult> planList = new StationVisibilityAnalysisUtil().analysisStation(closestTle, station, startTime, endTime);

                /* 去除因超出可见性分析时间，而缺少开始时间、结束时间的任务 */
                Iterator<StationVisibilityResult> planIterator = planList.iterator();
                while (planIterator.hasNext()) {
                    StationVisibilityResult next = planIterator.next();
                    if (next.getStartTime() == null || next.getEndTime() == null) {
                        planIterator.remove();
                    }
                    next.setTaskType(taskType);
                    next.setMinElevation(station.getMinElevation());
                    CommonResponse<Integer> response = propagateController.propagatePeriodNumber(satelliteId, next.getStartTime());
                    next.setPeriodNum(response.getInfo().toString());
                }
                stationVisibilityResults.addAll(planList);
                latch.countDown();
            });
        }
        ThreadUtil.safeAwait(latch, 60, TimeUnit.SECONDS);

        /* 站点可见性按分析结果按开始时间排序 */
        stationVisibilityResults.sort((v1, v2) -> CompareUtil.compare(v1.getStartTime(), v2.getStartTime()));
        return CommonResponse.success(stationVisibilityResults);
    }

    /**
     * 成像区域可见性分析
     */
    @PostMapping("/analyseAreaVisibility")
    public CommonResponse<?> analyseAreaVisibility(@Valid @RequestBody ImagingAnalysisConditionDTO condition) {
        /* 卫星数据校验 */
        Long satelliteId = condition.getSatelliteId();
        BSatellite satellite = CacheManager.getSatellite(satelliteId);
        String satelliteCnName = satellite.getCnName();
        BSatellite.FovConfig fovConfig = satellite.getFovConfig();
        if (ObjectUtil.isNull(fovConfig)) {
            return CommonResponse.error(String.format("[%s]相机视场配置为空！", satelliteCnName));
        }

        /* 成像可见性分析 */
        Map<Long, List<AreaVisibleDetail>> satIdVisibleDetailsMap = new HashMap<>();
        try {
            LocalDateTime scheduledStartTime = condition.getScheduledStartTime();
            LocalDateTime scheduledEndTime = condition.getScheduledEndTime();
            LocalDateTime middleTime = DateUtil.getMiddleTime(scheduledStartTime, scheduledEndTime);
            BTle closestTle = CacheManager.getClosestTle(satelliteId, middleTime);
            if (closestTle == null) {
                throw new RuntimeException(MessageFormat.format("卫星{0}在时间点{1}找不到最近两行！", satelliteId, DateUtil.formatByDefault(middleTime)));
            }
            Double yawAngle = condition.getYawAngle();
            List<AreaVisibleDetail> visibleDetails = AreaVisibilityAnalysisUtil.analysis(
                    yawAngle, fovConfig.getVerticalHalfAngle(), fovConfig.getHorizontalHalfAngle(),
                    condition.getTarget(), closestTle,
                    scheduledStartTime, scheduledEndTime);
            visibleDetails.forEach(e -> e.setSatelliteId(satelliteId));
            satIdVisibleDetailsMap.put(satelliteId, visibleDetails);
        } catch (InvalidEventException e) {
            return CommonResponse.error(e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
        }
        return CommonResponse.success(satIdVisibleDetailsMap);
    }

    /**
     * 成像区域可见性分析批量
     */
    @PostMapping("/analyseAreaVisibilityWidelyBatch")
    public CommonResponse<?> analyseAreaVisibilityWidelyBatch(@Valid @RequestBody List<ImagingAnalysisConditionDTO> conditions) {
        int size = conditions.size();
        Map<String, List<AreaVisibleDetail>> targetVisibleDetailMap = new HashMap<>();
        CountDownLatch countDownLatch = new CountDownLatch(size);
        final String[] errorMsg = {null};
        for (ImagingAnalysisConditionDTO condition : conditions) {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                try {
                    List<AreaVisibleDetail> areaVisibleDetails = analyseAreaVisibilityWidely(condition);
                    targetVisibleDetailMap.put(condition.getKey(), areaVisibleDetails);
                } catch (Exception e) {
                    e.printStackTrace();
                    errorMsg[0] = MessageFormat.format("{0}分析失败，原因为：{1}", JacksonUtil.toJsonString(condition), e.getMessage());
                } finally {
                    countDownLatch.countDown();
                }
            });
        }

        ThreadUtil.safeAwait(countDownLatch, 60, TimeUnit.SECONDS);
        if (StrUtil.isNotBlank(errorMsg[0])) {
            return CommonResponse.error(errorMsg[0]);
        }
        return CommonResponse.success(targetVisibleDetailMap);
    }

    /**
     * 成像区域可见性分析
     */
    public List<AreaVisibleDetail> analyseAreaVisibilityWidely(@Valid @RequestBody ImagingAnalysisConditionDTO condition) {
        TimeInterval timer = DateUtil.timer();
        GeoJson target = condition.getTarget();
        LocalDateTime scheduledStartTime = condition.getScheduledStartTime().minusMinutes(10);
        LocalDateTime scheduledEndTime = condition.getScheduledEndTime().plusMinutes(10);

        /* 卫星数据库成像配置与轨道校验 */
        Long satelliteId = condition.getSatelliteId();
        BSatellite satellite = CacheManager.getSatellite(satelliteId);
        BSatellite.FovConfig fovConfig = satellite.getFovConfig();
        if (ObjectUtil.isNull(fovConfig)) {
            throw new RuntimeException(String.format("[%s]相机视场配置为空！", satellite.getCnName()));
        }

        /* 成像可见性分析 */
        List<AreaVisibleDetail> visibleDetails = new ArrayList<>();
        try {
            LocalDateTime middleTime = DateUtil.getMiddleTime(scheduledStartTime, scheduledEndTime);
            BTle closestTle = CacheManager.getClosestTle(satelliteId, middleTime);
            if (closestTle == null) {
                throw new RuntimeException(MessageFormat.format("卫星{0}在时间点{1}找不到最近两行！", satelliteId, DateUtil.formatByDefault(middleTime)));
            }

            visibleDetails.addAll(AreaVisibilityAnalysisUtil.smartAnalysisWidely(
                    fovConfig.getMaxYawAngle(),
                    fovConfig.getVerticalHalfAngle(),
                    fovConfig.getHorizontalHalfAngle(),
                    target,
                    closestTle,
                    scheduledStartTime,
                    scheduledEndTime));
        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException(String.format("成像任务规划失败，原因为：%s", e.getMessage()));
        }
        log.info("粗分析结束，耗时{}", timer.intervalMs());
        return visibleDetails;
    }

    /**
     * 获取某时间段内卫星视场轨迹
     */
    @PostMapping("/analyseFovTrack")
    public CommonResponse<?> analyseFovTrack(@RequestBody ImagingAnalysisConditionDTO condition) {
        /* 卫星数据校验 */
        Long satelliteId = condition.getSatelliteId();
        BSatellite satellite = CacheManager.getSatellite(satelliteId);
        String satelliteCnName = satellite.getCnName();
        BSatellite.FovConfig fovConfig = satellite.getFovConfig();
        if (ObjectUtil.isNull(fovConfig)) {
            return CommonResponse.error(String.format("[%s]相机视场配置为空！", satelliteCnName));
        }

        /* 卫星可见轨迹分析 */
        LocalDateTime scheduledStartTime = condition.getScheduledStartTime();
        LocalDateTime scheduledEndTime = condition.getScheduledEndTime();
        LocalDateTime middleTime = DateUtil.getMiddleTime(scheduledStartTime, scheduledEndTime);
        BTle closestTle = CacheManager.getClosestTle(satelliteId, middleTime);
        if (closestTle == null) {
            throw new RuntimeException(MessageFormat.format("卫星{0}在时间点{1}找不到最近两行！", satelliteId, DateUtil.formatByDefault(middleTime)));
        }
        try {
            List<double[][]> analysis = VisibleAreaAnalysisUtil.analysis(
                    condition.getYawAngle(),
                    fovConfig.getVerticalHalfAngle(), fovConfig.getHorizontalHalfAngle(),
                    closestTle, scheduledStartTime, scheduledEndTime,
                    5);
            return CommonResponse.success(GeoJson.constructGeoJson(1, AreaUtil.concat(analysis)));
        } catch (Exception e) {
            e.printStackTrace();
            return CommonResponse.error("卫星视场获取失败，原因为：" + e.getMessage());
        }
    }

    /**
     * 分析卫星对目标区域的可见侧摆角范围
     */
    @PostMapping("/analysisLateralSwingAngleRange")
    public CommonResponse<?> analysisLateralSwingAngleRange(@Valid @RequestBody ImagingAnalysisConditionDTO condition) {
        Long satelliteId = condition.getSatelliteId();
        BSatellite satellite = CacheManager.getSatellite(satelliteId);
        BSatellite.FovConfig fovConfig = satellite.getFovConfig();
        if (ObjectUtil.isNull(fovConfig)) {
            return CommonResponse.error(String.format("[%s]相机视场配置为空！", satellite.getCnName()));
        }

        double[][] coordinate = condition.getTarget().getFeatures().get(0).getGeometry().getCoordinates()[0];

        /* 生成targetLocation */
        List<Location> targetLocations = Arrays
                .stream(coordinate)
                .map(position -> new Location(position[0], position[1]))
                .collect(Collectors.toList());
        targetLocations.remove(targetLocations.size() - 1);

        /* 时间扩充范围 */
        LocalDateTime scheduledStartTime = condition.getScheduledStartTime().minusMinutes(5);
        LocalDateTime scheduledEndTime = condition.getScheduledEndTime().plusMinutes(5);

        Double verticalHalfAngle = fovConfig.getVerticalHalfAngle();
        Double horizontalHalfAngle = fovConfig.getHorizontalHalfAngle();
        List<Integer> visibleYawAngles = Collections.synchronizedList(new ArrayList<>(100));
        ExecutorService fixedThreadPool = Executors.newFixedThreadPool(25);
        CountDownLatch countDownLatch = new CountDownLatch(100);
        for (int yawAngle = -50; yawAngle <= 50; yawAngle++) {
            int finalYawAngle = yawAngle;
            fixedThreadPool.execute(() -> {
                try {
                    LocalDateTime middleTime = DateUtil.getMiddleTime(scheduledStartTime, scheduledEndTime);
                    BTle closestTle = CacheManager.getClosestTle(satelliteId, middleTime);
                    if (closestTle == null) {
                        throw new RuntimeException(MessageFormat.format("卫星{0}在时间点{1}找不到最近两行！", satelliteId, DateUtil.formatByDefault(middleTime)));
                    }

                    /* 分析各侧摆角的卫星视场轨迹 */
                    List<double[][]> analysis = VisibleAreaAnalysisUtil.analysis(
                            (double) finalYawAngle, verticalHalfAngle, horizontalHalfAngle,
                            closestTle, scheduledStartTime, scheduledEndTime,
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
                .toList();
        return CommonResponse.success(ArrayUtil.getContinuousRange(sortedVisibleYawAngles.toArray(new Integer[0])));
    }
}
