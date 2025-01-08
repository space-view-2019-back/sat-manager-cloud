package com.ht.cloud.model.bo;

import com.ht.cloud.model.bo.gnss.GnssPvtData;
import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.hipparchus.util.FastMath;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.frames.Transform;
import org.orekit.orbits.KeplerianOrbit;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScalesFactory;
import org.orekit.utils.Constants;
import org.orekit.utils.IERSConventions;
import org.orekit.utils.PVCoordinates;

/**
 * @program: sat-manager-cloud
 * @description: 轨道六根数类，用于存储KeplerianOrbit中的轨道参数。
 * @author: JiachengLai
 * @create: 2024-07-24
 **/
@Data
@Slf4j
@Builder
public class KeplerianElements {
    /**
     * 半长轴 (a)，单位 m
     */
    private Double semiMajorAxis;

    /**
     * 偏心率 (e)
     */
    private Double eccentricity;

    /**
     * 倾角 (i)
     */
    private Double inclination;

    /**
     * 升交点经度 (Ω)
     */
    private Double rightAscensionOfAscendingNode;

    /**
     * 近地点幅角 (ω)
     */
    private Double argumentOfPerigee;

    /**
     * 平近点角 (M)
     */
    private Double meanAnomaly;

    public static KeplerianElements getKeplerianElements(GnssPvtData gnssData, AbsoluteDate absoluteDate) {

        // 2. 创建参考坐标系 (ITRF -> EME2000转换)
        Frame earthFrame = FramesFactory.getITRF(IERSConventions.IERS_2010, true);
        Frame inertialFrame = FramesFactory.getEME2000();

        // 3. 创建位置速度矢量
        PVCoordinates pv = new PVCoordinates(
                new Vector3D(gnssData.positionX,
                        gnssData.positionY,
                        gnssData.positionZ),
                new Vector3D(gnssData.velocityX,
                        gnssData.velocityY,
                        gnssData.velocityZ));

        // 4. 坐标系转换 (ITRF -> EME2000)
        Transform transform = earthFrame.getTransformTo(inertialFrame, absoluteDate);
        PVCoordinates pvInertial = transform.transformPVCoordinates(pv);


        // 5. 创建开普勒轨道
        KeplerianOrbit orbit = new KeplerianOrbit(pvInertial,
                inertialFrame,
                absoluteDate,
                Constants.WGS84_EARTH_MU);
        // 6. 提取轨道根数
        return new KeplerianElements(
                orbit.getA(),          // 半长轴 (m)
                orbit.getE(),          // 偏心率
                orbit.getI(),          // 轨道倾角 (rad)
                orbit.getRightAscensionOfAscendingNode(), // 升交点赤经 (rad)
                orbit.getPerigeeArgument(),    // 近地点幅角 (rad)
                orbit.getMeanAnomaly()        // 平近点角 (rad)
        );
    }


    public static KeplerianElements getKeplerianElements(GnssPvtData gnssData) {
        // 获取参考时刻（以J2000为参考）
        AbsoluteDate absoluteDate = new AbsoluteDate(2000, 1, 1, 12, 0, 0.0, TimeScalesFactory.getUTC());
        return getKeplerianElements(gnssData, absoluteDate);
    }


    /**
     * 打印KeplerianElements对象中各字段的值
     */
    public void printElements() {
        log.info("半长轴 (a): {} m", semiMajorAxis);
        log.info("偏心率 (e): {}", eccentricity);
        log.info("倾角 (i): {} rad", inclination);
        log.info("倾角 (i): {} deg", FastMath.toDegrees(inclination));
        log.info("升交点经度 (Ω): {} rad", rightAscensionOfAscendingNode);
        log.info("升交点经度 (Ω): {} deg", FastMath.toDegrees(rightAscensionOfAscendingNode));
        log.info("近地点幅角 (ω): {} rad", argumentOfPerigee);
        log.info("近地点幅角 (ω): {} deg", FastMath.toDegrees(argumentOfPerigee));
        log.info("平近点角 (M): {} rad", meanAnomaly);
        log.info("平近点角 (M): {} deg", FastMath.toDegrees(meanAnomaly));
    }
}
