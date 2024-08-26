package com.ht.cloud.utils;

import com.ht.cloud.model.bo.GnssPvtData;
import com.ht.cloud.model.bo.SatelliteState;
import com.ht.cloud.utils.date.AbsoluteDateUtil;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.hipparchus.linear.Array2DRowRealMatrix;
import org.hipparchus.linear.RealMatrix;
import org.orekit.bodies.CelestialBodyFactory;
import org.orekit.estimation.measurements.ObservableSatellite;
import org.orekit.estimation.measurements.ObservedMeasurement;
import org.orekit.estimation.measurements.PV;
import org.orekit.estimation.sequential.CovarianceMatrixProvider;
import org.orekit.estimation.sequential.KalmanEstimator;
import org.orekit.estimation.sequential.KalmanEstimatorBuilder;
import org.orekit.forces.gravity.HolmesFeatherstoneAttractionModel;
import org.orekit.forces.gravity.ThirdBodyAttraction;
import org.orekit.forces.gravity.potential.GravityFieldFactory;
import org.orekit.forces.gravity.potential.NormalizedSphericalHarmonicsProvider;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.orbits.CartesianOrbit;
import org.orekit.orbits.PositionAngleType;
import org.orekit.propagation.Propagator;
import org.orekit.propagation.SpacecraftState;
import org.orekit.propagation.conversion.DormandPrince853IntegratorBuilder;
import org.orekit.propagation.conversion.NumericalPropagatorBuilder;
import org.orekit.time.AbsoluteDate;
import org.orekit.utils.Constants;
import org.orekit.utils.IERSConventions;
import org.orekit.utils.PVCoordinates;

import java.util.ArrayList;
import java.util.List;

/**
 * KalmanSatelliteStatePredictor 类封装了使用卡尔曼滤波器根据 GNSS 数据预测卫星状态的功能。
 */
public class KalmanSatelliteStatePredictor {

    private final KalmanEstimator kalmanEstimator;
    private final ObservableSatellite satellite;
    private Propagator[] propagators;
    private final Frame ecef;
    private final Frame eci;

    /**
     * 构造函数使用初始 GNSS 数据集初始化卡尔曼滤波器。
     *
     * @param initialDataList 用于配置卡尔曼滤波器的初始 GNSS 数据集。
     */
    public KalmanSatelliteStatePredictor(List<GnssPvtData> initialDataList) {
        this.ecef = FramesFactory.getITRF(IERSConventions.IERS_2010, true);
        this.eci = FramesFactory.getEME2000();

        // 使用列表的第一个元素作为初始状态
        GnssPvtData firstGnssPvtData = initialDataList.get(0);
        PVCoordinates initialPVEcef = new PVCoordinates(
                new Vector3D(firstGnssPvtData.getPositionX(), firstGnssPvtData.getPositionY(), firstGnssPvtData.getPositionZ()),
                new Vector3D(firstGnssPvtData.getVelocityX(), firstGnssPvtData.getVelocityY(), firstGnssPvtData.getVelocityZ())
        );

        // 转换初始状态到ECI
        AbsoluteDate initialDate = AbsoluteDateUtil.utc8ToAbsoluteDate(firstGnssPvtData.getGnssTime());
        PVCoordinates initialPVEci = ecef.getTransformTo(eci, initialDate).transformPVCoordinates(initialPVEcef);
        CartesianOrbit initialOrbit = new CartesianOrbit(initialPVEci, eci, initialDate, Constants.WGS84_EARTH_MU);

        // 创建数值传播器构建器
        // minStep (0.1秒)：
        // 含义：最小步长，单位是秒。
        // 作用：防止积分器使用过小的步长，这可能导致计算时间过长或数值不稳定。
        // 为什么是0.1：这个值对于大多数卫星轨道来说足够小，可以捕捉到轨道中的快速变化，同时又不会使计算变得过于缓慢。
        //
        //
        // maxStep (300.0秒)：
        // 含义：最大步长，单位是秒。
        // 作用：限制积分器的最大步长，确保在轨道变化较大的区域有足够的采样点。
        // 为什么是500.0：这个值允许积分器在轨道变化较小的区域使用较大的步长，提高计算效率。对于大多数近地轨道卫星来说，这个值是合理的。
        //
        //
        // denseOutputAbsoluteTolerance (1.0e-5):
        // 含义：密集输出的绝对误差容限。
        // 作用：控制积分过程中的误差，影响计算精度和效率。
        // 为什么是1.0e-5：这个值提供了相对较高的精度，同时又不会使计算变得过于昂贵。对于大多数卫星轨道预测应用来说，这个精度级别是合适的。
        DormandPrince853IntegratorBuilder dormandPrince853IntegratorBuilder = new DormandPrince853IntegratorBuilder(0.1, 300.0, 1.0e-6);

        NumericalPropagatorBuilder propagatorBuilder = new NumericalPropagatorBuilder(
                initialOrbit,
                dormandPrince853IntegratorBuilder,
                PositionAngleType.TRUE,
                1.0
        );

        // 添加力模型
        NormalizedSphericalHarmonicsProvider provider = GravityFieldFactory.getNormalizedProvider(10, 10);
        propagatorBuilder.addForceModel(new HolmesFeatherstoneAttractionModel(eci, provider));
        propagatorBuilder.addForceModel(new ThirdBodyAttraction(CelestialBodyFactory.getSun()));
        propagatorBuilder.addForceModel(new ThirdBodyAttraction(CelestialBodyFactory.getMoon()));

        // 设置初始误差
        double positionError = 10.0;  // 10 meters
        double velocityError = 0.01;  // 0.01 m/s
        RealMatrix initialCovariance = new Array2DRowRealMatrix(6, 6);
        for (int i = 0; i < 3; i++) {
            initialCovariance.setEntry(i, i, positionError * positionError);
            initialCovariance.setEntry(i + 3, i + 3, velocityError * velocityError);
        }

        // 创建ObservableSatellite对象，用于关联测量
        this.satellite = new ObservableSatellite(0);

        // 使用 AdaptiveCovarianceMatrixProvider 来提供过程噪声
        // 注意这里使用 positionError 和 velocityError，而不是 initialCovariance
        CovarianceMatrixProvider processNoiseProvider = new AdaptiveCovarianceMatrixProvider(positionError, velocityError);

        KalmanEstimatorBuilder kalmanBuilder = new KalmanEstimatorBuilder()
                .addPropagationConfiguration(propagatorBuilder, processNoiseProvider);
        this.kalmanEstimator = kalmanBuilder.build();

        // 初始化卡尔曼滤波器
        processMeasurements(initialDataList);
    }

    /**
     * 处理初始的 GNSS 数据集以初始化卡尔曼滤波器。
     *
     * @param dataSet GNSS 数据集。
     */
    private void processMeasurements(List<GnssPvtData> dataSet) {
        List<ObservedMeasurement<?>> measurements = new ArrayList<>();
        for (GnssPvtData gnssData : dataSet) {
            PVCoordinates pvEcef = new PVCoordinates(
                    new Vector3D(gnssData.getPositionX(), gnssData.getPositionY(), gnssData.getPositionZ()),
                    new Vector3D(gnssData.getVelocityX(), gnssData.getVelocityY(), gnssData.getVelocityZ())
            );

            // 转换到ECI
            AbsoluteDate gnssDataTime = AbsoluteDateUtil.utc8ToAbsoluteDate(gnssData.getGnssTime());
            PVCoordinates pvEci = ecef.getTransformTo(eci, gnssDataTime).transformPVCoordinates(pvEcef);

            double sigmaPosition = calculateAdaptivePositionSigma(gnssData);
            double sigmaVelocity = calculateAdaptiveVelocitySigma(gnssData);

            PV pvMeasurement = new PV(
                    gnssDataTime,
                    pvEci.getPosition(),
                    pvEci.getVelocity(),
                    sigmaPosition,
                    sigmaVelocity,
                    1.0,
                    satellite
            );

            // 添加测量到测量列表中
            measurements.add(pvMeasurement);
        }

        // 处理所有测量数据并获取传播器，存储在类字段中
        this.propagators = kalmanEstimator.processMeasurements(measurements);
    }

    /**
     * 使用卡尔曼滤波器预测在指定时间的卫星状态。
     *
     * @param predictionTime 需要预测的时间。
     * @return 给定时间点的预测卫星状态。
     */
    public SatelliteState predict(AbsoluteDate predictionTime) {
        if (propagators == null || propagators.length == 0) {
            throw new IllegalStateException("卡尔曼滤波器未能生成有效的传播器。");
        }

        // 使用存储的传播器预测指定时间点的状态
        SpacecraftState predictedState = propagators[0].propagate(predictionTime);
        PVCoordinates pvEci = predictedState.getPVCoordinates();

        return SatelliteState.builder()
                .x(pvEci.getPosition().getX())
                .y(pvEci.getPosition().getY())
                .z(pvEci.getPosition().getZ())
                .vx(pvEci.getVelocity().getX())
                .vy(pvEci.getVelocity().getY())
                .vz(pvEci.getVelocity().getZ())
                .time(AbsoluteDateUtil.toUTC8LocaldateTime(predictionTime))
                .build();
    }

    private double calculateAdaptivePositionSigma(GnssPvtData gnssData) {
        // 根据GNSS数据质量动态调整位置误差
        double baseSigma = 5.0;
        // 这里可以添加基于GNSS数据特征的逻辑来调整sigma
        return baseSigma;
    }

    private double calculateAdaptiveVelocitySigma(GnssPvtData gnssData) {
        // 根据GNSS数据质量动态调整速度误差
        double baseSigma = 0.005;
        // 这里可以添加基于GNSS数据特征的逻辑来调整sigma
        return baseSigma;
    }

    // 自适应协方差矩阵提供器
    public static class AdaptiveCovarianceMatrixProvider implements CovarianceMatrixProvider {
        private final RealMatrix baseCovariance;
        private final double baseProcessNoiseScalar;

        public AdaptiveCovarianceMatrixProvider(double positionError, double velocityError) {
            // 初始化基础协方差矩阵
            this.baseCovariance = new Array2DRowRealMatrix(6, 6);
            for (int i = 0; i < 3; i++) {
                this.baseCovariance.setEntry(i, i, positionError * positionError);
                this.baseCovariance.setEntry(i + 3, i + 3, velocityError * velocityError);
            }

            // 设置基础过程噪声标量
            this.baseProcessNoiseScalar = 1e-6;
        }

        @Override
        public RealMatrix getInitialCovarianceMatrix(SpacecraftState initialState) {
            // 返回初始协方差矩阵的副本
            return baseCovariance.copy();
        }

        @Override
        public RealMatrix getProcessNoiseMatrix(SpacecraftState previous, SpacecraftState current) {
            // 计算时间差
            double dt = current.getDate().durationFrom(previous.getDate());

            // 基于时间差调整过程噪声
            double scaleFactor = 1.0 + Math.abs(dt) * baseProcessNoiseScalar;

            // 创建并返回调整后的过程噪声矩阵
            RealMatrix processNoiseMatrix = baseCovariance.copy();
            for (int i = 0; i < 6; i++) {
                processNoiseMatrix.setEntry(i, i, processNoiseMatrix.getEntry(i, i) * scaleFactor);
            }

            return processNoiseMatrix;
        }
    }
}