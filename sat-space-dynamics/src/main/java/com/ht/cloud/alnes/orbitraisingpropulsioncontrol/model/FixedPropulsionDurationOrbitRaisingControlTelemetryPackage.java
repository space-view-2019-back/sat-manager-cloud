package com.ht.cloud.alnes.orbitraisingpropulsioncontrol.model;

import com.ht.cloud.utils.AnomalyConverter;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.MathUtil;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description: 定推进时长升轨控制规划遥测包
 * @author: JiachengLai
 * @create: 2024-09-23
 **/
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FixedPropulsionDurationOrbitRaisingControlTelemetryPackage {
    /**
     * 规划类型码
     * 显示格式：按编码显示汉字
     */
    private String planningTypeCode;

    /**
     * 轨道圈次序号
     * 显示格式：十进制显示
     */
    private Integer orbitCircleSequenceNumber;

    /**
     * 推进模式切换时刻
     * 原单位：累积整数秒
     * 显示单位：北京时间
     */
    private LocalDateTime propulsionModeSwitchTime;

    /**
     * 推进起始时刻
     * 原单位：累积整数秒
     * 显示单位：北京时间
     */
    private LocalDateTime propulsionStartTime;

    /**
     * 推进结束时刻
     * 原单位：累积整数秒
     * 显示单位：北京时间
     */
    private LocalDateTime propulsionEndTime;

    /**
     * 推进工作时长
     * 原单位：秒
     * 显示单位：分钟
     */
    private Double propulsionDuration;

    /**
     * 远地点时刻
     * 原单位：累积整数秒
     * 显示单位：北京时间
     */
    private Double apogeeTime;

    /**
     * 升轨量
     * 原单位：m
     * 显示单位：m
     */
    private Double orbitRaisingAmount;

    /**
     * 推进剂消耗量
     * 原单位：kg
     * 显示单位：kg
     */
    private Double propellantConsumption;

    /**
     * 推进比冲
     * 原单位：s
     * 显示单位：s
     */
    private Double specificImpulse;

    /**
     * 卫星干重
     * 原单位：kg
     * 显示单位：kg
     */
    private Double satelliteDryMass;

    /**
     * 卫星初重
     * 原单位：kg
     * 显示单位：kg
     */
    private Double satelliteInitialMass;

    /**
     * 卫星末重
     * 原单位：kg
     * 显示单位：kg
     */
    private Double satelliteFinalMass;

    /**
     * 推进剂初重
     * 原单位：kg
     * 显示单位：kg
     */
    private Double propellantInitialMass;

    /**
     * 推进剂末重
     * 原单位：kg
     * 显示单位：kg
     */
    private Double propellantFinalMass;

    /**
     * 轨道半长轴初值
     * 原单位：m
     * 显示单位：km
     */
    private Double initialSemiMajorAxis;

    /**
     * 轨道半长轴末值
     * 原单位：m
     * 显示单位：km
     */
    private Double finalSemiMajorAxis;

    /**
     * 轨道高度初值
     * 原单位：m
     * 显示单位：km
     */
    private Double initialOrbitAltitude;

    /**
     * 轨道高度末值
     * 原单位：m
     * 显示单位：km
     */
    private Double finalOrbitAltitude;

    /**
     * 根据输入参数计算并生成遥测包
     */
    public static List<FixedPropulsionDurationOrbitRaisingControlTelemetryPackage> generateTelemetryPackages(InputParameters inputParameters) {
        /* 1）计算轨道角速度 */
        // μ 为地球标准引力参数，单位为 m^3/s^2
        double mu = 3.986005e14;
        // 平根半长轴 a，单位 m
        double semiMajorAxis = inputParameters.getKeplerianElements().getSemiMajorAxis();
        // 计算轨道角速度n = sqrt(μ / a^3)
        double orbitalAngularVelocity = Math.sqrt(mu / Math.pow(semiMajorAxis, 3));

        /* 2）计算轨道周期 */
        // T = 2π / n
        double orbitalPeriod = 2 * Math.PI / orbitalAngularVelocity;


        /* 3）计算单次变轨参考速度增量 */
        // 获取推力 F_p
        double thrust = inputParameters.getThrust();
        // 获取单次推进时长 T_p，单位转换为秒
        double propulsionDuration = inputParameters.getSinglePropulsionDuration() * 60;
        // 获取卫星质量 m_s
        double satelliteMass = inputParameters.getSatelliteMass();
        // ΔV = F_p * T_p / m_s
        double deltaV = thrust * propulsionDuration / satelliteMass;

        /* 4）计算单次变轨参考半长轴增量 */
        // Δa_p = 2 * ΔV / n
        double deltaSemiMajorAxis = 2 * deltaV / orbitalAngularVelocity;
        /* 5）计算需要变轨的总次数Na */
        // 获取参考轨道半长轴 a_r
        double referenceSemiMajorAxis = inputParameters.getReferenceSemiMajorAxis() * 1000;  // a_r
        // 获取目标轨道半长轴偏量 Δa_r
        double targetSemiMajorAxisOffset = inputParameters.getTargetSemiMajorAxisOffset() * 1000;  // Δa_r
        // 计算总变轨次数 N_a = floor((a_r + Δa_r - a) / Δa_p)
        double initialSemiMajorAxis = inputParameters.getKeplerianElements().getSemiMajorAxis();
        double totalManeuvers = Math.floor((referenceSemiMajorAxis + targetSemiMajorAxisOffset - initialSemiMajorAxis) / deltaSemiMajorAxis);
        // 检查 N_a 是否小于 0
        if (totalManeuvers < 0) {
            totalManeuvers = 0;
        } else if (totalManeuvers == 0) {
            // 变轨次数为 0，无需继续计算
            return null;
        } else {
            // 确保至少进行 1 次变轨
            totalManeuvers = Math.max(1, totalManeuvers);
        }

        /* 3）计算轨道半通径 */
        // 获取偏心率 e
        double eccentricity = inputParameters.getKeplerianElements().getEccentricity();
        // p = a(1 - e^2)
        double semiLatusRectum = semiMajorAxis * (1 - Math.pow(eccentricity, 2));

        /* 计算轨道平均纬度幅角速率 */
        // J2 为地球的二阶带谐引力系数，典型值为 1.08263e-3
        final double J2 = 1.08263e-3;
        // Re 为地球半径，单位为 m，典型值为 6378.137 km
        final double Re = 6378.137 * 1000;

        // 轨道倾角 i，单位为弧度
        double inclination = inputParameters.getKeplerianElements().getInclination();
        // λ点的计算公式：
        // λ = (1 - 3 * J2 / 4 * (Re / p)^2 * sqrt(1 - e^2) * (1 - 3 * cos^2(i))) * n

        double term1 = 1 - 3 * J2 / 4 * Math.pow(Re / semiLatusRectum, 2);
        double term2 = Math.sqrt(1 - Math.pow(eccentricity, 2));
        double term3 = 1 - 3 * Math.pow(Math.cos(inclination), 2);
        double averageLatitudeAngularVelocity = term1 * term2 * term3 * orbitalAngularVelocity;

        double v = InputParameters.calculateMeanLatitudeAngularRate(inputParameters);

        /* 计算轨道近地点幅角速率,TODO：这里的i0和n哪来的？ */
        // TODO：计算n时a使用平根
        // TODO：i使用平根
        // ω点的计算公式：
        // ω = - (3 * J2 / 4) * (Re / p)^2 * (1 - 5 * cos^2(i)) * n
        term1 = -3 * J2 / 4 * Math.pow(Re / semiLatusRectum, 2);


        // 平根转瞬根
        double anoInclination = AnomalyConverter.meanToTrueAnomaly(inclination, eccentricity);
        double anoOrbitalAngularVelocity = AnomalyConverter.meanToTrueAnomaly(orbitalAngularVelocity, eccentricity);

        term2 = 1 - 5 * Math.pow(Math.cos(anoInclination), 2);
        double periapsisAngularVelocity = term1 * term2 * anoOrbitalAngularVelocity;


        /* 计算单次变轨推进剂消耗量 */
        // 获取比冲 I_sp
        double specificImpulse = inputParameters.getSpecificImpulse();
        // 地球重力加速度 g，g 取典型值 9.80665 m/s^2
        double g = 9.80665;
        // Δm_p = F_p * T_p / (I_sp * g)
        double deltaPropellantMass = thrust * propulsionDuration / (specificImpulse * g);

        /* 计算起始时刻平均纬度幅角 */
        // 获取轨道平近点角 M
        double orbitalTrueAnomaly = inputParameters.getKeplerianElements().getMeanAnomaly();
        // 轨道历元时刻 t_o
        double orbitalEpochTime = inputParameters.getOrbitalEpochTime();
        // 规划起始时刻 t_p0
        double plannedStartTime = inputParameters.getPlannedStartTime();
        // λ_p0 = mod((ω + M + λ点 * (t_p0 - t_o)), 2π)
        double lambda_p0 = MathUtil.modInPositiveRange((periapsisAngularVelocity + orbitalTrueAnomaly + averageLatitudeAngularVelocity * (plannedStartTime - orbitalEpochTime)), 2 * Math.PI);

        /* 计算起始时刻远地点幅角 */
        // φ_p0 = mod((ω + ω点 * (t_p0 - t_o) + π), 2π)
        double phi_p0 = MathUtil.modInPositiveRange((periapsisAngularVelocity + periapsisAngularVelocity * (plannedStartTime - orbitalEpochTime) + Math.PI), 2 * Math.PI);

        /* 计算起始时刻远地点角距 */
        // θ_p0 = mod((φ_p0 - λ_p0), 2π)
        double theta_p0 = MathUtil.modInPositiveRange((phi_p0 - lambda_p0), 2 * Math.PI);

        /* 计算首次远地点时刻 */
        // t_a1 = t_p0 + (θ_p0 / (2π)) * T
        double firstApogeeTime = plannedStartTime + (theta_p0 / (2 * Math.PI)) * orbitalPeriod;

        /* 计算变轨圈数 */
        // 规划结束时刻 t_pf
        double plannedEndTime = inputParameters.getPlannedEndTime();
        // N_p = floor((t_pf - t_a1) / T) + 1
        double maneuverCount = Math.floor((plannedEndTime - firstApogeeTime) / orbitalPeriod) + 1;

        /* 检查 N_p 是否大于 N_a */
        if (maneuverCount > totalManeuvers) {
            // N_p 是否大于 N_a，则Np=Na
            maneuverCount = totalManeuvers;
        }

        /* 生成返回的List */
        List<FixedPropulsionDurationOrbitRaisingControlTelemetryPackage> telemetryPackages = new ArrayList<>();
        for (int k = 1; k <= maneuverCount; k++) {
            FixedPropulsionDurationOrbitRaisingControlTelemetryPackage telemetryPackage = new FixedPropulsionDurationOrbitRaisingControlTelemetryPackage();

            // 设置规划类型
            telemetryPackage.setPlanningTypeCode("人机交互");

            /* P(k,1) = k */
            telemetryPackage.setOrbitCircleSequenceNumber(k);

            /* P(k,2) = floor(t_ak - 0.5T_p - Δt_p) */
            // 计算baseTime
            LocalDateTime baseTime = DateUtil.toLocalDateTime("2017-01-01 08:00:00");
            // 计算第 k 次远地点时刻 t_ak TODO：如果则计算第2至 的远地点时刻，这里没看懂
            double ta_k = firstApogeeTime + (k - 1) * orbitalPeriod;
            long switchTime = (long) Math.floor(ta_k - 0.5 * propulsionDuration - inputParameters.getPropulsionModeSwitchTime());
            telemetryPackage.setPropulsionModeSwitchTime(baseTime.plusSeconds(switchTime));

            /* P(k,3) = floor(t_ak - 0.5T_p) */
            long startTime = (long) Math.floor(ta_k - 0.5 * propulsionDuration);
            telemetryPackage.setPropulsionStartTime(baseTime.plusSeconds(startTime));

            /* P(k,4) = floor(P(k,3) + T_p) */
            long endTime = (long) Math.floor(startTime + propulsionDuration);
            telemetryPackage.setPropulsionEndTime(baseTime.plusSeconds(endTime));

            /* P(k,5) = P(k,4) - P(k,3) */
            long propulsionDurationSec = (endTime - startTime);
            telemetryPackage.setPropulsionDuration(propulsionDurationSec / 60.0);

            /* P(k,6) = t_ak */
            telemetryPackage.setApogeeTime(ta_k);

            /* P(k,7) = m_s / (m_s - (k - 0.5)Δm_p) * Δa_p */
            double deltaMass_k = (k - 0.5) * deltaPropellantMass;
            double deltaAltitude = satelliteMass / (satelliteMass - deltaMass_k) * deltaSemiMajorAxis;
            telemetryPackage.setOrbitRaisingAmount(deltaAltitude);

            /* P(k,8) = Δm_p */
            telemetryPackage.setPropellantConsumption(deltaPropellantMass);

            /* P(k,9) = I_sp */
            telemetryPackage.setSpecificImpulse(specificImpulse);

            /* P(k,10) = m_s - m_p */
            telemetryPackage.setSatelliteDryMass(satelliteMass - inputParameters.getPropellantMass());

            /* P(k,11) = m_s */
            telemetryPackage.setSatelliteInitialMass(satelliteMass);

            /* P(k,12) = m_s - k * Δm_p */
            double finalSatelliteMass = satelliteMass - k * deltaPropellantMass;
            telemetryPackage.setSatelliteFinalMass(finalSatelliteMass);

            /* P(k,13) = m_p - (k - 1)Δm_p */
            double initialPropellantMass_k = inputParameters.getPropellantMass() - (k - 1) * deltaPropellantMass;
            telemetryPackage.setPropellantInitialMass(initialPropellantMass_k);

            /* P(k,14) = m_p - k * Δm_p */
            double finalPropellantMass_k = inputParameters.getPropellantMass() - k * deltaPropellantMass;
            telemetryPackage.setPropellantFinalMass(finalPropellantMass_k);

            /* P(k,15) = a (k = 1) */
            if (k == 1) {
                telemetryPackage.setInitialSemiMajorAxis(inputParameters.getKeplerianElements().getSemiMajorAxis());
            } else {
                /* P(k,15) = P(k-1,16) (k > 1) */
                telemetryPackage.setInitialSemiMajorAxis(telemetryPackages.getLast().getFinalSemiMajorAxis());
            }

            /* P(k,16) = P(k,15) + P(k,7) */
            telemetryPackage.setFinalSemiMajorAxis(telemetryPackage.getInitialSemiMajorAxis() + telemetryPackage.getOrbitRaisingAmount());

            /* P(k,17) = P(k,15) - Re */
            telemetryPackage.setInitialOrbitAltitude(telemetryPackage.getInitialSemiMajorAxis() - Re);

            /* P(k,18) = P(k,16) - Re */
            telemetryPackage.setFinalOrbitAltitude(telemetryPackage.getFinalSemiMajorAxis() - Re);

            telemetryPackages.add(telemetryPackage);
        }

        return telemetryPackages;
    }
}
