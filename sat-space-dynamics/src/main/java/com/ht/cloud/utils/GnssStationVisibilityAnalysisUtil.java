package com.ht.cloud.utils;

import com.ht.cloud.model.bo.geo.StationVisibilityResult;
import com.ht.cloud.model.bo.gnss.GnssPvtData;
import com.ht.cloud.model.entity.BStation;
import com.ht.cloud.utils.date.AbsoluteDateUtil;
import lombok.extern.slf4j.Slf4j;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.hipparchus.ode.nonstiff.DormandPrince853Integrator;
import org.hipparchus.util.FastMath;
import org.orekit.bodies.BodyShape;
import org.orekit.bodies.GeodeticPoint;
import org.orekit.forces.gravity.HolmesFeatherstoneAttractionModel;
import org.orekit.forces.gravity.potential.GravityFieldFactory;
import org.orekit.forces.gravity.potential.NormalizedSphericalHarmonicsProvider;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.frames.TopocentricFrame;
import org.orekit.orbits.CartesianOrbit;
import org.orekit.orbits.Orbit;
import org.orekit.propagation.SpacecraftState;
import org.orekit.propagation.numerical.NumericalPropagator;
import org.orekit.propagation.sampling.OrekitStepHandler;
import org.orekit.propagation.sampling.OrekitStepInterpolator;
import org.orekit.time.AbsoluteDate;
import org.orekit.utils.Constants;
import org.orekit.utils.IERSConventions;
import org.orekit.utils.PVCoordinates;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2024-10-16
 **/
@Slf4j
public class GnssStationVisibilityAnalysisUtil {
    /**
     * 基于GNSS数据进行地面站可见性分析
     *
     * @param gnssPvtData GNSS数据（包含位置、速度和时间信息）
     * @param station     地面站信息
     * @param startTime   可见性分析开始时间（UTC+8）
     * @param endTime     可见性分析结束时间（UTC+8）
     * @return 可见性分析结果列表
     */
    public static List<StationVisibilityResult> analyseWithGnss(GnssPvtData gnssPvtData, BStation station, LocalDateTime startTime, LocalDateTime endTime) {
        /* 初始化结果列表 */
        List<StationVisibilityResult> visibilityResults = new ArrayList<>();

        try {
            /* 1. 输出入参信息 */
            log.info("开始可见性分析. 起始时间: {}, 结束时间: {}", startTime, endTime);
            log.info("地面站信息: 名称 = {}, 经度 = {}, 纬度 = {}, 高度 = {}, 最小仰角 = {}",
                    station.getName(), station.getLongitude(), station.getLatitude(), station.getAltitude(), station.getMinElevation());
            log.info("GNSS数据: 时间 = {}, 位置 = [{}, {}, {}], 速度 = [{}, {}, {}]",
                    gnssPvtData.getGnssTime(), gnssPvtData.getPositionX(), gnssPvtData.getPositionY(), gnssPvtData.getPositionZ(),
                    gnssPvtData.getVelocityX(), gnssPvtData.getVelocityY(), gnssPvtData.getVelocityZ());

            /* 2. 设置时间范围 */
            AbsoluteDate startDate = AbsoluteDateUtil.utc8ToAbsoluteDate(startTime);
            AbsoluteDate endDate = AbsoluteDateUtil.utc8ToAbsoluteDate(endTime);
            AbsoluteDate gnssDate = AbsoluteDateUtil.utc8ToAbsoluteDate(gnssPvtData.getGnssTime());

            /* 3. 设置参考框架 */
            Frame ecef = FramesFactory.getITRF(IERSConventions.IERS_2010, true);
            Frame inertialFrame = FramesFactory.getEME2000();

            /* 4. 创建地球模型 */
            BodyShape earth = OrekitUtil.getSimpleEopEarthModel();

            /* 5. 设置地面站 */
            GeodeticPoint stationPoint = OrekitUtil.buildGeodeticPointByDeg(station.getLatitude(), station.getLongitude(), station.getAltitude());
            TopocentricFrame stationFrame = new TopocentricFrame(earth, stationPoint, station.getName());

            /* 6. 创建初始轨道 */
            PVCoordinates pvCoordinatesECEF = new PVCoordinates(
                    new Vector3D(gnssPvtData.getPositionX(), gnssPvtData.getPositionY(), gnssPvtData.getPositionZ()),
                    new Vector3D(gnssPvtData.getVelocityX(), gnssPvtData.getVelocityY(), gnssPvtData.getVelocityZ())
            );
            // 将ECEF坐标转换为惯性坐标系
            PVCoordinates pvCoordinatesInertial = ecef.getTransformTo(inertialFrame, gnssDate).transformPVCoordinates(pvCoordinatesECEF);

            Orbit initialOrbit = new CartesianOrbit(pvCoordinatesInertial, inertialFrame, gnssDate, Constants.WGS84_EARTH_MU);

            /* 7. 设置传播器 */
            NormalizedSphericalHarmonicsProvider gravityProvider = GravityFieldFactory.getNormalizedProvider(10, 10);
            HolmesFeatherstoneAttractionModel gravity = new HolmesFeatherstoneAttractionModel(FramesFactory.getITRF(IERSConventions.IERS_2010, true), gravityProvider);

            NumericalPropagator propagator = new NumericalPropagator(new DormandPrince853Integrator(0.1, 1.0, 1e-5, 1e-5));
            propagator.addForceModel(gravity);
            propagator.setInitialState(new SpacecraftState(initialOrbit));

            /* 8. 设置事件检测器 */
            StationVisibilityResult[] currentVisibility = {null};
            double[] maxElevation = {0.0}; // 用于跟踪当前可见周期的最高仰角

            OrekitStepHandler stepHandler = new OrekitStepHandler() {
                @Override
                public void init(SpacecraftState s0, AbsoluteDate t) {
                    log.info("初始化步长处理器: 初始时间 = {}, 目标时间 = {}",
                            s0.getDate(), t);
                }

                @Override
                public void handleStep(OrekitStepInterpolator interpolator) {
                    // log.info("处理步骤: 当前时间 = {}", interpolator.getCurrentState().getDate());
                    try {
                        SpacecraftState currentState = interpolator.getCurrentState();
                        AbsoluteDate currentDate = currentState.getDate();

                        double elevation = FastMath.toDegrees(stationFrame.getElevation(
                                currentState.getPVCoordinates().getPosition(),
                                currentState.getFrame(),
                                currentDate));

                        LocalDateTime currentDateTime = AbsoluteDateUtil.toUTC8LocaldateTime(currentDate);

                        if (elevation >= station.getMinElevation()) {
                            if (currentVisibility[0] == null) {
                                // 开始新的可见性周期
                                currentVisibility[0] = new StationVisibilityResult();
                                currentVisibility[0].setTargetName(station.getName());
                                currentVisibility[0].setTargetType(1);
                                currentVisibility[0].setTargetId(station.getId());
                                currentVisibility[0].setTargetProvider(station.getProvider());
                                currentVisibility[0].setStartTime(currentDateTime);
                                currentVisibility[0].setTaskType(station.getTaskType());
                                maxElevation[0] = elevation; // 初始化最高仰角
                            } else {
                                // 更新最高仰角
                                maxElevation[0] = Math.max(maxElevation[0], elevation);
                            }
                        } else if (currentVisibility[0] != null) {
                            // 结束当前可见性周期
                            currentVisibility[0].setEndTime(currentDateTime);
                            currentVisibility[0].setDuration(calculateDurationInMinutes(currentVisibility[0].getStartTime(), currentDateTime));
                            currentVisibility[0].setMaxElevation(maxElevation[0]); // 设置可见周期的最高仰角
                            visibilityResults.add(currentVisibility[0]);
                            currentVisibility[0] = null;
                            maxElevation[0] = 0.0; // 重置最高仰角
                        }

                        log.debug("时间: {}, 仰角: {} 度", currentDateTime, FastMath.toDegrees(elevation));
                    } catch (Exception e) {
                        log.error("处理步骤时发生错误", e);
                    }
                }

                @Override
                public void finish(SpacecraftState finalState) {
                    log.info("完成步长处理: 最终时间 = {}", finalState.getDate());
                    // 处理最后一个可能的可见性周期
                    if (currentVisibility[0] != null) {
                        LocalDateTime endDateTime = AbsoluteDateUtil.toUTC8LocaldateTime(finalState.getDate());
                        currentVisibility[0].setEndTime(endDateTime);
                        currentVisibility[0].setDuration(calculateDurationInMinutes(currentVisibility[0].getStartTime(), endDateTime));
                        currentVisibility[0].setMaxElevation(maxElevation[0]); // 设置最后一个可见周期的最高仰角
                        visibilityResults.add(currentVisibility[0]);
                    }
                }
            };

            propagator.setStepHandler(stepHandler);

            log.info("开始轨道传播");
            propagator.propagate(startDate, endDate);
            log.info("轨道传播结束");


            log.info("可见性分析结果数量: {}", visibilityResults.size());
        } catch (Exception e) {
            log.error("可见性分析过程中发生错误", e);
        }

        return visibilityResults;
    }

    /**
     * 计算两个时间点之间的持续时间（分钟）
     *
     * @param start 开始时间
     * @param end   结束时间
     * @return 持续时间（分钟）
     */
    private static double calculateDurationInMinutes(LocalDateTime start, LocalDateTime end) {
        return java.time.Duration.between(start, end).toSeconds() / 60.0;
    }
}
