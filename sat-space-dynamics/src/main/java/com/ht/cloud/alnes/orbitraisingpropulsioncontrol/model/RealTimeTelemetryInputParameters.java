package com.ht.cloud.alnes.orbitraisingpropulsioncontrol.model;

import com.ht.cloud.model.bo.gnss.GnssPvtData;
import com.ht.cloud.model.entity.BStation;
import lombok.Builder;
import lombok.Data;

/**
 * @program: sat-manager-cloud
 * @description: 定推进时长升轨控制规划中基于实时遥测自主规划的入参
 * @author: JiachengLai
 * @create: 2024-10-15
 **/
@Data
@Builder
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
     */
    private Double satelliteMass;

    /**
     * 推进剂质量 (符号: m_p)
     * 单位: kg
     */
    private Double propellantMass;

    /**
     * 推力 (符号: F_p)
     * 单位: mN
     */
    private Double thrust;

    /**
     * 推进比冲 (符号: I_sp)
     * 单位: s
     */
    private Double specificImpulse;

    /**
     * 推进模式切换提前时长 (符号: Δt_p)
     * 单位: s
     */
    private Integer propulsionModeSwitchTime;

    /**
     * 单次推进设定时长 (符号: T_p)
     * 单位: min
     */
    private Integer singlePropulsionDuration;

    /**
     * 参考轨道平根半长轴 (符号: a_r)
     * 单位: km
     */
    private Double referenceSemiMajorAxis;

    /**
     * 目标轨道半长轴偏量 (符号: Δa_r)
     * 单位: km
     */
    private Double targetSemiMajorAxisOffset;

    /**
     * 测控站名称
     */
    private String groundName;

    /**
     * 测控站经度 (符号: λ)
     * 单位: °
     */
    private Double groundStationLongitude;

    /**
     * 测控站纬度 (符号: Φ)
     * 单位: °
     */
    private Double groundStationLatitude;

    /**
     * 测控站高程 (符号: h)
     * 单位: m
     */
    private Double groundStationAltitude;

    /**
     * 测控站最低仰角 (符号: α)
     * 单位: °
     */
    private Double groundMinElevationAngle;

    /**
     * 测控站最短可见时长 (符号: t_min)
     * 单位: min
     */
    private Integer groundMinVisibleTime;

    /**
     * 规划参考测控周期数 (符号: N_p)
     * 单位: 次
     */
    private Integer planningControlCycleCount;

    /**
     * 规划起始参考测控弧段 (符号: Q_p0)
     * 单位: 圈
     */
    private Integer initialControlSegment;

    /**
     * 规划起始时间延后量 (符号: Δt_0)
     * 单位: min
     */
    private Integer initialTimeDelay;

    /**
     * 规划结束参考测控弧段 (符号: Q_pf)
     * 单位: 圈
     */
    private Integer finalControlSegment;

    /**
     * 规划结束时间提前量 (符号: Δt_f)
     * 单位: min
     */
    private Integer finalTimeAdvance;

    /**
     * 规划参考坐标系 (符号: P_p)
     * 1: 瞬时天球坐标系, 2: J2000
     */
    private Integer referenceCoordinateSystem;

    /**
     * 获取 BStation 对象。
     * 此方法将当前对象的地面站经度、纬度、海拔、最小俯仰角和名称设置到一个新的 BStation 对象中，并返回该对象。
     *
     * @return 返回一个包含地面站信息的 BStation 对象
     */
    public BStation getBStation() {
        BStation station = new BStation();
        station.setLongitude(this.groundStationLongitude);
        station.setLatitude(this.getGroundStationLatitude());
        station.setAltitude(this.groundStationAltitude);
        station.setMinElevation(this.groundMinElevationAngle);
        station.setName(this.groundName);
        return station;
    }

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
