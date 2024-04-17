package com.ht.cloud.gnss.entity.bo;

import com.ht.cloud.entity.bo.StateVector;
import com.ht.cloud.gnss.constant.Constant;
import com.ht.cloud.gnss.util.MatlabUtil;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hipparchus.geometry.euclidean.threed.Vector3D;

import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud
 * @description: 经典摄动轨道根数(Classical Inclined Rectilinear)
 * @author: JiachengLai
 * @create: 2024-03-07
 **/
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CirData {
    /**
     * UTC
     */
    public LocalDateTime utcTime;

    /**
     * 半长轴（单位：米）
     */
    public double semiMajorAxis;

    /**
     * 偏心率向量的x分量，e*cos(ω)
     */
    public double eccentricityX;

    /**
     * 偏心率向量的y分量，e*sin(ω)
     */
    public double eccentricityY;

    /**
     * 倾角（单位：弧度）
     */
    public double inclination;

    /**
     * 升交点赤经（单位：弧度）
     */
    public double raan;

    /**
     * 平纬度幅角（单位：弧度）
     * 如果计算结果不在0到2π范围内，已通过添加或减去2π进行调整
     */
    public double meanArgumentOfLatitude;

    /**
     * 将CIR（经典摄动轨道根数）型数据转换为笛卡尔坐标系（Cartesian Coordinates，简称Car）下的状态矢量（位置和速度）。
     *
     * @param cirData CIR型轨道瞬根数据
     * @return 状态矢量（位置和速度），pos - ECI位置矢量[m]，vel - ECI速度矢量[m/s]
     */
    public static StateVector cirToCar(CirData cirData) {
        double a = cirData.getSemiMajorAxis();
        double ex = cirData.getEccentricityX();
        double ey = cirData.getEccentricityY();
        double ecc = Math.sqrt(Math.pow(ex, 2) + Math.pow(ey, 2)); // 偏心率
        double aop = MatlabUtil.atan3(ey, ex); // 近地点幅角[rad]
        double M = cirData.getMeanArgumentOfLatitude() - aop; // 平近角[rad]

        // 使用Kepler方程求解偏近角E，此处需要根据具体情况实现KeplerSolve方法
        double E = keplerSolve(ecc, M); // 偏近角[rad]
        double F = aop + E; // 偏纬度幅角[rad]

        double cosF = Math.cos(F);
        double sinF = Math.sin(F);

        double r = a * (1 - ex * cosF - ey * sinF);
        double n = Math.sqrt(Constant.EGM2008_MU / Math.pow(a, 3));
        double nu = 1 / (1 + Math.sqrt(1 - Math.pow(ecc, 2)));

        // 在自然坐标系中的位置和速度
        double X = a * ((1 - nu * Math.pow(ey, 2)) * cosF + nu * ex * ey * sinF - ex);
        double Y = a * ((1 - nu * Math.pow(ex, 2)) * sinF + nu * ex * ey * cosF - ey);
        double VX = n * Math.pow(a, 2) / r * (cosF * nu * ex * ey + sinF * (nu * Math.pow(ey, 2) - 1));
        double VY = n * Math.pow(a, 2) / r * (-sinF * nu * ex * ey - cosF * (nu * Math.pow(ex, 2) - 1));

        // 转换到笛卡尔坐标系
        double cg = Math.cos(cirData.getRaan());
        double sg = Math.sin(cirData.getRaan());
        double ci = Math.cos(cirData.getInclination());
        double si = Math.sin(cirData.getInclination());

        Vector3D pos = new Vector3D(cg * X - sg * ci * Y, sg * X + cg * ci * Y, si * Y);
        Vector3D vel = new Vector3D(cg * VX - sg * ci * VY, sg * VX + cg * ci * VY, si * VY);
        return new StateVector(cirData.getUtcTime(), pos.getX(), pos.getY(), pos.getZ(), vel.getX(), vel.getY(), vel.getZ());
    }


    /**
     * 求解椭圆轨道的开普勒方程。
     *
     * @param ecc 偏心率，无量纲
     * @param M   平近点角，单位为弧度(rad)
     * @return 偏近点角E，单位为弧度(rad)
     */
    public static double keplerSolve(double ecc, double M) {
        if (ecc >= 1 || ecc < 0) {
            throw new IllegalArgumentException("输入的偏心率不正确，本程序只用于椭圆轨道。");
        }

        double tol = 1.0e-15;
        double Mnorm = M % (2 * Math.PI);

        double E0 = keplerStart3(ecc, Mnorm);
        double dE = tol + 1;
        int count = 0;

        while (dE > tol) {
            double E = E0 - eps3(ecc, Mnorm, E0);
            dE = Math.abs(E - E0);
            E0 = E;

            count++;

            if (count > 20) {
                System.out.print("真是令人惊讶！KeplerSolve 未收敛，解算失败！kID = %d \n");
                break;
            }
        }

        return E0;
    }

    /**
     * 计算Kepler方程的三阶初值估计。
     *
     * @param ecc 偏心率，无量纲
     * @param M   平近点角，单位为弧度(rad)
     * @return 偏近点角E，单位为弧度(rad)
     */
    public static double keplerStart3(double ecc, double M) {
        double t34 = Math.pow(ecc, 2);
        double t35 = ecc * t34;
        double t33 = Math.cos(M);

        return M + (-0.5 * t35 + ecc + (t34 + 1.5 * t33 * t35) * t33) * Math.sin(M);
    }

    /**
     * 开普勒方程三阶误差估计。
     *
     * @param ecc 偏心率 [无量纲]
     * @param M   平近角 [rad]
     * @param x   偏近角过程值 [rad]
     * @return E_error 偏近角估计误差 [rad]
     */
    public static double eps3(double ecc, double M, double x) {
        double t1 = Math.cos(x);
        double t2 = -1 + ecc * t1;
        double t3 = Math.sin(x);
        double t4 = ecc * t3;
        double t5 = -x + t4 + M;
        double t6 = t5 / (0.5 * t5 * t4 / t2 + t2);

        return t5 / ((0.5 * t3 - 1 / 6.0 * t1 * t6) * ecc * t6 + t2);
    }
}
