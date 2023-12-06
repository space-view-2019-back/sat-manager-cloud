package com.ht.cloud.utils;

import com.ht.cloud.model.bo.geo.Location;
import com.ht.cloud.model.bo.geo.PointSolarInfo;
import com.ht.cloud.model.entity.BTle;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.hipparchus.util.FastMath;
import org.orekit.bodies.CelestialBody;
import org.orekit.bodies.CelestialBodyFactory;
import org.orekit.data.DataContext;
import org.orekit.data.DataProvidersManager;
import org.orekit.data.DirectoryCrawler;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.frames.TopocentricFrame;
import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.rugged.utils.ExtendedEllipsoid;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScalesFactory;
import org.orekit.utils.Constants;
import org.orekit.utils.IERSConventions;
import org.orekit.utils.TimeStampedPVCoordinates;

import java.io.File;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-11-17
 **/

public class OrekitUtil {

    static {
        /* 初始化Orekit */
        File orekitData = null;
        try {
            orekitData = PublicStorageUtil.getFolderByOBS(PublicStorageUtil.getRootPath(), "common-assets", "orekit-data");
        } catch (Exception e) {
            e.printStackTrace();
        }

        if (orekitData == null || !orekitData.exists()) {
            System.err.format(Locale.US, "Failed to find %s folder%n", orekitData.getAbsolutePath());
            System.err.format(Locale.US, "You need to download %s from %s, unzip it in %s and rename it 'orekit-data' for this tutorial to work%n",
                    "orekit-data-master.zip", "https://gitlab.orekit.org/orekit/orekit-data/-/archive/master/orekit-data-master.zip",
                    orekitData.getAbsolutePath());
            System.exit(1);
        }
        final DataProvidersManager manager = DataContext.getDefault().getDataProvidersManager();
        manager.addProvider(new DirectoryCrawler(orekitData));
    }

    public static void init() {
        // do nothing，仅仅是触发static{}
    }

    /**
     * LocalDateTime转AbsoluteDate
     */
    public static AbsoluteDate getAbsoluteDate(LocalDateTime localDateTime) {
        int year = localDateTime.getYear();
        int month = localDateTime.getMonthValue();
        int day = localDateTime.getDayOfMonth();
        int hour = localDateTime.getHour();
        int minute = localDateTime.getMinute();
        int second = localDateTime.getSecond();
        return new AbsoluteDate(year, month, day, hour, minute, second, TimeScalesFactory.getUTC());
    }

    /**
     * AbsoluteDate转LocalDateTime
     */
    public static LocalDateTime toLocalDateTime(AbsoluteDate absoluteDate) {
        String time = absoluteDate.toString().replaceAll("T", " ").split("\\.")[0];
        return DateUtil.toLocalDateTime(time, "yyyy-MM-dd HH:mm:ss");
    }

    /**
     * 获取太阳高度角
     *
     * @param time     UTC时间
     * @param location 分析点信息
     * @return 太阳高度角
     */
    public static Double getSolarAltitude(LocalDateTime time, Location location) {
        return getSolarInfo(time, location).getAltitude();
    }

    /**
     * 获取太阳方位角
     *
     * @param time     UTC时间
     * @param location 分析点信息
     * @return 太阳方位角
     */
    public static Double getSolarAzimuth(LocalDateTime time, Location location) {
        return getSolarInfo(time, location).getAzimuth();
    }

    /**
     * 获取太阳信息
     *
     * @param time     UTC时间
     * @param location 分析点信息
     * @return 太阳相对目标点的数据信息
     */
    public static PointSolarInfo getSolarInfo(LocalDateTime time, Location location) {
        AbsoluteDate referenceDate = OrekitUtil.getAbsoluteDate(time);

        // Reference frames
        Frame itrf = FramesFactory.getITRF(IERSConventions.IERS_2010, false);

        // Sun's definition
        CelestialBody sun = CelestialBodyFactory.getSun();

        // Create Earth body
        ExtendedEllipsoid earth = new ExtendedEllipsoid(
                Constants.WGS84_EARTH_EQUATORIAL_RADIUS,
                Constants.WGS84_EARTH_FLATTENING,
                itrf);

        // Get Sun's position in Earth frame (ITRF) for image reference date
        TimeStampedPVCoordinates sunPV = sun.getPVCoordinates(referenceDate, itrf);
        Vector3D sunPosition = sunPV.getPosition();

        TopocentricFrame localFrame = new TopocentricFrame(earth, location.getGeodeticPoint(), "targetPoint");
        PointSolarInfo pointSolarInfo = new PointSolarInfo();
        pointSolarInfo.setX(sunPosition.getX());
        pointSolarInfo.setY(sunPosition.getY());
        pointSolarInfo.setZ(sunPosition.getZ());
        pointSolarInfo.setAltitude(FastMath.toDegrees(localFrame.getElevation(sunPosition, itrf, referenceDate)));
        pointSolarInfo.setAzimuth(FastMath.toDegrees(localFrame.getAzimuth(sunPosition, itrf, referenceDate)));

        return pointSolarInfo;
    }

    /**
     * 获取两行数时间
     *
     * @param tleLine1 两行数行1
     * @param tleLine2 两行数行2
     * @return 两行时间（UTC+8）
     */
    public static LocalDateTime getTleTime(String tleLine1, String tleLine2) {
        return getTleTime(new TLE(tleLine1, tleLine2));
    }

    /**
     * 获取两行数时间
     *
     * @param bTle 两行数对象
     * @return 两行时间（UTC+8）
     */
    public static LocalDateTime getTleTime(BTle bTle) {
        return getTleTime(bTle.getTleLine1(), bTle.getTleLine2());
    }

    /**
     * 获取两行数时间
     *
     * @param tle 两行数对象(Orekit)
     * @return 两行时间（UTC+8）
     */
    public static LocalDateTime getTleTime(TLE tle) {
        return DateUtil.utcTimeToBeijingTime(OrekitUtil.toLocalDateTime(tle.getDate()));
    }

    /**
     * BTle转OrekitTLE
     */
    public static TLE getTLE(BTle tle) {
        return new TLE(tle.getTleLine1(), tle.getTleLine2());
    }

}
