package com.ht.cloud.alnes.orbitraisingtiming.model;

import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.MathUtil;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hipparchus.util.FastMath;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description: 升轨时机规划遥测包
 * @author: JiachengLai
 * @create: 2024-09-21
 **/
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrbitRaisingTimingTelemetryPackage {

    /**
     * 规划类型
     * 原单位：十进制
     * 显示单位：编码显示
     * 0x01：人机交互
     * 0x02：实时自主
     * 0x03：外部调用
     */
    private String planningType;

    /**
     * 升轨时机组序
     * 原单位：十进制
     * 显示单位：十进制
     */
    private Integer orbitRaisingSequence;

    /**
     * 升轨起始时刻
     * 原单位：累积整数秒
     * 显示单位：北京时间
     * 参考起点：北京时间2017-1-1 8:0:0
     */
    private LocalDateTime orbitRaisingStartTime;

    /**
     * 升轨结束时刻
     * 原单位：累积整数秒
     * 显示单位：北京时间
     * 参考起点：北京时间2017-1-1 8:0:0
     */
    private LocalDateTime orbitRaisingEndTime;

    /**
     * 升轨速率
     * 原单位：m/s
     * 显示单位：km/天
     */
    private Double orbitRaisingRate;

    /**
     * 升轨时长
     * 原单位：秒
     * 显示单位：分钟
     */
    private Double orbitRaisingDuration;

    /**
     * 升轨结束时的相位偏差
     * 原单位：rad
     * 显示单位：度
     */
    private Double phaseDeviationAtEnd;

    /**
     * 升轨结束时升交点赤经偏差
     * 原单位：rad
     * 显示单位：度
     */
    private Double rightAscensionDeviationAtEnd;

    /**
     * 升轨起始时的半长轴
     * 原单位：m
     * 显示单位：km
     */
    private Double semiMajorAxisAtStart;

    /**
     * 升轨起始时的高度
     * 原单位：m
     * 显示单位：km
     */
    private Double altitudeAtStart;

    /**
     * 升轨起始时的偏心率
     * 原单位：无
     * 显示单位：无
     */
    private Double eccentricityAtStart;

    /**
     * 升轨起始时的轨道倾角
     * 原单位：rad
     * 显示单位：度
     */
    private Double inclinationAtStart;

    /**
     * 升轨起始时的纬度幅角
     * 原单位：rad
     * 显示单位：度
     */
    private Double argumentOfLatitudeAtStart;

    /**
     * 升轨起始时的升交点赤经
     * 原单位：rad
     * 显示单位：度
     */
    private Double rightAscensionOfAscendingNodeAtStart;

    /**
     * 升轨结束时的半长轴
     * 原单位：m
     * 显示单位：km
     */
    private Double semiMajorAxisAtEnd;

    /**
     * 升轨结束时的高度
     * 原单位：m
     * 显示单位：km
     */
    private Double altitudeAtEnd;

    /**
     * 升轨结束时的偏心率
     * 原单位：无
     * 显示单位：无
     */
    private Double eccentricityAtEnd;

    /**
     * 升轨结束时的轨道倾角
     * 原单位：rad
     * 显示单位：度
     */
    private Double inclinationAtEnd;

    /**
     * 升轨结束时的纬度幅角
     * 原单位：rad
     * 显示单位：度
     */
    private Double argumentOfLatitudeAtEnd;

    /**
     * 升轨结束时的升交点赤经
     * 原单位：rad
     * 显示单位：度
     */
    private Double rightAscensionOfAscendingNodeAtEnd;

    /**
     * 升轨结束时的参考纬度幅角
     * 原单位：rad
     * 显示单位：度
     */
    private Double referenceArgumentOfLatitudeAtEnd;

    /**
     * 升轨结束时的参考升交点赤经
     * 原单位：rad
     * 显示单位：度
     */
    private Double referenceRightAscensionAtEnd;

    /**
     * 静态方法，生成 3 个升轨遥测包
     *
     * @param inputParameters 人机交互入参
     * @return 生成的 3 个 OrbitRaisingTimingTelemetryPackage 对象
     */
    public static List<OrbitRaisingTimingTelemetryPackage> generateTelemetryPackages(InputParameters inputParameters) {
        /* 计算升轨时长 */
        // 获取参考轨道半长轴ar
        Double referenceSemiMajorAxis = inputParameters.getReferenceSemiMajorAxis();
        // 获取停泊轨道半长轴ap
        Double dockingSemiMajorAxis = inputParameters.getDockingSemiMajorAxis();
        // 获取升轨速率
        Double plannedOrbitalRate = inputParameters.getPlannedOrbitalRate();
        // 计算升轨时长Ta (秒)
        double orbitRaisingDurationInSeconds = (referenceSemiMajorAxis - dockingSemiMajorAxis) / plannedOrbitalRate;

        /* 计算参考轨道和停泊轨道平纬度幅角 */
        // 获取参考轨道的近地点幅角（ωr）和平近点角(Mr)
        Double referencePerigeeArgument = inputParameters.getReferencePerigeeArgument();
        Double referenceTrueAnomaly = inputParameters.getReferenceTrueAnomaly();
        // 获取停泊轨道的近地点幅角（ωp）和平近点角（Mp）
        Double dockingPerigeeArgument = inputParameters.getDockingPerigeeArgument();
        Double dockingTrueAnomaly = inputParameters.getDockingTrueAnomaly();
        // 计算参考轨道的平纬度幅角λr
        double referenceArgumentOfLatitude = referencePerigeeArgument + referenceTrueAnomaly;
        // 计算停泊轨道的平纬度幅角λp
        double dockingArgumentOfLatitude = dockingPerigeeArgument + dockingTrueAnomaly;

        /* 计算初始相位偏差 */
        // Δλe0 = mod(λp - λr, -2π)
        double initialPhaseOffset = MathUtil.modInNegativeRange(dockingArgumentOfLatitude - referenceArgumentOfLatitude, -2 * Math.PI);

        /* 计算参考轨道和停泊轨道的角速度 */
        // μ 为地球标准引力参数，单位为 m^3/s^2
        double mu = 3.986005e14;
        // 参考轨道角速度nr
        double referenceAngularVelocity = Math.sqrt(mu / Math.pow(referenceSemiMajorAxis, 3));
        // 停泊轨道角速度np
        double dockingAngularVelocity = Math.sqrt(mu / Math.pow(dockingSemiMajorAxis, 3));

        /* 计算参考轨道和停泊轨道半通径 */
        // 计算参考轨道的半通径 pr = ar * (1 - e_r^2)
        Double referenceEccentricity = inputParameters.getReferenceEccentricity();
        double referenceSemiLatusRectum = referenceSemiMajorAxis * (1 - Math.pow(referenceEccentricity, 2));
        // 计算停泊轨道的半通径 pp = ap * (1 - e_p^2)
        Double dockingEccentricity = inputParameters.getDockingEccentricity();
        double dockingSemiLatusRectum = dockingSemiMajorAxis * (1 - Math.pow(dockingEccentricity, 2));

        /* 计算参考轨道和停泊轨道平纬度幅角速率 */
        // 常量：J2 系数，地球赤道半径 Re
        final double J2 = 1.08263e-3;
        final double Re = 6378137;  // 地球赤道半径，单位为米
        // 计算参考轨道的平纬度幅角速率 λ̇r
        Double referenceInclination = inputParameters.getReferenceInclination();  // 参考轨道倾角
        double referenceLatitudeRate = referenceAngularVelocity *
                Math.sqrt(1 - Math.pow(referenceEccentricity, 2)) *
                (1 - (3.0 / 4.0) * J2 * Math.pow(Re / referenceSemiLatusRectum, 2) *
                        (1 - 3 * Math.pow(Math.cos(referenceInclination), 2)));
        // 计算停泊轨道的平纬度幅角速率 λ̇p
        Double dockingInclination = inputParameters.getDockingInclination();  // 停泊轨道倾角
        double dockingLatitudeRate = dockingAngularVelocity *
                Math.sqrt(1 - Math.pow(dockingEccentricity, 2)) *
                (1 - (3.0 / 4.0) * J2 * Math.pow(Re / dockingSemiLatusRectum, 2) *
                        (1 - 3 * Math.pow(Math.cos(dockingInclination), 2)));

        /* 计算停泊轨道相对参考轨道的平纬度幅角速率差 Δλ̇ = λ̇p - λ̇r */
        double latitudeRateDifference = dockingLatitudeRate - referenceLatitudeRate;

        /* 计算相对相位周期 Tr = 2π / Δλ̇ */
        double relativePhasePeriod = 2 * Math.PI / latitudeRateDifference;

        /* 计算升轨期间相位追击量 Δλa = 0.5 * Δλ̇ * Ta */
        double phaseChaseAmount = 0.5 * latitudeRateDifference * orbitRaisingDurationInSeconds;

        /* 计算即时时升轨结束时相对偏置目标相位的偏量 */
        // Δλef = mod((Δλa + Δλe0 - Δλp), 2π)
        // Δλa 是之前计算的 phaseChaseAmount
        // Δλe0 是 initialPhaseOffset
        // Δλp 对应 规划相位偏置字段
        Double plannedPhaseOffset = inputParameters.getPlannedPhaseOffset();
        double lambdaEf = MathUtil.modInPositiveRange(phaseChaseAmount + initialPhaseOffset - plannedPhaseOffset, 2 * Math.PI);

        /* 计算初始升交点赤经偏差 */
        // ΔΩe0 = mod(Ωp - Ωr, 2π)
        Double dockingAscendingNodeLongitude = inputParameters.getDockingAscendingNodeLongitude(); // Ωp
        Double referenceAscendingNodeLongitude = inputParameters.getReferenceAscendingNodeLongitude(); // Ωr
        // 计算初始升交点赤经偏差 ΔΩe0
        double deltaOmegaE0 = MathUtil.modInPositiveRange(dockingAscendingNodeLongitude - referenceAscendingNodeLongitude, 2 * Math.PI);

        /* 计算参考轨道和停泊轨道升交点进动速率 */
        // 计算参考轨道升交点进动速率 Ω̇r
        double referencePrecessionRate = -(3 * J2 / 2) * Math.pow(Re / referenceSemiLatusRectum, 2) * Math.cos(referenceInclination) * referenceAngularVelocity;
        // 计算停泊轨道升交点进动速率 Ω̇p
        double dockingPrecessionRate = -(3 * J2 / 2) * Math.pow(Re / dockingSemiLatusRectum, 2) * Math.cos(dockingInclination) * dockingAngularVelocity;

        /* 计算停泊轨道相对参考轨道的升交点进动速率 ΔΩ̇ = Ω̇p - Ω̇r */
        double precessionRateDifference = dockingPrecessionRate - referencePrecessionRate;

        /* 计算升交点相对进动量 ΔΩT = ΔΩ̇ * Tr */
        // Tr 是之前计算的相对相位周期 relativePhasePeriod
        double ascendingNodePrecessionDuringPhasePeriod = precessionRateDifference * relativePhasePeriod;

        /* 计算升轨期间升交点追击量 ΔΩa = 0.5 * ΔΩ̇ * Ta */
        // Ta 是之前计算的升轨时长 orbitRaisingDurationInSeconds
        double ascendingNodeChaseAmount = 0.5 * precessionRateDifference * orbitRaisingDurationInSeconds;

        /* 计算最近相位对准升轨结束时升交点偏量 */
        // ΔΩef = ΔΩe0 + ΔΩa + (1 - Δλef / (2π)) * ΔΩT
        // ΔΩe0 是初始升交点赤经偏差 deltaOmegaE0
        // ΔΩa 是升轨期间升交点追击量 ascendingNodeChaseAmount
        // ΔΩT 是相对相位周期内的升交点相对进动量 ascendingNodePrecessionDuringPhasePeriod
        // Δλef 是之前计算的 lambdaEf
        double omegaEf = deltaOmegaE0 + ascendingNodeChaseAmount + (1 - lambdaEf / (2 * Math.PI)) * ascendingNodePrecessionDuringPhasePeriod;

        /* 计算卫星在停泊轨道最短停泊周数𝑁𝑝𝑚𝑖𝑛 */
        double npMin;
        if (omegaEf <= -ascendingNodePrecessionDuringPhasePeriod) {
            // Npmin = 1 - Δλef / (2π)
            npMin = 1 - lambdaEf / (2 * Math.PI);
        } else {
            // Npmin = floor(ΔΩef / (-ΔΩT)) + (1 - Δλef / (2π))
            npMin = Math.floor(omegaEf / (-ascendingNodePrecessionDuringPhasePeriod)) + (1 - lambdaEf / (2 * Math.PI));
        }

        /* 计算 Npk = Npmin + k - 1，k 取 1, 2, 3 */
        List<OrbitRaisingTimingTelemetryPackage> telemetryPackages = new ArrayList<>();
        for (int k = 1; k <= 3; k++) {
            // 构造升轨时机规划遥测包对象
            OrbitRaisingTimingTelemetryPackageBuilder packageBuilder = OrbitRaisingTimingTelemetryPackage.builder();

            // 设置规划类型
            packageBuilder.planningType("人机交互");

            // 计算升轨时机序号， P(k,1) = k
            int P_k_1 = k;
            packageBuilder.orbitRaisingSequence(P_k_1);

            // 计算升轨起始时刻，P(k,2) = t0 + Npk * Tr
            // 原单位：s，显示单位：北京时间
            LocalDateTime baseTime = DateUtil.toLocalDateTime("2017-01-01 08:00:00");
            double Npk = npMin + k - 1;
            Long t0 = inputParameters.getOrbitalEpochTime();
            double P_k_2 = t0 + Npk * relativePhasePeriod;
            packageBuilder.orbitRaisingStartTime(baseTime.plusSeconds((long) P_k_2));

            // 计算升轨结束时刻，P(k,3) = P(k,2) + Ta
            // 原单位：s，显示单位：北京时间
            double P_k_3 = P_k_2 + orbitRaisingDurationInSeconds;
            packageBuilder.orbitRaisingEndTime(baseTime.plusSeconds((long) P_k_3));

            // 计算升轨速率，P(k,4) = 升轨速率
            // 原单位：m/s，显示单位：km/天
            double P_k_4 = plannedOrbitalRate;
            packageBuilder.orbitRaisingRate(P_k_4 * 86.4);

            // 计算升轨时长，P(k,5) = Ta
            // 原单位：s，显示单位：min
            double P_k_5 = orbitRaisingDurationInSeconds;
            packageBuilder.orbitRaisingDuration(P_k_5 / 60.0);

            // 计算计算升轨结束时相位偏差， P(k,6) = mod((Δλe0 + 0.5 * (2 * Npk * Tr + Ta) * (λ̇p - λ̇r)), -2π)
            // 原单位：rad，显示单位：deg
            double P_k_6 = MathUtil.modInNegativeRange(
                    initialPhaseOffset + 0.5 * (2 * Npk * relativePhasePeriod + orbitRaisingDurationInSeconds) * (dockingLatitudeRate - referenceLatitudeRate),
                    -2 * Math.PI
            );
            packageBuilder.phaseDeviationAtEnd(FastMath.toDegrees(P_k_6));

            // 计算升轨结束时升交点赤经偏差， P(k,7) = ΔΩe0 + Npk * Tr * ΔΩ̇ + ΔΩa
            // 原单位：rad，显示单位：deg
            double P_k_7 = deltaOmegaE0 + Npk * relativePhasePeriod * precessionRateDifference + ascendingNodeChaseAmount;
            packageBuilder.rightAscensionDeviationAtEnd(FastMath.toDegrees(P_k_7));

            // 计算升轨起始半长轴， P(k,8) = ap
            // 原单位：m，显示单位：km
            double P_k_8 = dockingSemiMajorAxis;
            packageBuilder.semiMajorAxisAtStart(P_k_8 / 1000.0); // 单位转换为 km

            // 计算升轨起始高度， P(k,9) = ap - Re
            // 原单位：m，显示单位：km
            double P_k_9 = dockingSemiMajorAxis - Re;
            packageBuilder.altitudeAtStart(P_k_9 / 1000.0); // 单位转换为 km

            // 计算升轨起始偏心率， P(k,10) = ep
            double P_k_10 = dockingEccentricity;
            packageBuilder.eccentricityAtStart(P_k_10);

            // 计算升轨起始倾角， P(k,11) = ip
            // 原单位：rad，显示单位：deg
            double P_k_11 = dockingInclination;
            packageBuilder.inclinationAtStart(FastMath.toDegrees(P_k_11));

            // 计算升轨起始纬度幅角， P(k,12) = mod((λp + Npk * Tr * λ̇p), 2π)
            // 原单位：rad，显示单位：deg
            double P_k_12 = MathUtil.modInPositiveRange(
                    dockingArgumentOfLatitude + Npk * relativePhasePeriod * dockingLatitudeRate,
                    2 * Math.PI
            );
            packageBuilder.argumentOfLatitudeAtStart(FastMath.toDegrees(P_k_12));

            // 计算升轨起始升交点赤经， P(k,13) = mod((Ωp + Npk * Tr * Ω̇p), 2π)
            // 原单位：rad，显示单位：deg
            double P_k_13 = MathUtil.modInPositiveRange(
                    dockingAscendingNodeLongitude + Npk * relativePhasePeriod * dockingPrecessionRate,
                    2 * Math.PI
            );
            packageBuilder.rightAscensionOfAscendingNodeAtStart(FastMath.toDegrees(P_k_13));

            // 计算升轨结束半长轴， P(k,14) = ar
            // 原单位：m，显示单位：km
            double P_k_14 = referenceSemiMajorAxis;
            packageBuilder.semiMajorAxisAtEnd(P_k_14 / 1000.0); // 单位转换为 km

            // 计算升轨结束高度， P(k,15) = ar - Re
            // 原单位：m，显示单位：km
            double P_k_15 = referenceSemiMajorAxis - Re;
            packageBuilder.altitudeAtEnd(P_k_15 / 1000.0); // 单位转换为 km

            // 计算升轨结束偏心率， P(k,16) = er
            double P_k_16 = referenceEccentricity;
            packageBuilder.eccentricityAtEnd(P_k_16);

            // 计算升轨结束倾角， P(k,17) = ir
            // 原单位：rad，显示单位：deg
            double P_k_17 = referenceInclination;
            packageBuilder.inclinationAtEnd(FastMath.toDegrees(P_k_17));

            // 计算升轨结束纬度幅角， P(k,18) = mod((λp + Npk * Tr * λ̇p + 0.5 * (λ̇p + λ̇r)Ta), 2π)
            // 原单位：rad，显示单位：deg
            double P_k_18 = MathUtil.modInPositiveRange(
                    dockingArgumentOfLatitude + Npk * relativePhasePeriod * dockingLatitudeRate +
                            0.5 * (dockingLatitudeRate + referenceLatitudeRate) * orbitRaisingDurationInSeconds,
                    2 * Math.PI
            );
            packageBuilder.argumentOfLatitudeAtEnd(FastMath.toDegrees(P_k_18));

            // 计算升轨结束升交点赤经， P(k,19) = mod((Ωp + Npk * Tr * Ω̇p + 0.5 * (Ω̇p + Ω̇r)Ta), 2π)
            // 原单位：rad，显示单位：deg
            double P_k_19 = MathUtil.modInPositiveRange(
                    dockingAscendingNodeLongitude + Npk * relativePhasePeriod * dockingPrecessionRate +
                            0.5 * (dockingPrecessionRate + referencePrecessionRate) * orbitRaisingDurationInSeconds,
                    2 * Math.PI
            );
            packageBuilder.rightAscensionOfAscendingNodeAtEnd(FastMath.toDegrees(P_k_19));

            // 计算升轨结束参考纬度幅角， P(k,20) = mod((λr + Npk * Tr + Ta)λ̇r, 2π)
            // 原单位：rad，显示单位：deg
            double P_k_20 = MathUtil.modInPositiveRange(
                    referenceArgumentOfLatitude + (Npk * relativePhasePeriod + orbitRaisingDurationInSeconds) * referenceLatitudeRate,
                    2 * Math.PI
            );
            packageBuilder.referenceArgumentOfLatitudeAtEnd(FastMath.toDegrees(P_k_20));

            // 计算升轨结束参考升交点赤经， P(k,21) = mod((Ωr + (Npk * Tr + Ta)Ω̇r), 2π)
            // 原单位：rad，显示单位：deg
            double P_k_21 = MathUtil.modInPositiveRange(
                    referenceAscendingNodeLongitude + (Npk * relativePhasePeriod + orbitRaisingDurationInSeconds) * referencePrecessionRate,
                    2 * Math.PI
            );
            packageBuilder.referenceRightAscensionAtEnd(FastMath.toDegrees(P_k_21));

            // 将升轨时机规划遥测包对象加入List
            telemetryPackages.add(packageBuilder.build());
        }

        return telemetryPackages;
    }
}
