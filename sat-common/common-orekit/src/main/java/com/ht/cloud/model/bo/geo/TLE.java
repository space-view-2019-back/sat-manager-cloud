package com.ht.cloud.model.bo.geo;

import com.ht.cloud.utils.OrekitUtil;
import org.hipparchus.util.FastMath;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScale;

import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud-common-dev
 * @description:
 * @author: JiachengLai
 * @create: 2023-02-02
 **/

public class TLE extends org.orekit.propagation.analytical.tle.TLE {

    public TLE(String line1, String line2) {
        super(line1, line2);
    }

    public TLE(String line1, String line2, TimeScale utc) {
        super(line1, line2, utc);
    }

    public TLE(int satelliteNumber, char classification, int launchYear, int launchNumber, String launchPiece, int ephemerisType, int elementNumber, AbsoluteDate epoch, double meanMotion, double meanMotionFirstDerivative, double meanMotionSecondDerivative, double e, double i, double pa, double raan, double meanAnomaly, int revolutionNumberAtEpoch, double bStar) {
        super(satelliteNumber, classification, launchYear, launchNumber, launchPiece, ephemerisType, elementNumber, epoch, meanMotion, meanMotionFirstDerivative, meanMotionSecondDerivative, e, i, pa, raan, meanAnomaly, revolutionNumberAtEpoch, bStar);
    }

    public TLE(int satelliteNumber, char classification, int launchYear, int launchNumber, String launchPiece, int ephemerisType, int elementNumber, AbsoluteDate epoch, double meanMotion, double meanMotionFirstDerivative, double meanMotionSecondDerivative, double e, double i, double pa, double raan, double meanAnomaly, int revolutionNumberAtEpoch, double bStar, TimeScale utc) {
        super(satelliteNumber, classification, launchYear, launchNumber, launchPiece, ephemerisType, elementNumber, epoch, meanMotion, meanMotionFirstDerivative, meanMotionSecondDerivative, e, i, pa, raan, meanAnomaly, revolutionNumberAtEpoch, bStar, utc);
    }

    /**
     * tle1.8
     * TLE数据发布的第几天
     * Epoch(Day of the year and fractional portion of the day)
     */
    public double getEpoch() {
        LocalDateTime localDateTime = OrekitUtil.toLocalDateTime(this.getDate());
        int dayOfYear = localDateTime.getDayOfYear();
        int hours = localDateTime.getHour();
        int minutes = localDateTime.getMinute();
        int seconds = localDateTime.getSecond();
        int nano = localDateTime.getNano();
        return dayOfYear + (hours * 3600 + minutes * 60 + seconds + nano / Math.pow(10, 9)) / (24.0 * 3600);
    }

    /**
     * tle2.3
     * i(inclination)
     * 获取轨道面与赤道面夹角（deg）
     */
    public double getIDeg() {
        double i = this.getI();
        return FastMath.toDegrees(i);
    }

    /**
     * tle2.4
     * raan(Right Ascension of the Ascending node.)
     * 获取升交点赤经（deg，卫星由南到北穿过地球赤道平面时，与地球赤道平面的交点）
     */
    public double getRaanDeg() {
        double raanRad = this.getRaan();
        return FastMath.toDegrees(raanRad);
    }

    /**
     * tle2.6
     * 获取近地点幅角（deg）
     */
    public double getPerigeeArgumentDeg() {
        double perigeeArgumentRad = this.getPerigeeArgument();
        return FastMath.toDegrees(perigeeArgumentRad);
    }

    /**
     * tle2.7
     * 获取平近点角 （deg）
     */
    public double getMeanAnomalyDeg() {
        double meanAnomalyRad = this.getMeanAnomaly();
        return FastMath.toDegrees(meanAnomalyRad);
    }


    /**
     * tle2.8
     * 获取卫星每天环绕地球的圈数
     */
    public Double getRevsPerDay() {
        // 获取平均运动 (rad/s)
        double meanMotion = this.getMeanMotion();
        // 计算一天运动rad数
        double rad = meanMotion * 24 * 60 * 60;
        // rad 2 deg
        double deg = FastMath.toDegrees(rad);
        // 一天绕地球圈数
        return deg / 360.0;
    }
}
