package com.ht.cloud.utils;

import com.ht.cloud.bo.GeoJson;
import com.ht.cloud.entity.BTle;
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
    /**
     * 获取一个时间段的可见视场
     *
     * @param yawAngle        侧摆角
     * @param verticalAngle   视场横向角度
     * @param horizontalAngle 视场纵向角度
     * @param bTle            两行数
     * @param startTime       预计开始时间
     * @param endTime         预计结束时间
     */
    public static List<double[][]> analysis(Double yawAngle, Double verticalAngle, Double horizontalAngle
            , BTle bTle, LocalDateTime startTime, LocalDateTime endTime) {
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

        /* 设定成像视场 */
        FieldOfView fov = new DoubleDihedraFieldOfView(Vector3D.PLUS_K,
                Vector3D.PLUS_I, FastMath.toRadians(verticalAngle / 2.0),
                Vector3D.PLUS_J, FastMath.toRadians(horizontalAngle / 2.0),
                0.0);

        List<double[][]> coverages = new ArrayList<>();
        /* 从初始日期推演到最终日期 */
        while (startTime.isBefore(endTime)) {
            SpacecraftState spacecraftState = propagator.propagate(OrekitUtil.getAbsoluteDate(startTime));
            coverages.add(getFootPrint(fov, spacecraftState, earth));
            startTime = startTime.plusSeconds(85);
        }
        return coverages;
    }


    /**
     * 获取一个时间段的可见视场
     *
     * @param yawAngle        侧摆角
     * @param verticalAngle   视场横向角度
     * @param horizontalAngle 视场纵向角度
     * @param bTle            两行数
     * @param targetTime      分析时间
     */
    public static double[][] analysis(Double yawAngle, Double verticalAngle, Double horizontalAngle
            , BTle bTle, LocalDateTime targetTime) {
        TLE tle = new TLE(bTle.getTleLine1(), bTle.getTleLine2());
        TLEPropagator tlePropagator = TLEPropagator.selectExtrapolator(tle);
        Orbit initialOrbit = tlePropagator.propagate(OrekitUtil.getAbsoluteDate(targetTime)).getOrbit();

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

        /* 设定成像视场 */
        FieldOfView fov = new DoubleDihedraFieldOfView(Vector3D.PLUS_K,
                Vector3D.PLUS_I, FastMath.toRadians(verticalAngle / 2.0),
                Vector3D.PLUS_J, FastMath.toRadians(horizontalAngle / 2.0),
                0.0);

        /* 从初始日期推演到最终日期 */
        SpacecraftState spacecraftState = propagator.propagate(OrekitUtil.getAbsoluteDate(targetTime));
        return getFootPrint(fov, spacecraftState, earth);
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

    public static void main(String[] args) {
        try {
            OrekitUtil.configureOrekit();
        } catch (Exception e) {
            e.printStackTrace();
        }

        BTle tle = new BTle();
        tle.setTleLine1("1 48840U 21050A   21255.77103516 -.00000073  00000-0  00000+0 0  9997");
        tle.setTleLine2("2 48840  97.5063 325.5982 0010495 312.2947 165.8383 15.23923616 14251");

        List<double[][]> analysis = VisibleAreaAnalysisUtil.analysis(0.0, 21.157, 2.0,
                tle, DateUtil.toLocalDateTime("2021-09-08 02:36:35"), DateUtil.toLocalDateTime("2021-09-10 00:00:00"));
        GeoJson geoJson = GeoJson.constructGeoJson(1, analysis);
        System.out.println(geoJson.getFeaturesJson());
    }
}
