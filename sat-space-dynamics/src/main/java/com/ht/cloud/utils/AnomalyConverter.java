package com.ht.cloud.utils;

import org.hipparchus.util.FastMath;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.orbits.KeplerianOrbit;
import org.orekit.orbits.PositionAngleType;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScalesFactory;
import org.orekit.utils.Constants;

/**
 * 轨道近点角转换器
 * 用于实现平近点角(Mean Anomaly)和真近点角(True Anomaly)之间的相互转换
 *
 * 基本概念：
 * 1. 平近点角(M)：假想天体在轨道上以平均角速度运动时的角度参数
 * 2. 真近点角(ν)：真实天体在轨道上的实际角度参数
 * 3. 偏近点角(E)：作为平近点角和真近点角转换的中间参数
 *
 * 转换关系：
 * M <-> E <-> ν
 *
 * 主要转换方程：
 * 1. 开普勒方程：E - e*sin(E) = M
 * 2. 真近点角方程：tan(ν/2) = sqrt((1+e)/(1-e)) * tan(E/2)
 */
public class AnomalyConverter {

    /**
     * 将平近点角转换为真近点角
     *
     * 转换步骤：
     * 1. 求解开普勒方程得到偏近点角(E)
     * 2. 使用几何关系将偏近点角转换为真近点角(ν)
     *
     * @param meanAnomaly 平近点角(rad) - 范围[0, 2π]
     * @param eccentricity 偏心率 - 范围[0, 1)
     * @return 真近点角(rad) - 范围[0, 2π]
     */
    public static double meanToTrueAnomaly(double meanAnomaly, double eccentricity) {
        // 1. 通过迭代求解开普勒方程得到偏近点角
        double E = solveKeplerEquation(meanAnomaly, eccentricity);

        // 2. 计算偏近点角的三角函数值
        double cosE = FastMath.cos(E);
        double sinE = FastMath.sin(E);

        // 3. 使用轨道动力学中的几何关系计算真近点角
        // 这些公式来自轨道运动的几何性质
        double cosv = (cosE - eccentricity) / (1.0 - eccentricity * cosE);
        double sinv = (FastMath.sqrt(1.0 - eccentricity * eccentricity) * sinE)
                / (1.0 - eccentricity * cosE);

        // 4. 计算真近点角，使用atan2确保得到正确的象限
        double trueAnomaly = FastMath.atan2(sinv, cosv);

        // 5. 标准化角度到[0, 2π]范围
        if (trueAnomaly < 0) {
            trueAnomaly += 2.0 * FastMath.PI;
        }

        return trueAnomaly;
    }

    /**
     * 将真近点角转换为平近点角
     *
     * 转换步骤：
     * 1. 使用几何关系将真近点角转换为偏近点角
     * 2. 使用开普勒方程将偏近点角转换为平近点角
     *
     * @param trueAnomaly 真近点角(rad) - 范围[0, 2π]
     * @param eccentricity 偏心率 - 范围[0, 1)
     * @return 平近点角(rad) - 范围[0, 2π]
     */
    public static double trueToMeanAnomaly(double trueAnomaly, double eccentricity) {
        // 1. 计算真近点角的三角函数值
        double cosv = FastMath.cos(trueAnomaly);
        double sinv = FastMath.sin(trueAnomaly);

        // 2. 使用轨道几何关系计算偏近点角
        // 这些公式是从开普勒轨道的几何性质推导得到
        double cosE = (eccentricity + cosv) / (1.0 + eccentricity * cosv);
        double sinE = (FastMath.sqrt(1.0 - eccentricity * eccentricity) * sinv)
                / (1.0 + eccentricity * cosv);

        // 3. 计算偏近点角
        double E = FastMath.atan2(sinE, cosE);

        // 4. 使用开普勒方程计算平近点角
        // M = E - e*sin(E)
        double meanAnomaly = E - eccentricity * FastMath.sin(E);

        // 5. 标准化角度到[0, 2π]范围
        if (meanAnomaly < 0) {
            meanAnomaly += 2.0 * FastMath.PI;
        }

        return meanAnomaly;
    }

    /**
     * Orekit实现的角度转换器
     * 使用Orekit库提供的轨道力学功能进行更精确的计算
     */
    public static class OrekitConverter {
        /**
         * 使用Orekit进行平近点角到真近点角的转换
         *
         * @param meanAnomaly 平近点角(rad)
         * @param eccentricity 偏心率
         * @param semiMajorAxis 轨道半长轴(m)
         * @return 真近点角(rad)
         */
        public static double meanToTrueAnomaly(
                double meanAnomaly,
                double eccentricity,
                double semiMajorAxis) {
            try {
                // 使用给定参数创建开普勒轨道，指定使用平近点角
                KeplerianOrbit orbit = createOrbit(meanAnomaly, eccentricity, semiMajorAxis, true);
                // 获取计算得到的真近点角
                return orbit.getTrueAnomaly();
            } catch (Exception e) {
                throw new RuntimeException("Orekit转换失败: " + e.getMessage(), e);
            }
        }

        /**
         * 使用Orekit进行真近点角到平近点角的转换
         *
         * @param trueAnomaly 真近点角(rad)
         * @param eccentricity 偏心率
         * @param semiMajorAxis 轨道半长轴(m)
         * @return 平近点角(rad)
         */
        public static double trueToMeanAnomaly(
                double trueAnomaly,
                double eccentricity,
                double semiMajorAxis) {
            try {
                // 使用给定参数创建开普勒轨道，指定使用真近点角
                KeplerianOrbit orbit = createOrbit(trueAnomaly, eccentricity, semiMajorAxis, false);
                // 获取计算得到的平近点角
                return orbit.getMeanAnomaly();
            } catch (Exception e) {
                throw new RuntimeException("Orekit转换失败: " + e.getMessage(), e);
            }
        }

        /**
         * 创建Orekit开普勒轨道对象
         *
         * @param anomaly 近点角(rad)
         * @param eccentricity 偏心率
         * @param semiMajorAxis 轨道半长轴(m)
         * @param isMeanAnomaly 是否使用平近点角
         * @return 开普勒轨道对象
         */
        private static KeplerianOrbit createOrbit(
                double anomaly,
                double eccentricity,
                double semiMajorAxis,
                boolean isMeanAnomaly) {
            // 创建参考时间（任意时间点都可以，因为我们只关心角度转换）
            AbsoluteDate date = new AbsoluteDate(2000, 1, 1, 12, 0, 0.0,
                    TimeScalesFactory.getUTC());
            // 使用EME2000惯性坐标系
            Frame frame = FramesFactory.getEME2000();

            // 创建开普勒轨道对象
            return new KeplerianOrbit(
                    semiMajorAxis,     // 轨道半长轴
                    eccentricity,      // 偏心率
                    0.0,              // 轨道倾角（对角度转换无影响）
                    0.0,              // 升交点赤经（对角度转换无影响）
                    0.0,              // 近地点幅角（对角度转换无影响）
                    anomaly,          // 近点角（平近点角或真近点角）
                    isMeanAnomaly ? PositionAngleType.MEAN : PositionAngleType.TRUE,
                    frame,            // 参考坐标系
                    date,            // 参考时间
                    Constants.WGS84_EARTH_MU // 地球引力常数
            );
        }
    }

    /**
     * 求解开普勒方程 E - e*sin(E) = M
     * 使用Newton-Raphson迭代方法
     *
     * @param M 平近点角(rad)
     * @param e 偏心率
     * @return 偏近点角(rad)
     */
    private static double solveKeplerEquation(double M, double e) {
        // 对于近圆轨道，直接返回平近点角
        // 因为当偏心率接近0时，三种角度几乎相等
        if (e < 1.0e-10) {
            return M;
        }

        // 标准化平近点角到[-π, π]范围
        M = M % (2.0 * FastMath.PI);
        if (M > FastMath.PI) {
            M -= 2.0 * FastMath.PI;
        }

        // 初始估计值：对于小偏心率，使用简单近似
        double E = M + e * FastMath.sin(M);
        double delta;

        // Newton-Raphson迭代
        // f(E) = E - e*sin(E) - M
        // f'(E) = 1 - e*cos(E)
        int iter = 0;
        do {
            // 计算修正量
            delta = (E - e * FastMath.sin(E) - M) / (1.0 - e * FastMath.cos(E));
            E -= delta;
            // 当修正量小于阈值或达到最大迭代次数时停止
        } while (FastMath.abs(delta) > 1.0e-12 && ++iter < 50);

        return E;
    }
}