package com.ht.cloud.utils;

import cn.hutool.core.date.TimeInterval;
import com.ht.cloud.bo.AreaVisibleDetail;
import com.ht.cloud.bo.GeoJson;
import com.ht.cloud.bo.GeoJsonFeature;
import com.ht.cloud.entity.BTle;
import com.ht.cloud.exceptions.InvalidEventException;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import lombok.extern.slf4j.Slf4j;
import org.hipparchus.geometry.euclidean.threed.RotationOrder;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.hipparchus.geometry.partitioning.Region;
import org.hipparchus.geometry.partitioning.RegionFactory;
import org.hipparchus.geometry.spherical.twod.S2Point;
import org.hipparchus.geometry.spherical.twod.Sphere2D;
import org.hipparchus.geometry.spherical.twod.SphericalPolygonsSet;
import org.hipparchus.util.FastMath;
import org.orekit.attitudes.LofOffset;
import org.orekit.bodies.GeodeticPoint;
import org.orekit.bodies.OneAxisEllipsoid;
import org.orekit.frames.FramesFactory;
import org.orekit.frames.LOFType;
import org.orekit.frames.Transform;
import org.orekit.geometry.fov.DoubleDihedraFieldOfView;
import org.orekit.geometry.fov.FieldOfView;
import org.orekit.orbits.Orbit;
import org.orekit.propagation.Propagator;
import org.orekit.propagation.SpacecraftState;
import org.orekit.propagation.analytical.EcksteinHechlerPropagator;
import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.propagation.events.AbstractDetector;
import org.orekit.propagation.events.EventsLogger;
import org.orekit.propagation.events.FootprintOverlapDetector;
import org.orekit.propagation.events.handlers.ContinueOnEvent;
import org.orekit.time.AbsoluteDate;
import org.orekit.utils.Constants;
import org.orekit.utils.IERSConventions;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description: 成像区域可见性分析工具类
 * @author: JiachengLai
 * @create: 2021-09-14
 **/

@Slf4j
public class AreaVisibilityAnalysisUtil {
    /**
     * 区域目标分析（粗分析）
     *
     * @param target    成像目标的GeoJson
     * @param bTle      两行数
     * @param startTime 预计开始时间
     * @param endTime   预计结束时间
     */
    public static List<AreaVisibleDetail> smartAnalysis(Double yawAngle
            , Double verticalAngle, Double horizontalAngle, GeoJson target, BTle bTle
            , LocalDateTime startTime, LocalDateTime endTime) throws InvalidEventException {
        List<AreaVisibleDetail> roughDetails = roughAnalysis(target, bTle, startTime, endTime);
        List<AreaVisibleDetail> results = new ArrayList<>();
        CountDownLatch countDownLatch = new CountDownLatch(roughDetails.size());
        roughDetails.forEach(roughDetail -> {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                LocalDateTime roughStartTime = roughDetail.getStartTime().minusHours(8).minusMinutes(10);
                LocalDateTime roughEndTime = roughDetail.getEndTime().minusHours(8).plusMinutes(10);
                List<AreaVisibleDetail> analysis = new ArrayList<>();
                try {
                    analysis = analysis(yawAngle, verticalAngle, horizontalAngle, target, bTle, roughStartTime, roughEndTime);
                } catch (InvalidEventException e) {
                    log.error("", e);
                }
                results.addAll(analysis);
                countDownLatch.countDown();
            });
        });

        try {
            countDownLatch.await();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        return results.stream().sorted(Comparator.comparing(AreaVisibleDetail::getStartTime)).collect(Collectors.toList());
    }

    /**
     * 区域目标分析（粗分析）
     *
     * @param target    成像目标的GeoJson
     * @param bTle      两行数
     * @param startTime 预计开始时间
     * @param endTime   预计结束时间
     */
    public static List<AreaVisibleDetail> smartAnalysisWidely(Double yawAngle
            , Double verticalAngle, Double horizontalAngle, GeoJson target, BTle bTle
            , LocalDateTime startTime, LocalDateTime endTime) throws InvalidEventException {
        List<AreaVisibleDetail> roughDetails = roughAnalysis(target, bTle, startTime, endTime);
        List<AreaVisibleDetail> results = new ArrayList<>();
        CountDownLatch countDownLatch = new CountDownLatch(roughDetails.size());
        verticalAngle = verticalAngle + yawAngle * 2;
        Double finalVerticalAngle = verticalAngle;
        roughDetails.forEach(roughDetail -> {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                LocalDateTime roughStartTime = roughDetail.getStartTime().minusHours(8).minusMinutes(10);
                LocalDateTime roughEndTime = roughDetail.getEndTime().minusHours(8).plusMinutes(10);
                List<AreaVisibleDetail> analysis = new ArrayList<>();
                try {
                    analysis = analysis(0.0, finalVerticalAngle, horizontalAngle, target, bTle, roughStartTime, roughEndTime);
                } catch (InvalidEventException e) {
                    log.error("", e);
                }
                results.addAll(analysis);
                countDownLatch.countDown();
            });
        });

        try {
            countDownLatch.await();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        return results.stream().sorted(Comparator.comparing(AreaVisibleDetail::getStartTime)).collect(Collectors.toList());
    }


    /**
     * 区域目标分析（粗分析）
     *
     * @param target    成像目标的GeoJson
     * @param bTle      两行数
     * @param startTime 预计开始时间
     * @param endTime   预计结束时间
     */
    public static List<AreaVisibleDetail> roughAnalysis(GeoJson target, BTle bTle
            , LocalDateTime startTime, LocalDateTime endTime) throws InvalidEventException {
        TimeInterval timer = DateUtil.timer();
        if (target.getFeatures().size() == 0) {
            throw new RuntimeException("成像目标点为空！");
        }

        TLE tle = new TLE(bTle.getTleLine1(), bTle.getTleLine2());
        TLEPropagator tlePropagator = TLEPropagator.selectExtrapolator(tle);
        Orbit initialOrbit = tlePropagator.propagate(OrekitUtil.getAbsoluteDate(startTime)).getOrbit();

        Propagator propagator = new EcksteinHechlerPropagator(initialOrbit,
                Constants.EIGEN5C_EARTH_EQUATORIAL_RADIUS,
                Constants.EIGEN5C_EARTH_MU,
                Constants.EIGEN5C_EARTH_C20,
                Constants.EIGEN5C_EARTH_C30,
                Constants.EIGEN5C_EARTH_C40,
                Constants.EIGEN5C_EARTH_C50,
                Constants.EIGEN5C_EARTH_C60);

        OneAxisEllipsoid earth = new OneAxisEllipsoid(Constants.WGS84_EARTH_EQUATORIAL_RADIUS,
                Constants.WGS84_EARTH_FLATTENING,
                FramesFactory.getITRF(IERSConventions.IERS_2010, true));

        /* 姿态与侧摆角设置 */
        propagator.setAttitudeProvider(new LofOffset(initialOrbit.getFrame(),
                LOFType.VVLH,
                RotationOrder.XYZ,
                FastMath.toRadians(0), // 飞行方向偏转，侧摆角
                0.0,
                0.0));

        /* 设置可见性分析目标点 */
        final SphericalPolygonsSet polygonsSet = buildTarget(target.getFeatures());

        /* 设定成像视场 */
        FieldOfView fov = new DoubleDihedraFieldOfView(Vector3D.PLUS_K,
                Vector3D.PLUS_I, FastMath.toRadians(90 / 2.0),
                Vector3D.PLUS_J, FastMath.toRadians(90 / 2.0),
                0.0);

        final FootprintOverlapDetector detector = new FootprintOverlapDetector(fov, earth, polygonsSet, 90 / 2.0 * 7300.0)
                .withMaxCheck(10)
                .withThreshold(1)
                // .withMaxIter(AbstractDetector.DEFAULT_MAX_ITER)
                .withHandler(new ContinueOnEvent<>());

        /* 从初始日期推演到最终日期 */
        final EventsLogger logger = new EventsLogger();
        propagator.addEventDetector(logger.monitorDetector(detector));
        propagator.propagate(OrekitUtil.getAbsoluteDate(startTime), OrekitUtil.getAbsoluteDate(endTime));

        /* 获取目标点的可见性详情 */
        List<EventsLogger.LoggedEvent> events = logger.getLoggedEvents();
        /* 对Events进行校验 */
        boolean isPassing = false;
        Iterator<EventsLogger.LoggedEvent> iterator = events.iterator();
        while (iterator.hasNext()) {
            EventsLogger.LoggedEvent current = iterator.next();
            if (!isPassing && !current.isIncreasing()) {
                isPassing = true;
                continue;
            }
            if (isPassing && current.isIncreasing()) {
                isPassing = false;
                continue;
            }
            /* 无进入成像目标区域事件，但却有出成像目标区域事件 */
            if (!isPassing && current.isIncreasing()) {
                /* 移除当前的event */
                // iterator.remove();
                throw new InvalidEventException("预计开始时间在成像目标可见范围内，建议预计开始时间向前推移30分钟，再进行分析！");
            }
            /*  无出成像目标区域事件，但却有进入成像目标区域事件  */
            if (isPassing && !current.isIncreasing()) {
                /* 移除当前的event */
                // iterator.remove();
                throw new InvalidEventException("预计结束时间在成像目标可见范围内，建议预计结束时间向后推移30分钟，再进行分析！");
            }
        }
        /* 对Event进行处理 */
        log.info("粗分析结束，耗时{}", timer.intervalMs());
        return getFootPrintsDetail(fov, earth, events, false);
    }

    /**
     * @param yawAngle        侧摆角
     * @param verticalAngle   视场横向角度
     * @param horizontalAngle 视场纵向角度
     * @param target          成像目标的GeoJson
     * @param bTle            两行数
     * @param startTime       预计开始时间
     * @param endTime         预计结束时间
     */
    public static List<AreaVisibleDetail> analysis(Double yawAngle, Double verticalAngle, Double horizontalAngle
            , GeoJson target, BTle bTle, LocalDateTime startTime, LocalDateTime endTime) throws InvalidEventException {
        if (target.getFeatures().size() == 0) {
            throw new RuntimeException("成像目标点为空！");
        }

        TLE tle = new TLE(bTle.getTleLine1(), bTle.getTleLine2());
        TLEPropagator tlePropagator = TLEPropagator.selectExtrapolator(tle);
        Orbit initialOrbit = tlePropagator.propagate(OrekitUtil.getAbsoluteDate(startTime)).getOrbit();

        Propagator propagator = new EcksteinHechlerPropagator(initialOrbit,
                Constants.EIGEN5C_EARTH_EQUATORIAL_RADIUS,
                Constants.EIGEN5C_EARTH_MU,
                Constants.EIGEN5C_EARTH_C20,
                Constants.EIGEN5C_EARTH_C30,
                Constants.EIGEN5C_EARTH_C40,
                Constants.EIGEN5C_EARTH_C50,
                Constants.EIGEN5C_EARTH_C60);

        OneAxisEllipsoid earth = new OneAxisEllipsoid(Constants.WGS84_EARTH_EQUATORIAL_RADIUS,
                Constants.WGS84_EARTH_FLATTENING,
                FramesFactory.getITRF(IERSConventions.IERS_2010, true));

        /* 姿态与侧摆角设置 */
        propagator.setAttitudeProvider(new LofOffset(initialOrbit.getFrame(),
                LOFType.VVLH,
                RotationOrder.XYZ,
                FastMath.toRadians(yawAngle), // 飞行方向偏转，侧摆角
                0.0,
                0.0));

        /* 设置可见性分析目标点 */
        final SphericalPolygonsSet polygonsSet = buildTarget(target.getFeatures());

        /* 设定成像视场 */
        FieldOfView fov = new DoubleDihedraFieldOfView(Vector3D.PLUS_K,
                Vector3D.PLUS_I, FastMath.toRadians(verticalAngle / 2.0),
                Vector3D.PLUS_J, FastMath.toRadians(horizontalAngle / 2.0),
                0.0);

        final FootprintOverlapDetector detector = new FootprintOverlapDetector(fov, earth, polygonsSet, 2 * 7300)
                .withMaxCheck(2.0)
                .withThreshold(AbstractDetector.DEFAULT_THRESHOLD)
                // .withMaxIter(AbstractDetector.DEFAULT_MAX_ITER)
                .withHandler(new ContinueOnEvent<>());

        /* 从初始日期推演到最终日期 */
        final EventsLogger logger = new EventsLogger();
        propagator.addEventDetector(logger.monitorDetector(detector));
        propagator.propagate(OrekitUtil.getAbsoluteDate(startTime), OrekitUtil.getAbsoluteDate(endTime));

        /* 获取目标点的可见性详情 */
        List<EventsLogger.LoggedEvent> events = logger.getLoggedEvents();
        /* 对Events进行校验 */
        boolean isPassing = false;
        Iterator<EventsLogger.LoggedEvent> iterator = events.iterator();
        while (iterator.hasNext()) {
            EventsLogger.LoggedEvent current = iterator.next();
            if (!isPassing && !current.isIncreasing()) {
                isPassing = true;
                continue;
            }
            if (isPassing && current.isIncreasing()) {
                isPassing = false;
                continue;
            }
            /* 无进入成像目标区域事件，但却有出成像目标区域事件 */
            if (!isPassing && current.isIncreasing()) {
                /* 移除当前的event */
                // iterator.remove();
                throw new InvalidEventException("预计开始时间在成像目标可见范围内，建议预计开始时间向前推移30分钟，再进行分析！");
            }
            /*  无出成像目标区域事件，但却有进入成像目标区域事件  */
            if (isPassing && !current.isIncreasing()) {
                /* 移除当前的event */
                // iterator.remove();
                throw new InvalidEventException("预计结束时间在成像目标可见范围内，建议预计结束时间向后推移30分钟，再进行分析！");
            }
        }
        /* 对Event进行处理 */
        return getFootPrintsDetail(fov, earth, events, false);
    }

    private static List<AreaVisibleDetail> getFootPrintsDetail(FieldOfView fov, OneAxisEllipsoid earth, List<EventsLogger.LoggedEvent> events, Boolean needPrint) {
        List<AreaVisibleDetail> visibleDetails = new ArrayList<>();
        AreaVisibleDetail currentVisibleDetail = null;
        for (int i = 0; i < events.size(); i++) {
            EventsLogger.LoggedEvent currentEvent = events.get(i);
            /* 获取当前时间 */
            AbsoluteDate currentDate = currentEvent.getState().getDate();

            double[][] footPrints = getFootPrint(fov, currentEvent.getState(), earth);
            if (i % 2 == 0) {
                currentVisibleDetail = new AreaVisibleDetail();
                currentVisibleDetail.setStartTime(OrekitUtil.toLocalDateTime(currentDate).plusHours(8)); // 转北京时间
                currentVisibleDetail.setStartArea(footPrints);
                if (needPrint) {
                    log.info("时间{}，对目标点开始“可见”，当前区域GeoJson为{}", currentDate, GeoJson.constructGeoJson(1, footPrints).getFeaturesJson());
                }
            } else {
                LocalDateTime endTime = OrekitUtil.toLocalDateTime(currentDate).plusHours(8);
                LocalDateTime startTime = currentVisibleDetail.getStartTime();
                currentVisibleDetail.setEndTime(endTime); // 转北京时间
                currentVisibleDetail.setDuration(Duration.between(startTime, endTime).getSeconds());
                currentVisibleDetail.setEndArea(footPrints);
                if (needPrint) {
                    log.info("时间{}，对目标点开始“不可见”，当前区域GeoJson为{}", currentDate, GeoJson.constructGeoJson(1, footPrints).getFeaturesJson());
                }
                currentVisibleDetail.calcVisibleArea();

                /* 获取区域中心点 */
                Double[] centerPoint = getCenterPoint(currentVisibleDetail.getStartArea(), currentVisibleDetail.getEndArea());
                OpenWeatherUtil.CloudData cloudData = OpenWeatherUtil.getCloudData(startTime, centerPoint[1], centerPoint[0]);
                currentVisibleDetail.setCloudData(cloudData);

                visibleDetails.add(currentVisibleDetail);
            }
        }
        return visibleDetails;
    }

    /**
     * 返回获取足迹边界回路,数组第二维 经度在前、纬度在后
     */
    private static double[][] getFootPrint(final FieldOfView fov, final SpacecraftState state, final OneAxisEllipsoid body) {
        Transform inertToBody = state.getFrame().getTransformTo(body.getBodyFrame(), state.getDate());
        Transform fovToBody = new Transform(state.getDate(), state.toTransform().getInverse(), inertToBody);
        final List<List<GeodeticPoint>> boundaryLoops = fov.getFootprint(fovToBody, body, 10);
        double[][] footPrintArr = null;
        for (List<GeodeticPoint> boundaryLoop : boundaryLoops) {
            footPrintArr = new double[boundaryLoop.size()][1];
            for (int j = 0, size = boundaryLoop.size(); j < size; j++) {
                GeodeticPoint current = boundaryLoop.get(j);
                double lon = FastMath.toDegrees(current.getLongitude());
                double lat = FastMath.toDegrees(current.getLatitude());
                footPrintArr[j] = new double[]{lon, lat};
                // System.out.printf(String.format("[%s,%s],", lat, lon));
            }
        }
        return footPrintArr;
    }

    /**
     * 根据GeoJsonFeature构建目标点
     */
    private static SphericalPolygonsSet buildTarget(List<GeoJsonFeature> features) {
        int targetNum = features.size();
        if (targetNum == 1) {
            /* 如果只有一个目标点 */
            double[][] coordinate = features.get(0).getGeometry().getCoordinates()[0];
            return buildSimpleZone(coordinate);
        } else {
            /* 如果有多个目标点 */
            RegionFactory<Sphere2D> regionFactory = new RegionFactory<>();
            double[][] coordinate1 = features.get(0).getGeometry().getCoordinates()[0];
            double[][] coordinate2 = features.get(1).getGeometry().getCoordinates()[0];
            Region<Sphere2D> union = regionFactory.union(buildSimpleZone(coordinate1), buildSimpleZone(coordinate2));
            for (int i = 2; i < targetNum; i++) {
                double[][] coordinates = features.get(i).getGeometry().getCoordinates()[0];
                SphericalPolygonsSet polygonsSet = buildSimpleZone(coordinates);
                union = regionFactory.union(union, polygonsSet);
            }
            return (SphericalPolygonsSet) union;
        }
    }

    /**
     * @param points 第二维为经度在前，纬度在后的二维数组
     */
    private static SphericalPolygonsSet buildSimpleZone(double[][] points) {
        final S2Point[] vertices = new S2Point[points.length];
        for (int i = 0; i < points.length; ++i) {
            // points[i][0] is longitude points[i][1] is latitude
            vertices[i] = new S2Point(FastMath.toRadians(points[i][0]),
                    FastMath.toRadians(90.0 - points[i][1]));
        }
        return new SphericalPolygonsSet(FastMath.ulp(4 * FastMath.PI), vertices);
    }

    /**
     *
     */
    public static void printAreaVisibleDetails(List<AreaVisibleDetail> areaVisibleDetails) {
        for (int i = 0; i < areaVisibleDetails.size(); i++) {
            AreaVisibleDetail areaVisibleDetail = areaVisibleDetails.get(i);
            log.info("{}\t{}\t{}\t{}", i + 1, areaVisibleDetail.getStartTime(), areaVisibleDetail.getEndTime(), areaVisibleDetail.getDuration());
        }
    }

    /**
     * 获取成像可见区域中心点的经纬度（经度在前，纬度在后）
     *
     * @param startArea 开始可见区域
     * @param endArea   结束可见区域
     */
    private static Double[] getCenterPoint(double[][] startArea, double[][] endArea) {
        double averLon = (startArea[0][0] + startArea[1][0] + endArea[0][0] + endArea[1][0]) / 4.0;
        double averLat = (startArea[0][1] + startArea[1][1] + endArea[0][1] + endArea[1][1]) / 4.0;
        return new Double[]{averLon, averLat};
    }

    public static void main(String[] args) {
        try {
            OrekitUtil.configureOrekit();
        } catch (Exception e) {
            e.printStackTrace();
        }

        BTle tle = new BTle();
        tle.setTleLine1("1 48840U 21050A   21255.77103516 -.00000073  00000-0  00000+0 0  9997");
        tle.setTleLine2("2 48840  97.5063 325.5982 0010495 312.2947 165.8383 15.23923616 14251");

        /* 福建 */
        // double[][] area = new double[][]{
        //         {
        //                 120.484808975735,
        //                 27.1617433447262
        //         },
        //         {
        //                 119.587641604831,
        //                 27.6402326092084
        //         },
        //         {
        //                 119.268648761843,
        //                 27.4209250296541
        //         },
        //         {
        //                 118.903136129252,
        //                 27.4674448192565
        //         },
        //         {
        //                 118.736994023529,
        //                 27.9392883995097
        //         },
        //         {
        //                 118.723702655071,
        //                 28.2981553478714
        //         },
        //         {
        //                 118.324961601336,
        //                 28.1718873475219
        //         },
        //         {
        //                 117.294880545854,
        //                 27.8528945045338
        //         },
        //         {
        //                 117.035698860926,
        //                 27.6468782934373
        //         },
        //         {
        //                 117.062281597842,
        //                 27.1484519762684
        //         },
        //         {
        //                 116.577146649131,
        //                 26.7630022909911
        //         },
        //         {
        //                 116.497398438384,
        //                 26.0917881838703
        //         },
        //         {
        //                 115.892641173552,
        //                 24.9155020753516
        //         },
        //         {
        //                 116.82968264983,
        //                 24.6297376535081
        //         },
        //         {
        //                 117.168612545504,
        //                 23.5331997557365
        //         },
        //         {
        //                 120.484808975735,
        //                 27.1484519762684
        //         },
        //         {
        //                 120.484808975735,
        //                 27.1617433447262
        //         }
        // };

        double[][] area = new double[][]{
                {
                        88.59374999999999,
                        25.16517336866393
                },
                {
                        116.27929687499999,
                        25.16517336866393
                },
                {
                        116.27929687499999,
                        41.64007838467894
                },
                {
                        88.59374999999999,
                        41.64007838467894
                },
                {
                        88.59374999999999,
                        25.16517336866393
                }
        };
        GeoJson target = GeoJson.constructGeoJson(1, area);

        List<AreaVisibleDetail> analysis;
        try {
            TimeInterval timer = DateUtil.timer();
            // analysis = AreaVisibilityAnalysisUtil.roughAnalysis(target, tle, DateUtil.toLocalDateTime("2021-09-08 00:00:00"), DateUtil.toLocalDateTime("2021-09-18 00:00:00"));
            // log.info("粗分析耗时{}ms，可见次数{}次", timer.intervalMs(), analysis.size());

            // timer.restart();
            // analysis = AreaVisibilityAnalysisUtil.analysis(0.0, 21.157, 2.0, target, tle, DateUtil.toLocalDateTime("2021-09-08 00:00:00"), DateUtil.toLocalDateTime("2021-09-10 00:00:00"));
            // log.info("细分析耗时{}ms，可见次数{}次", timer.intervalMs(), analysis.size());

            timer.restart();
            analysis = AreaVisibilityAnalysisUtil.smartAnalysis(0.0, 21.157, 2.0, target, tle, DateUtil.toLocalDateTime("2021-09-08 00:00:00"), DateUtil.toLocalDateTime("2021-09-15 00:00:00"));
            AreaVisibilityAnalysisUtil.printAreaVisibleDetails(analysis);
            log.info("智能分析耗时{}ms，可见次数{}次", timer.intervalMs(), analysis.size());
        } catch (InvalidEventException e) {
            e.printStackTrace();
        }
        // System.out.println(analysis);
    }
}