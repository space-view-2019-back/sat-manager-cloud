package com.ht.cloud.alnes.orbitraisingtiming.model;

import lombok.Data;

/**
 * @program: sat-manager-cloud
 * @description: 升轨时机规划输入参数
 * @author: JiachengLai
 * @create: 2024-09-20
 **/
@Data
public class InputParameters {
    /**
     * 卫星代号
     * 符号：S
     * 示例：CS201
     */
    private String satelliteCode;

    /**
     * 卫星识别符，
     * 符号：I
     * 示例：0x1234
     */
    private String satelliteIdentifier;

    /**
     * 规划升轨速率
     * 符号：\dot{a}
     * 单位：km/day
     */
    private Double plannedOrbitalRate;

    /**
     * 规划相位偏置
     * 符号：Δλ_{p}
     * 单位：°
     */
    private Double plannedPhaseOffset;

    /**
     * 规划参考坐标系
     * 符号：P_{p}
     * 值域：1（瞬时天球坐标系）、2（J2000）
     * 默认值：1
     */
    private Integer plannedReferenceCoordinateSystem = 1;

    /**
     * 轨道参考坐标系
     * 符号：A
     * 值域：1（瞬时天球坐标系）、2（J2000）
     * 默认值：1
     */
    private Integer orbitalReferenceCoordinateSystem = 1;

    /**
     * 轨道参数类型
     * 符号：P_{o}
     * 值域：1（平根）、2（瞬根）
     * 默认值：1
     */
    private Integer orbitalParameterType = 1;

    /**
     * 轨道历元时刻
     * 符号：t_{o}
     * 单位：北京时间
     */
    private Long orbitalEpochTime;

    /**
     * 参考轨道半长轴
     * 符号：a_{r}
     * 单位：km
     */
    private Double referenceSemiMajorAxis;

    /**
     * 参考轨道偏心率
     * 符号：e_{r}
     */
    private Double referenceEccentricity;

    /**
     * 参考轨道倾角
     * 符号：i_{r}
     * 单位：°
     */
    private Double referenceInclination;

    /**
     * 参考轨道近地点幅角
     * 符号：ω_{r}
     * 单位：°
     */
    private Double referencePerigeeArgument;

    /**
     * 参考轨道升交点赤经
     * 符号：Ω_{r}
     * 单位：°
     */
    private Double referenceAscendingNodeLongitude;

    /**
     * 参考轨道平近点角
     * 符号：M_{r}
     * 单位：°
     */
    private Double referenceTrueAnomaly;

    /**
     * 停泊轨道半长轴
     * 符号：a_{p}
     * 单位：km
     */
    private Double dockingSemiMajorAxis;

    /**
     * 停泊轨道偏心率
     * 符号：e_{p}
     * 单位：无
     */
    private Double dockingEccentricity;

    /**
     * 停泊轨道倾角
     * 符号：i_{p}
     * 单位：°
     */
    private Double dockingInclination;

    /**
     * 停泊轨道近地点幅角
     * 符号：ω_{p}
     * 单位：°
     */
    private Double dockingPerigeeArgument;

    /**
     * 停泊轨道升交点赤经
     * 符号：Ω_{p}
     * 单位：°
     */
    private Double dockingAscendingNodeLongitude;

    /**
     * 停泊轨道平近点角
     * 符号：M_{p}
     * 单位：°
     */
    private Double dockingTrueAnomaly;
}
