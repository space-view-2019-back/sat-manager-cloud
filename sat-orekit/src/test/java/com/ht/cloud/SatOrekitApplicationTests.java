package com.ht.cloud;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.GeoJson;
import com.ht.cloud.bo.Point;
import com.ht.cloud.controller.OrekitController;
import com.ht.cloud.entity.BTle;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.OrekitUtil;
import lombok.extern.slf4j.Slf4j;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.hipparchus.util.FastMath;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.orekit.bodies.CelestialBody;
import org.orekit.bodies.CelestialBodyFactory;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.frames.TopocentricFrame;
import org.orekit.rugged.utils.ExtendedEllipsoid;
import org.orekit.time.AbsoluteDate;
import org.orekit.utils.Constants;
import org.orekit.utils.IERSConventions;
import org.orekit.utils.TimeStampedPVCoordinates;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-03-15
 **/


@Slf4j
@RunWith(SpringRunner.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class SatOrekitApplicationTests {

    @Autowired
    private OrekitController orekitController;

    @Test
    public void test() {
        OrekitController.AnalyseAreaVisibilityCondition condition = new OrekitController.AnalyseAreaVisibilityCondition();

        condition.setSatelliteIds(Arrays.asList(9L));

        BTle tle = new BTle();
        tle.setTleLine1("1 48840U 21050A   22016.93389466 -.00000073  00000-0  00000+0 0  9991");
        tle.setTleLine2("2 48840  97.4932  91.8384 0010326 219.1083 255.2102 15.24893791 33472");
        HashMap<Long, BTle> satelliteIdTleMap = new HashMap<Long, BTle>() {{
            put(9L, tle);
        }};
        condition.setSatelliteIdTleMap(satelliteIdTleMap);

        HashMap<Long, Double> satelliteIdYawAngleMap = new HashMap<Long, Double>() {{
            // put(9L, -30.0);
            put(9L, 30.0);
        }};
        condition.setSatelliteIdYawAngleMap(satelliteIdYawAngleMap);

        double[][] arr = {
                {2.83026871225402e+001, 1.18670807197674e+002},
                {2.77412086192606e+001, 1.17087437818426e+002},
                {2.71797301159809e+001, 1.17020060398032e+002},
                {2.67866951636851e+001, 1.16649484585868e+002},
                {2.61578392400119e+001, 1.16514729745080e+002},
                {2.49113569627311e+001, 1.15964480811866e+002},
                {2.46755359913536e+001, 1.16817928136851e+002},
                {2.36199564051878e+001, 1.17143585668754e+002},
                {2.70562048452594e+001, 1.20254176576923e+002},
                {2.75615354982111e+001, 1.20602293248956e+002},
                {2.76289129186046e+001, 1.19591631943053e+002},
                {2.74043215172928e+001, 1.19333351831544e+002},
                {2.74829285077519e+001, 1.18917857739117e+002},
                {2.78984226001789e+001, 1.18726955048002e+002},
                {2.82914575524747e+001, 1.18693266337806e+002},
                {2.83026871225402e+001, 1.18670807197674e+002}
        };
        GeoJson target = GeoJson.constructGeoJson(2, arr);
        condition.setTarget(target);

        condition.setScheduledStartTime(DateUtil.toLocalDateTime("2022-01-15 10:00:00"));
        condition.setScheduledEndTime(DateUtil.toLocalDateTime("2022-01-23 00:00:00"));

        JacksonUtil.toJsonString(condition);
        // CommonResponse<?> commonResponse = orekitController.analyseAreaVisibility(condition);
        CommonResponse<?> commonResponse = orekitController.analyseAreaVisibilityWidely(condition);
        System.out.println(commonResponse);
    }

    @Test
    public void calcSolarInfo() {
        LocalDateTime currentTime = DateUtil.toLocalDateTime("2022-04-16 10:50:00").minusHours(8);
        AbsoluteDate referenceDate = OrekitUtil.getAbsoluteDate(currentTime);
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
        System.out.format(Locale.US, "sunPosition: X=%8.3f, Y = %8.3f, Z = %8.3f%n", sunPosition.getX(), sunPosition.getY(), sunPosition.getZ());

        TopocentricFrame localFrame = new TopocentricFrame(earth, new Point(false, 119.0143, 26.66, 0).getGeodeticPoint(), "targetPoint");
        final double sunAzimuth = localFrame.getAzimuth(sunPosition, itrf, referenceDate);
        final double sunElevation = localFrame.getElevation(sunPosition, itrf, referenceDate);
        System.out.format(Locale.US, "sunAzimuth  = %3.1f ° sunZenith = %3.1f °", FastMath.toDegrees(sunAzimuth), FastMath.toDegrees(sunElevation));
    }
}
