package com.ht.cloud.utils;

import com.ht.cloud.model.bo.geo.GeoJson;
import com.ht.cloud.model.entity.BTle;
import lombok.extern.slf4j.Slf4j;
import org.hipparchus.geometry.euclidean.threed.RotationOrder;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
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
import org.orekit.time.AbsoluteDate;
import org.orekit.utils.Constants;
import org.orekit.utils.IERSConventions;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description: 获取卫星在某个时间段的视场
 * @author: JiachengLai
 * @create: 2021-09-14
 **/

@Slf4j
public class VisibleAreaAnalysisUtil {
    static {
        OrekitUtil.init();
    }

    /**
     * 分析可见区域，并返回覆盖的地理坐标点列表。
     *
     * @param yawAngle        飞行偏转角度（偏航角）
     * @param verticalAngle   垂直方向的视场角度
     * @param horizontalAngle 水平方向的视场角度
     * @param bTle            卫星的两行轨道根数
     * @param startTime       分析开始时间（UTC+8）
     * @param endTime         分析结束时间（UTC+8）
     * @param intervalSecond  时间间隔（秒）
     * @return 包含地理坐标点数组的列表，每个数组表示一个时间点的可见区域
     */
    public static List<double[][]> analysis(Double yawAngle,
                                            Double verticalAngle, Double horizontalAngle,
                                            BTle bTle,
                                            LocalDateTime startTime, LocalDateTime endTime,
                                            Integer intervalSecond) {
        // 解析卫星轨道参数
        TLEPropagator tlePropagator = TLEPropagator.selectExtrapolator(new TLE(bTle.getTleLine1(), bTle.getTleLine2()));
        AbsoluteDate absoluteStartDate = AbsoluteDateUtil.utc8ToAbsoluteDate(startTime);
        Orbit initialOrbit = tlePropagator.propagate(absoluteStartDate).getOrbit();

        // 创建一个轨道传播器对象，用于模拟和计算给定初始轨道参数的轨道演化。它使用了地球的物理参数和引力场系数来进行精确的轨道传播
        Propagator propagator = new EcksteinHechlerPropagator(
                initialOrbit,
                Constants.EIGEN5C_EARTH_EQUATORIAL_RADIUS, // 地球赤道半径
                Constants.EIGEN5C_EARTH_MU, // 地球标准引力参数
                Constants.EIGEN5C_EARTH_C20, // 地球的重力场系数
                Constants.EIGEN5C_EARTH_C30, // 地球的重力场系数
                Constants.EIGEN5C_EARTH_C40, // 地球的重力场系数
                Constants.EIGEN5C_EARTH_C50, // 地球的重力场系数
                Constants.EIGEN5C_EARTH_C60); // 地球的重力场系数

        // 创建地球模型
        OneAxisEllipsoid earth = new OneAxisEllipsoid(
                Constants.WGS84_EARTH_EQUATORIAL_RADIUS, // 地球赤道半径
                Constants.WGS84_EARTH_FLATTENING, // 地球的扁率
                FramesFactory.getITRF(IERSConventions.IERS_2010, true) // 获取了一个地球的参考框架，使用了IERS 2010规范
        );

        // 设置卫星姿态与侧摆角
        propagator.setAttitudeProvider(
                new LofOffset(initialOrbit.getFrame(),
                        LOFType.VVLH,
                        RotationOrder.XYZ,
                        FastMath.toRadians(yawAngle), // 飞行方向偏转，侧摆角
                        0.0,
                        0.0));

        // 设置成像视场
        FieldOfView fov = new DoubleDihedraFieldOfView(Vector3D.PLUS_K,
                Vector3D.PLUS_I, FastMath.toRadians(verticalAngle / 2.0),
                Vector3D.PLUS_J, FastMath.toRadians(horizontalAngle / 2.0),
                0.0);

        List<double[][]> coverages = new ArrayList<>();
        // 从开始时间到结束时间逐步推演卫星位置并计算可见区域
        while (startTime.isBefore(endTime)) {
            SpacecraftState spacecraftState = propagator.propagate(absoluteStartDate);
            coverages.add(getFootPrint(fov, spacecraftState, earth));
            startTime = startTime.plusSeconds(intervalSecond);
        }

        // 补全最后一个时间点的数据
        SpacecraftState spacecraftState = propagator.propagate(AbsoluteDateUtil.utc8ToAbsoluteDate(endTime));
        coverages.add(getFootPrint(fov, spacecraftState, earth));

        return coverages;
    }

    /**
     * 分析可见区域，并返回覆盖的地理坐标点列表。
     *
     * @param yawAngle        飞行偏转角度（偏航角）
     * @param verticalAngle   垂直方向的视场角度
     * @param horizontalAngle 水平方向的视场角度
     * @param bTle            卫星的两行轨道根数
     * @param startTime       分析开始时间（UTC+8）
     * @param endTime         分析结束时间（UTC+8）
     * @param intervalSeconds 时间间隔（秒）
     * @return 包含地理坐标点数组的列表，每个数组表示一个时间点的可见区域
     */
    public static List<double[][]> analysisImpr(Double yawAngle,
                                                Double verticalAngle, Double horizontalAngle,
                                                BTle bTle,
                                                LocalDateTime startTime, LocalDateTime endTime,
                                                Integer intervalSeconds) {
        // 解析卫星轨道参数
        AbsoluteDate startAbsoluteDate = AbsoluteDateUtil.utc8ToAbsoluteDate(startTime);
        AbsoluteDate endAbsoluteDate = AbsoluteDateUtil.utc8ToAbsoluteDate(endTime);
        TLEPropagator tlePropagator = TLEPropagator.selectExtrapolator(new TLE(bTle.getTleLine1(), bTle.getTleLine2()));
        Orbit initialOrbit = tlePropagator.propagate(startAbsoluteDate).getOrbit();

        // 创建一个轨道传播器对象，用于模拟和计算给定初始轨道参数的轨道演化。它使用了地球的物理参数和引力场系数来进行精确的轨道传播
        Propagator propagator = new EcksteinHechlerPropagator(
                initialOrbit,
                Constants.EIGEN5C_EARTH_EQUATORIAL_RADIUS, // 地球赤道半径
                Constants.EIGEN5C_EARTH_MU, // 地球标准引力参数
                Constants.EIGEN5C_EARTH_C20, // 地球的重力场系数
                Constants.EIGEN5C_EARTH_C30, // 地球的重力场系数
                Constants.EIGEN5C_EARTH_C40, // 地球的重力场系数
                Constants.EIGEN5C_EARTH_C50, // 地球的重力场系数
                Constants.EIGEN5C_EARTH_C60); // 地球的重力场系数

        // 创建地球模型
        OneAxisEllipsoid earth = new OneAxisEllipsoid(
                Constants.WGS84_EARTH_EQUATORIAL_RADIUS, // 地球赤道半径
                Constants.WGS84_EARTH_FLATTENING, // 地球的扁率
                FramesFactory.getITRF(IERSConventions.IERS_2010, true) // 获取了一个地球的参考框架，使用了IERS 2010规范
        );

        // 设置卫星姿态与侧摆角
        propagator.setAttitudeProvider(
                new LofOffset(initialOrbit.getFrame(),
                        LOFType.VVLH,
                        RotationOrder.XYZ,
                        FastMath.toRadians(yawAngle), // 飞行方向偏转，侧摆角
                        0.0,
                        0.0));

        // 设置成像视场
        FieldOfView fov = new DoubleDihedraFieldOfView(Vector3D.PLUS_K,
                Vector3D.PLUS_I, FastMath.toRadians(verticalAngle / 2.0),
                Vector3D.PLUS_J, FastMath.toRadians(horizontalAngle / 2.0),
                0.0);

        List<double[][]> coverages = new ArrayList<>();
        // 从开始时间到结束时间逐步推演卫星位置并计算可见区域
        for (AbsoluteDate date = startAbsoluteDate; date.compareTo(endAbsoluteDate) <= 0; date = date.shiftedBy(intervalSeconds)) {
            SpacecraftState spacecraftState = propagator.propagate(date);
            coverages.add(getFootPrint(fov, spacecraftState, earth));
        }

        // 补全最后一个时间点的数据
        SpacecraftState spacecraftState = propagator.propagate(endAbsoluteDate);
        coverages.add(getFootPrint(fov, spacecraftState, earth));

        return coverages;
    }

    /**
     * 返回获取足迹边界回路的地理坐标点数组，数组的第二维包括经度和纬度。
     *
     * @param fov   视场
     * @param state 卫星状态
     * @param body  地球模型
     * @return 包含地理坐标点数组的数组，表示可见区域的边界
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

    public static void main(String[] args) {
        BTle tle = new BTle();
        tle.setTleLine1("1 48840U 21050A   21255.77103516 -.00000073  00000-0  00000+0 0  9997");
        tle.setTleLine2("2 48840  97.5063 325.5982 0010495 312.2947 165.8383 15.23923616 14251");

        List<double[][]> analysis = VisibleAreaAnalysisUtil.analysis(
                0.0,
                1.2708, 0.2,
                tle,
                DateUtil.toLocalDateTime("2021-09-10 00:00:00"),
                DateUtil.toLocalDateTime("2021-09-10 01:00:00"),
                2);
        GeoJson geoJson = GeoJson.constructGeoJson(1, analysis);
        GeoJson concatGeoJson = GeoJson.constructGeoJson(1, AreaUtil.concat(analysis));
        System.out.println(geoJson.getGeoJson());
        System.out.println(concatGeoJson.getGeoJson());
    }
}
