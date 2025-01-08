package com.ht.cloud.alnes.orbitraisingpropulsioncontrol.model;

import com.ht.cloud.model.bo.gnss.GnssPvtData;
import lombok.Data;

/**
 * @program: sat-manager-cloud
 * @description: 定推进时长升轨控制规划中基于实时遥测自主规划的入参
 * @author: JiachengLai
 * @create: 2024-10-15
 **/
@Data
public class RealTimeTelemetryInputParameters {
    /**
     * 卫星代号 (符号: S)
     * 示例: CS201
     */
    private String satelliteCode;

    /**
     * 卫星识别符 (符号: I)
     * 示例: 0x1234
     */
    private String satelliteIdentifier;

    /**
     * 卫星重量 (符号: m_s)
     * 单位: kg
     * 默认值: 138
     */
    private Double satelliteMass = 138.0;

    /**
     * 推进剂质量 (符号: m_p)
     * 单位: kg
     * 默认值: 3.8
     */
    private Double propellantMass = 3.8;

    /**
     * 推力 (符号: F_p)
     * 单位: mN
     * 默认值: 9
     */
    private Double thrust = 9.0;

    /**
     * 推进比冲 (符号: I_sp)
     * 单位: s
     * 默认值: 1250
     */
    private Double specificImpulse = 1250.0;

    /**
     * 推进模式切换提前时长 (符号: Δt_p)
     * 单位: s
     * 默认值: 300
     */
    private Integer propulsionModeSwitchTime = 300;

    /**
     * 单次推进设定时长 (符号: T_p)
     * 单位: min
     * 默认值: 30
     */
    private Integer singlePropulsionDuration = 30;

    /**
     * 参考轨道平根半长轴 (符号: a_r)
     * 单位: km
     */
    private Double referenceSemiMajorAxis = 7353.137;

    /**
     * 目标轨道半长轴偏量 (符号: Δa_r)
     * 单位: km
     * 默认值: -0.5
     */
    private Double targetSemiMajorAxisOffset = -0.5;

    /**
     * 测控站经度 (符号: λ)
     * 单位: °
     * 默认值: 117.33 (济南站)
     */
    private Double groundStationLongitude = 117.33;

    /**
     * 测控站纬度 (符号: Φ)
     * 单位: °
     * 默认值: 36.62
     */
    private Double groundStationLatitude = 36.62;

    /**
     * 测控站高程 (符号: h)
     * 单位: m
     * 默认值: 290
     */
    private Integer groundStationAltitude = 290;

    /**
     * 测控站最低仰角 (符号: α)
     * 单位: °
     * 默认值: 5
     */
    private Integer minimumElevationAngle = 5;

    /**
     * 测控站最短可见时长 (符号: t_min)
     * 单位: min
     * 默认值: 4
     */
    private Integer minimumVisibleTime = 4;

    /**
     * 规划参考测控周期数 (符号: N_p)
     * 单位: 次
     * 默认值: 1
     */
    private Integer planningControlCycleCount = 1;

    /**
     * 规划起始参考测控弧段 (符号: Q_p0)
     * 单位: 圈
     * 默认值: 1
     */
    private Integer initialControlSegment = 1;

    /**
     * 规划起始时间延后量 (符号: Δt_0)
     * 单位: min
     * 默认值: 20
     */
    private Integer initialTimeDelay = 20;

    /**
     * 规划结束参考测控弧段 (符号: Q_pf)
     * 单位: 圈
     * 默认值: 1
     */
    private Integer finalControlSegment = 1;

    /**
     * 规划结束时间提前量 (符号: Δt_f)
     * 单位: min
     * 默认值: 20
     */
    private Integer finalTimeAdvance = 20;

    /**
     * 规划参考坐标系 (符号: P_p)
     * 1: 瞬时天球坐标系, 2: J2000
     * 默认值: 1
     */
    private Integer referenceCoordinateSystem = 1;

    /* TODO：这个方法还要完善，将GNSS数据信息使用的逻辑放进来 */
    public InputParameters convertToInputParameters(GnssPvtData gnssPvtData) {
        return InputParameters.builder()
                .satelliteCode(this.satelliteCode)
                .satelliteIdentifier(this.satelliteIdentifier)
                .satelliteMass(this.satelliteMass)
                .propellantMass(this.propellantMass)
                .thrust(this.thrust)
                .specificImpulse(this.specificImpulse)
                .propulsionModeSwitchTime(this.propulsionModeSwitchTime)
                .singlePropulsionDuration(this.singlePropulsionDuration)
                .referenceSemiMajorAxis(this.referenceSemiMajorAxis)
                .targetSemiMajorAxisOffset(this.targetSemiMajorAxisOffset)
                .build();
    }
}
