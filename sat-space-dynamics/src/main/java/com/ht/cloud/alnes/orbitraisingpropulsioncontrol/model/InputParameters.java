package com.ht.cloud.alnes.orbitraisingpropulsioncontrol.model;

import com.ht.cloud.model.bo.KeplerianElements;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.OrekitUtil;
import com.ht.cloud.utils.date.AbsoluteDateUtil;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hipparchus.util.FastMath;
import org.orekit.errors.OrekitException;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.orbits.KeplerianOrbit;
import org.orekit.orbits.PositionAngleType;
import org.orekit.propagation.analytical.KeplerianPropagator;
import org.orekit.time.AbsoluteDate;
import org.orekit.utils.Constants;

import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud
 * @description: 定推进时长升轨控制规划入参
 * @author: JiachengLai
 * @create: 2024-09-23
 **/
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Data
public class InputParameters {

    /**
     * 基准时间（UTC+8）
     */
    private LocalDateTime baseTime = DateUtil.toLocalDateTime("2017-01-01 08:00:00");

    /**
     * 卫星代号
     * 符号：S
     * 示例：CS201
     */
    private String satelliteCode;

    /**
     * 卫星识别符
     * 符号：I
     * 示例：0x1234
     */
    private String satelliteIdentifier;

    /**
     * 规划起始时刻
     * 符号：t_{p0}
     * 单位：北京时间
     */
    private Long plannedStartTime;

    /**
     * 规划结束时刻
     * 符号：t_{pf}
     * 单位：北京时间
     */
    private Long plannedEndTime;

    /**
     * 规划参考坐标系
     * 符号：P_{p}
     * 值域：1（瞬时天球坐标系）、2（J2000）
     */
    private Integer plannedReferenceCoordinateSystem = 1;

    /**
     * 卫星质量
     * 符号：m_{s}
     * 单位：kg
     */
    private Double satelliteMass;

    /**
     * 推进剂质量
     * 符号：m_{p}
     * 单位：kg
     */
    private Double propellantMass;

    /**
     * 推力
     * 符号：F_{p}
     * 单位：N
     */
    private Double thrust;

    /**
     * 推进比冲
     * 符号：I_{sp}
     * 单位：s
     */
    private Double specificImpulse;

    /**
     * 推进模式切换提前时长
     * 符号：Δt_{p}
     * 单位：s
     */
    private Integer propulsionModeSwitchTime;

    /**
     * 单次推进设定时长
     * 符号：T_{p}
     * 单位：min
     */
    private Integer singlePropulsionDuration;

    /**
     * 参考轨道平根半长轴
     * 符号：a_{r}
     * 单位：km
     */
    private Double referenceSemiMajorAxis;

    /**
     * 目标轨道平根半长轴偏量
     * 符号：Δa_{r}
     * 单位：km
     */
    private Double targetSemiMajorAxisOffset;

    /**
     * 轨道参考坐标系
     * 符号：A
     * 值域：1（瞬时天球坐标系）、2（J2000）
     */
    private Integer orbitalReferenceCoordinateSystem = 1;

    /**
     * 轨道参数类型
     * 符号：P_{o}
     * 值域：1（平根）、2（瞬根）
     */
    private Integer orbitalParameterType = 1;

    /**
     * 轨道历元时刻
     * 符号：t_{o}
     * 单位：北京时间
     */
    private Long orbitalEpochTime;

    /**
     * 开普勒轨道六根数
     */
    private KeplerianElements keplerianElements;

    /**
     * 轨道半长轴
     * 符号：a
     * 单位：km
     */
    private Double orbitalSemiMajorAxis;

    /**
     * 轨道偏心率
     * 符号：e
     */
    private Double orbitalEccentricity;

    /**
     * 轨道倾角
     * 符号：i
     * 单位：°
     */
    private Double orbitalInclination;

    /**
     * 轨道近地点幅角
     * 符号：ω
     * 单位：°
     */
    private Double orbitalPerigeeArgument;

    /**
     * 轨道升交点赤经
     * 符号：Ω
     * 单位：°
     */
    private Double orbitalAscendingNodeLongitude;

    /**
     * 轨道平近点角
     * 符号：M
     * 单位：°
     */
    private Double orbitalTrueAnomaly;

    public void setKeplerianElements(KeplerianElements keplerianElements) {
        this.keplerianElements = keplerianElements;
        this.orbitalSemiMajorAxis = keplerianElements.getSemiMajorAxis() / 1000;
        this.orbitalEccentricity = keplerianElements.getEccentricity();
        this.orbitalInclination = FastMath.toDegrees(keplerianElements.getInclination());
        this.orbitalPerigeeArgument = FastMath.toDegrees(keplerianElements.getArgumentOfPerigee());
        this.orbitalAscendingNodeLongitude = FastMath.toDegrees(keplerianElements.getRightAscensionOfAscendingNode());
        this.orbitalTrueAnomaly = FastMath.toDegrees(keplerianElements.getMeanAnomaly());
    }

    public static double calculateMeanLatitudeAngularRate(InputParameters params) {
        try {
            // 设置Orekit数据
            OrekitUtil.init();


            // 创建GCRF惯性参考系
            Frame inertialFrame = FramesFactory.getGCRF();

            // 创建轨道
            double mu = Constants.WGS84_EARTH_MU; // 地球引力常数
            AbsoluteDate epoch = AbsoluteDateUtil.utc8ToAbsoluteDate(params.getBaseTime().plusSeconds(params.getOrbitalEpochTime()));

            KeplerianElements kep = params.getKeplerianElements();
            KeplerianOrbit initialOrbit = new KeplerianOrbit(kep.getSemiMajorAxis(),
                    kep.getEccentricity(),
                    kep.getInclination(),
                    kep.getArgumentOfPerigee(),
                    kep.getRightAscensionOfAscendingNode(),
                    kep.getMeanAnomaly(),
                    PositionAngleType.MEAN,
                    inertialFrame,
                    epoch,
                    mu);

            // 创建传播器
            KeplerianPropagator propagator = new KeplerianPropagator(initialOrbit);

            // 计算平均纬度幅角速率
            double period = initialOrbit.getKeplerianPeriod();
            KeplerianOrbit finalOrbit = (KeplerianOrbit) propagator.propagate(epoch.shiftedBy(period)).getOrbit();

            // 计算RAAN的变化
            double initialRAAN = initialOrbit.getRightAscensionOfAscendingNode();
            double finalRAAN = finalOrbit.getRightAscensionOfAscendingNode();
            double deltaRAAN = FastMath.abs(finalRAAN - initialRAAN);

            // 如果deltaRAAN接近2π，可能是因为跨过了0/2π边界，需要调整
            if (deltaRAAN > FastMath.PI) {
                deltaRAAN = 2 * FastMath.PI - deltaRAAN;
            }

            return deltaRAAN / period;
        } catch (OrekitException e) {
            e.printStackTrace();
            return Double.NaN;
        }
    }
}
