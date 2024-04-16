package com.ht.cloud.gnss;

import com.ht.cloud.entity.bo.StateVector;
import com.ht.cloud.gnss.constant.Constant;
import com.ht.cloud.gnss.entity.bo.CirData;
import com.ht.cloud.gnss.entity.bo.CirOrbitElementData;
import com.ht.cloud.gnss.entity.bo.MeanCirElementData;
import com.ht.cloud.gnss.util.MatlabUtil;
import com.ht.cloud.gnss.util.MjdUtil;
import com.ht.cloud.model.bo.geo.TLE;
import com.ht.cloud.model.entity.BTle;
import com.ht.cloud.utils.AbsoluteDateUtil;
import com.ht.cloud.utils.CollectionUtil;
import lombok.extern.slf4j.Slf4j;
import org.orekit.frames.FramesFactory;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.utils.PVCoordinates;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description: 基于SOFA实现TM-1卫星GPS导航数据轨道确定与预报精度分析
 * @author: JiachengLai
 * @create: 2024-03-06
 **/
@Slf4j
public class TMSofaGnssOrbitDeterminate {
    // public static void main(String[] args) throws IOException {
    //     /* ========================数据初始化==================== */
    //     /* 更新EOP数据 */
    //     // 下载EOP-All.txt
    //     String eopAllFilePath = "D:\\gnss\\EOP-All.txt";
    //     // EopFileUtil.downloadEopAllFile(eopAllFilePath);
    //     // 生成EOP-file.txt
    //     String eopFilePath = "D:\\gnss\\EOP-file.txt";
    //     // EopFileUtil.combineObservedAndForecastd(eopAllFilePath, eopFilePath);
    //
    //     /* 读取EOP-file.txt内容 */
    //     TimerUtil.timer("读取EOP-file.txt");
    //     List<EopData> eopDataList = EopData.loadEopData(eopFilePath);
    //     TimerUtil.timer("读取EOP-file.txt");
    //
    //     /* 读取GNSS数据 */
    //     TimerUtil.timer("读取GNSS数据");
    //     List<GnssData> gnssDataList = GnssData.loadGnssData("D:/gnss/TM02_20230324000000-20230430000000.xlsx");
    //     TimerUtil.timer("读取GNSS数据");
    //
    //     /* 获取GNSS最常见时间间隔，代表了数据采集的基准时间频率 */
    //     TimerUtil.timer("读取数据采集的基准时间频率");
    //     long baseTimeGap = GnssData.findMostCommonTimeInterval(gnssDataList);
    //     TimerUtil.timer("读取数据采集的基准时间频率");
    //
    //     /* 提取基准地心距离、地心速度与星时秒 */
    //     TimerUtil.timer("提取基准地心距离、地心速度与星时秒");
    //     Double[] baseParameters = GnssData.calculateBaseParameters(gnssDataList, baseTimeGap);
    //     double basePos = baseParameters[0];
    //     double baseVel = baseParameters[1];
    //     double baseSec = baseParameters[2];
    //     TimerUtil.timer("提取基准地心距离、地心速度与星时秒");
    //
    //     /* 剔除无效数据与脏数据 */
    //     // 剔除无效数据（无效、超范围、超时）
    //     TimerUtil.timer("剔除无效数据（无效、超范围、超时）");
    //     gnssDataList = GnssData.cleanDirtyData(gnssDataList, basePos, baseVel, baseSec);
    //     TimerUtil.timer("剔除无效数据（无效、超范围、超时）");
    //     // 循环剔除所有时间戳没有按递增顺序排列的数据点
    //     TimerUtil.timer("循环剔除所有时间戳没有按递增顺序排列的数据点");
    //     gnssDataList = GnssData.cleanNonSequentialTimestampData(gnssDataList);
    //     TimerUtil.timer("循环剔除所有时间戳没有按递增顺序排列的数据点");
    //     // GNSS接收机复位后截断2个数据点
    //     TimerUtil.timer("GNSS接收机复位后截断2个数据点");
    //     gnssDataList = GnssData.cleanGnssResetData(gnssDataList);
    //     TimerUtil.timer("GNSS接收机复位后截断2个数据点");
    //
    //     /* 计算GNSS数据中每个点与其前一个点之间的时间差 */
    //     List<Long> timeDifferences = GnssData.calculateTimeDifferences(gnssDataList);
    //
    //     /* 绘制地固系位置图、地固系速度图、时间差图 */
    //     // GnssData.plotGnssData(gnssDataList);
    //
    //     /* ========================拟平根确定与预报精度评估==================== */
    //     /* ECEF状态矢量转ECI
    //      *  TEST PASS*/
    //     gnssDataList.forEach(GnssData::transformEcefToEci);
    //
    //     /* 一轨平均确定拟平根 */
    //     Object[] calcResult = COEsAverageGnssUtil.calculateAverageOrbitalElementsForGnss(gnssDataList, 1, 20);
    //     List<MeanCirElementData> meanCirElementDataList = (List<MeanCirElementData>) calcResult[0];
    //     List<NodeCirElementData> nodeCirElementDataList = (List<NodeCirElementData>) calcResult[1];
    //
    //     /* 评估预报精度 */
    //     proPrecisionEst(gnssDataList, meanCirElementDataList, nodeCirElementDataList, 1);
    //     forecastByEcksteinHechler(meanCirElementDataList.get(meanCirElementDataList.size() - 1, ));
    // }

    // /**
    //  * @param meanID 用于预报的拟平根组数编号
    //  */
    // public static List<ForecastStateVector> proPrecisionEst(List<GnssData> gnssDataList, List<MeanCirElementData> meanCirElementDataList) {
    //     /* 轨道预报 */
    //     MeanCirElementData meanIdMeanCirElementData = meanCirElementDataList.get(meanCirElementDataList.size() - 1);
    //     Double t0 = meanIdMeanCirElementData.time;
    //     List<Double> measurementDataMjdUtcList = gnssDataList.stream().map(GnssData::getMjdUtc).toList();
    //     List<Double> t = measurementDataMjdUtcList.stream().map(mjdUtc -> mjdUtc * 86400).toList();
    //
    //     // Sofa算法模式
    //     Object[] forecastResult = forecastByEcksteinHechler(meanIdMeanCirElementData, t);
    //
    //     /* 预报根数转状态矢量 */
    //     XYSeries seriesPosX = new XYSeries("J2000-X 误差");
    //     XYSeries seriesPosY = new XYSeries("J2000-Y 误差");
    //     XYSeries seriesPosZ = new XYSeries("J2000-Z 误差");
    //     XYSeries seriesErr = new XYSeries("J2000-Pos 误差");
    //     XYSeries seriesPosVX = new XYSeries("J2000-VX 误差");
    //     XYSeries seriesPosVY = new XYSeries("J2000-VY 误差");
    //     XYSeries seriesPosVZ = new XYSeries("J2000-VZ 误差");
    //     XYSeries seriesVErr = new XYSeries("J2000-Vel 误差");
    //     // XYSeries tleSeriesPosX = new XYSeries("TLE J2000-X 误差");
    //     // XYSeries tleSeriesPosY = new XYSeries("TLE J2000-Y 误差");
    //     // XYSeries tleSeriesPosZ = new XYSeries("TLE J2000-Z 误差");
    //     // XYSeries tleSeriesErr = new XYSeries("TLE J2000-Pos 误差");
    //     // XYSeries tleSeriesPosVX = new XYSeries("TLE J2000-VX 误差");
    //     // XYSeries tleSeriesPosVY = new XYSeries("TLE J2000-VY 误差");
    //     // XYSeries tleSeriesPosVZ = new XYSeries("TLE J2000-VZ 误差");
    //     // XYSeries tleSeriesVErr = new XYSeries("TLE J2000-Vel 误差");
    //
    //     List<CirData> forecastOsculatingCirDataList = (List<CirData>) forecastResult[1];
    //     List<StateVector> forecastStateVectors = new ArrayList<>();
    //     List<ForecastStateVector> forecastStateVectorList = new ArrayList<>();
    //     for (int i = 0; i < forecastOsculatingCirDataList.size(); i++) {
    //         // 预报根数转状态矢量
    //         CirData forecastOsculatingCirData = forecastOsculatingCirDataList.get(i);
    //         StateVector forecastStateVector = CirData.cirToCar(forecastOsculatingCirData);
    //         forecastStateVectors.add(forecastStateVector);
    //
    //         // 计算预报精度
    //         GnssData gnssData = gnssDataList.get(i);
    //         double pos_error_x = forecastStateVector.getX() - gnssData.ix;
    //         double pos_error_y = forecastStateVector.getY() - gnssData.iy;
    //         double pos_error_z = forecastStateVector.getZ() - gnssData.iz;
    //         double pos_error = Math.sqrt(Math.pow(pos_error_x, 2) + Math.pow(pos_error_y, 2) + Math.pow(pos_error_z, 2));
    //         double vel_error_vx = forecastStateVector.getXDot() - gnssData.ivx;
    //         double vel_error_vy = forecastStateVector.getYDot() - gnssData.ivy;
    //         double vel_error_vz = forecastStateVector.getZDot() - gnssData.ivz;
    //         double vel_error = Math.sqrt(Math.pow(vel_error_vx, 2) + Math.pow(vel_error_vy, 2) + Math.pow(vel_error_vz, 2));
    //
    //         double forecastHours = (measurementDataMjdUtcList.get(i) - t0) * 24;
    //
    //         // 添加位置精度曲线
    //         seriesPosX.add(forecastHours, pos_error_x / 1.e3);
    //         seriesPosY.add(forecastHours, pos_error_y / 1.e3);
    //         seriesPosZ.add(forecastHours, pos_error_z / 1.e3);
    //         seriesErr.add(forecastHours, pos_error / 1.e3);
    //
    //         // 添加速度精度曲线
    //         seriesPosVX.add(forecastHours, vel_error_vx);
    //         seriesPosVY.add(forecastHours, vel_error_vy);
    //         seriesPosVZ.add(forecastHours, vel_error_vz);
    //         seriesVErr.add(forecastHours, vel_error);
    //     }
    //
    //     // for (int i = 0; i < tleForecastStateVectorList.size(); i++) {
    //     //     // 预报根数转状态矢量
    //     //     StateVector forecastStateVector = tleForecastStateVectorList.get(i);
    //     //
    //     //     // 计算预报精度
    //     //     GnssData gnssData = gnssDataList.get(i);
    //     //     double pos_error_x = forecastStateVector.getX() - gnssData.ix;
    //     //     double pos_error_y = forecastStateVector.getY() - gnssData.iy;
    //     //     double pos_error_z = forecastStateVector.getZ() - gnssData.iz;
    //     //     double pos_error = Math.sqrt(Math.pow(pos_error_x, 2) + Math.pow(pos_error_y, 2) + Math.pow(pos_error_z, 2));
    //     //     double vel_error_vx = forecastStateVector.getXDot() - gnssData.ivx;
    //     //     double vel_error_vy = forecastStateVector.getYDot() - gnssData.ivy;
    //     //     double vel_error_vz = forecastStateVector.getZDot() - gnssData.ivz;
    //     //     double vel_error = Math.sqrt(Math.pow(vel_error_vx, 2) + Math.pow(vel_error_vy, 2) + Math.pow(vel_error_vz, 2));
    //     //
    //     //     // 添加位置精度曲线
    //     //     double forecastHours = (measurementDataMjdUtcList.get(i) - t0) * 24;
    //     //     tleSeriesPosX.add(forecastHours, pos_error_x / 1.e3);
    //     //     tleSeriesPosY.add(forecastHours, pos_error_y / 1.e3);
    //     //     tleSeriesPosZ.add(forecastHours, pos_error_z / 1.e3);
    //     //     tleSeriesErr.add(forecastHours, pos_error / 1.e3);
    //     //
    //     //     // 添加速度精度曲线
    //     //     tleSeriesPosVX.add(forecastHours, vel_error_vx);
    //     //     tleSeriesPosVY.add(forecastHours, vel_error_vy);
    //     //     tleSeriesPosVZ.add(forecastHours, vel_error_vz);
    //     //     tleSeriesVErr.add(forecastHours, vel_error);
    //     // }
    //
    //     /* 绘制预测精度曲线 */
    //     // JFreeChartUtil.plot("位置误差曲线", "预报时长/h", "位置误差/km",
    //     //         seriesPosX, seriesPosY, seriesPosZ, seriesErr);
    //     // JFreeChartUtil.plot("TLE位置误差曲线", "预报时长/h", "位置误差/km",
    //     //         tleSeriesPosX, tleSeriesPosY, tleSeriesPosZ, tleSeriesErr);
    //     // JFreeChartUtil.plot("速度误差曲线", "预报时长/h", "速度误差/[m/s]",
    //     //         seriesPosVX, seriesPosVY, seriesPosVZ, seriesVErr);
    //     // JFreeChartUtil.plot("TLE速度误差曲线", "预报时长/h", "速度误差/[m/s]",
    //     //         tleSeriesPosVX, tleSeriesPosVY, tleSeriesPosVZ, tleSeriesVErr);
    //
    //     return forecastStateVectorList;
    // }

    /**
     * 根据两行轨道要素（TLE）预测指定日期的状态向量。
     * 本方法利用TLE和时间参数，计算出卫星在指定时间的位置和速度向量，进而构建状态向量。
     *
     * @param bTle       表示卫星的两行轨道要素（TLE）的对象
     * @param targetDate 指定的日期和时间，用于预测状态向量（UTC）
     * @return 预测的状态向量，包含了位置和速度的信息以及预测的时间
     */
    public static StateVector forecastStateVectorByTle(BTle bTle, LocalDateTime targetDate) {
        // 使用TLEPropagator
        TLEPropagator propagator = TLEPropagator.selectExtrapolator(new TLE(bTle));

        // 获取位置和速度向量
        PVCoordinates pvCoordinates = propagator.getPVCoordinates(AbsoluteDateUtil.utcToAbsoluteDate(targetDate), FramesFactory.getEME2000());
        // 位置向量的X, Y, Z分量
        double x = pvCoordinates.getPosition().getX();
        double y = pvCoordinates.getPosition().getY();
        double z = pvCoordinates.getPosition().getZ();
        // 速度向量的X, Y, Z分量
        double xDot = pvCoordinates.getVelocity().getX();
        double yDot = pvCoordinates.getVelocity().getY();
        double zDot = pvCoordinates.getVelocity().getZ();

        // 构造并返回状态向量对象
        return new StateVector(targetDate, x, y, z, xDot, yDot, zDot);
    }

    /**
     * TEST PASS！
     * 根据给定的时间、平根数据和测量数据列表，计算平根和瞬根的轨道元素。
     *
     * @param meanCIR                   平根数据对象
     * @param measurementDataMjdUtcList 测量数据的MJD UTC时间列表（day）
     * @return 返回一个对象数组，其中包含平根和瞬根的轨道元素
     */
    public static Object[] forecastStateVectorByEcksteinHechler(MeanCirElementData meanCIR, List<Double> measurementDataMjdUtcList) {
        // 定义常量
        Double[] cn0 = Constant.EGM2008_NEGATE_J1J6;
        double er = Constant.EGM2008_EARTH_EQUATORIAL_RADIUS; // 地球引力常数，单位: km^3/s^2
        double pi2 = Math.PI * 2;

        // 计算t0
        Double t0 = meanCIR.time * 86400;
        /*
         * =========================================================================
         * Model for mean elements
         * =========================================================================
         * */
        double a0 = meanCIR.mean_smam; // 半长轴平根
        double ex0 = meanCIR.mean_exm; // 偏心率矢量X轴平根
        double ey0 = meanCIR.mean_eym; // 偏心率矢量Y轴平根
        double i0 = meanCIR.mean_incm; // 倾角平根
        double om0 = meanCIR.mean_raan; // 升交点赤经平根
        double l0 = meanCIR.mean_aol; // 纬度幅角平根

        double q = er / a0;
        double c = Math.cos(i0);

        // bi = sin(i0)^i
        double b1 = Math.sin(i0);
        double b2 = Math.pow(b1, 2);
        double b4 = Math.pow(b1, 4);
        double b6 = Math.pow(b1, 6);

        double g2 = cn0[1] * Math.pow(q, 2);
        double g3 = cn0[2] * Math.pow(q, 3);
        double g4 = cn0[3] * Math.pow(q, 4);
        double g5 = cn0[4] * Math.pow(q, 5);
        double g6 = cn0[5] * Math.pow(q, 6);

        List<Double> xnot = measurementDataMjdUtcList
                .stream()
                .map(t -> Math.sqrt(Constant.EGM2008_MU / Math.pow(a0, 3)) * (t - t0))
                .toList();

        double am = a0; // 半长轴平根预报

        // 偏心率平根预报
        double delta_pom = -0.75 * g2 * (4 - 5 * b2);
        double delta_pomp = 7.5 * g4 * (1 - 31.0 / 8 * b2 + 49.0 / 16 * b4) -
                13.125 * g6 * (1 - 8 * b2 + 129.0 / 8 * b4 - 297.0 / 32 * b6);
        List<Double> x = xnot.stream().map(e -> (delta_pom + delta_pomp) * e).toList();
        List<Double> cx = x.stream().map(Math::cos).toList();
        List<Double> sx = x.stream().map(Math::sin).toList();
        q = (3.0 / 32) / delta_pom;
        double eps1 = q * g4 * b2 * (30 - 35 * b2) - 175 * q * g6 * b2 * (1 - 3 * b2 + (33.0 / 16) * b4);
        q = (3.0 / 8) * b1 / delta_pom;
        double eps2 = q * g3 * (4 - 5 * b2) - q * g5 * (10 - 35 * b2 + 26.25 * b4);

        List<Double> exm = new ArrayList<>();
        for (int i = 0; i < cx.size(); i++) {
            exm.add(ex0 * cx.get(i) - (1 - eps1) * (ey0 - eps2) * sx.get(i));
        }
        List<Double> eym = new ArrayList<>();
        for (int i = 0; i < cx.size(); i++) {
            eym.add(ex0 * sx.get(i) * (1 + eps1) + (ey0 - eps2) * cx.get(i) + eps2);
        }

        // 倾角平根预报
        double im = i0;

        // 升交点赤经平根预报
        q = 1.5 * g2 - 2.25 * Math.pow(g2, 2) * (2.5 - 19.0 / 6 * b2) +
                15.0 / 16 * g4 * (7 * b2 - 4) + 105.0 / 32 * g6 * (2 - 9 * b2 + 33.0 / 4 * b4);
        double finalQ = q;
        List<Double> omm = xnot.stream().map(e -> om0 + finalQ * c * e).toList();

        // 纬度幅角平根预报
        double delta_l = 1 - 1.5 * g2 * (3 - 4 * b2);
        q = delta_l + 2.25 * Math.pow(g2, 2) * (9 - 263.0 / 12 * b2 + 341.0 / 24 * b4) +
                15.0 / 16 * g4 * (8 - 31 * b2 + 24.5 * b4) + 105.0 / 32 * g6 * (-10.0 / 3 +
                25 * b2 - 48.75 * b4 + 27.5 * b6);
        double finalQ1 = q;
        List<Double> lm = xnot.stream().map(e -> l0 + finalQ1 * e).toList();

        // t时刻平根
        List<CirData> forecastMeanCirDataList = new ArrayList<>();
        for (int i = 0; i < exm.size(); i++) {
            CirData meanCirElementData = new CirData();
            meanCirElementData.semiMajorAxis = am;
            meanCirElementData.eccentricityX = exm.get(i);
            meanCirElementData.eccentricityY = eym.get(i);
            meanCirElementData.inclination = im;
            meanCirElementData.raan = MatlabUtil.mod(omm.get(i), pi2);
            meanCirElementData.meanArgumentOfLatitude = MatlabUtil.mod(lm.get(i), pi2);
            forecastMeanCirDataList.add(meanCirElementData);
        }

        /*
         * =========================================================================
         * Model for osculating elements
         * =========================================================================
         * */
        List<Double[]> cl = new ArrayList<>();
        List<Double[]> sl = new ArrayList<>();

        // 计算余弦和正弦值
        lm.forEach(l -> {
            cl.add(new Double[]{Math.cos(l), Math.cos(2 * l), Math.cos(3 * l), Math.cos(4 * l), Math.cos(5 * l), Math.cos(6 * l)});
            sl.add(new Double[]{Math.sin(l), Math.sin(2 * l), Math.sin(3 * l), Math.sin(4 * l), Math.sin(5 * l)});
        });

        double qq = -1.5 * g2 / delta_l;
        List<Double> qh = eym.stream().map(e -> (3.0 / 8) * (e - eps2) / delta_pom).toList();
        List<Double> ql = exm.stream().map(e -> (3.0 / 8) * e / b1 / delta_pom).toList();

        // 半长轴瞬根预报
        // effect of j2
        List<Double> f = new ArrayList<>();
        for (int i = 0; i < exm.size(); i++) {
            f.add((2 - 3.5 * b2) * exm.get(i) * cl.get(i)[0] + (2 - 2.5 * b2) * eym.get(i) * sl.get(i)[0] + b2 * cl.get(i)[1] + 3.5 * b2 * (exm.get(i) * cl.get(i)[2] + eym.get(i) * sl.get(i)[2]));
        }
        List<Double> delta_a = f.stream().map(e -> qq * e).collect(Collectors.toList());

        // effect of j2^2
        q = 0.75 * Math.pow(g2, 2) * b2;
        f = new ArrayList<>();
        for (Double[] doubles : cl) {
            f.add(7 * (2 - 3 * b2) * doubles[1] + b2 * doubles[3]);
        }
        for (int i = 0; i < delta_a.size(); i++) {
            delta_a.set(i, delta_a.get(i) + q * f.get(i));
        }

        // effect of j3
        q = -0.75 * g3 * b1;
        for (int i = 0; i < delta_a.size(); i++) {
            double f_j3 = (4 - 5 * b2) * sl.get(i)[0] + (5.0 / 3) * b2 * sl.get(i)[2];
            delta_a.set(i, delta_a.get(i) + q * f_j3);
        }

        // effect of j4
        q = 0.25 * g4 * b2;
        for (int i = 0; i < delta_a.size(); i++) {
            double f_j4 = (15 - 17.5 * b2) * cl.get(i)[1] + 4.375 * b2 * cl.get(i)[3];
            delta_a.set(i, delta_a.get(i) + q * f_j4);
        }

        // effect of j5
        q = 3.75 * g5 * b1;
        for (int i = 0; i < delta_a.size(); i++) {
            double f_j5 = (2.625 * b4 - 3.5 * b2 + 1) * sl.get(i)[0] +
                    (7.0 / 6) * b2 * (1 - 1.125 * b2) * sl.get(i)[2] +
                    (21.0 / 80) * b4 * sl.get(i)[4];
            delta_a.set(i, delta_a.get(i) + q * f_j5);
        }

        // effect of j6
        q = (105.0 / 16) * g6 * b2;
        for (int i = 0; i < delta_a.size(); i++) {
            double f_j6 = (3 * b2 - 1 - 33.0 / 16 * b4) * cl.get(i)[1] +
                    0.75 * (1.1 * b4 - b2) * cl.get(i)[3] -
                    (11.0 / 80) * b4 * cl.get(i)[5];
            delta_a.set(i, delta_a.get(i) + q * f_j6);
        }

        // 偏心率瞬根预报(ex)
        List<Double> delta_ex = new ArrayList<>();
        for (int i = 0; i < exm.size(); i++) {
            double f_ex = (1 - 1.25 * b2) * cl.get(i)[0] + 0.5 * (3 - 5 * b2) * exm.get(i) * cl.get(i)[1] +
                    (2 - 1.5 * b2) * eym.get(i) * sl.get(i)[1] + (7.0 / 12) * b2 * cl.get(i)[2] +
                    (17.0 / 8) * b2 * (exm.get(i) * cl.get(i)[3] + eym.get(i) * sl.get(i)[3]);
            delta_ex.add(qq * f_ex);
        }

        // 偏心率瞬根预报(ey)
        List<Double> delta_ey = new ArrayList<>();
        for (int i = 0; i < eym.size(); i++) {
            double f_ey = (1 - 1.75 * b2) * sl.get(i)[0] + (1 - 3 * b2) * exm.get(i) * sl.get(i)[1] +
                    (2 * b2 - 1.5) * eym.get(i) * cl.get(i)[1] + (7.0 / 12) * b2 * sl.get(i)[2] +
                    (17.0 / 8) * b2 * (exm.get(i) * sl.get(i)[3] - eym.get(i) * cl.get(i)[3]);
            delta_ey.add(qq * f_ey);
        }

        // 倾角瞬根预报
        double q_i = 0.5 * qq * b1 * c;
        List<Double> delta_i = new ArrayList<>();
        for (int i = 0; i < eym.size(); i++) {
            double f_i = eym.get(i) * sl.get(i)[0] - exm.get(i) * cl.get(i)[0] + cl.get(i)[1] +
                    (7.0 / 3) * (exm.get(i) * cl.get(i)[2] + eym.get(i) * sl.get(i)[2]);
            delta_i.add(q_i * f_i);
        }

        // effect of j3 on delta_i
        for (int i = 0; i < delta_i.size(); i++) {
            double f_i = g3 * c * (4 - 5 * b2);
            delta_i.set(i, delta_i.get(i) - qh.get(i) * f_i);
        }

        // effect of j5 on delta_i
        for (int i = 0; i < delta_i.size(); i++) {
            double f_i = 2.5 * g5 * c * (4 - 14 * b2 + 10.5 * b4);
            delta_i.set(i, delta_i.get(i) + qh.get(i) * f_i);
        }

        // 升交点赤经瞬根预报
        q = -qq * c;
        List<Double> delta_gom = new ArrayList<>();
        for (int i = 0; i < exm.size(); i++) {
            double f_gom = 3.5 * exm.get(i) * sl.get(i)[0] - 2.5 * eym.get(i) * cl.get(i)[0] - 0.5 * sl.get(i)[1] +
                    (7.0 / 6) * (eym.get(i) * cl.get(i)[2] - exm.get(i) * sl.get(i)[2]);
            delta_gom.add(q * f_gom);
        }

        // effect of j3
        for (int i = 0; i < delta_gom.size(); i++) {
            double f_gom_j3 = g3 * c * (4 - 15 * b2);
            delta_gom.set(i, delta_gom.get(i) + ql.get(i) * f_gom_j3);
        }

        // effect of j5
        for (int i = 0; i < delta_gom.size(); i++) {
            double f_gom_j5 = 2.5 * g5 * c * (4 - 42 * b2 + 52.5 * b4);
            delta_gom.set(i, delta_gom.get(i) - ql.get(i) * f_gom_j5);
        }

        // 纬度幅角瞬根预报
        List<Double> ddelta_l = new ArrayList<>();
        for (int i = 0; i < exm.size(); i++) {
            double f_l = (7 - (77.0 / 8) * b2) * exm.get(i) * sl.get(i)[0] +
                    ((55.0 / 8) * b2 - 7.5) * eym.get(i) * cl.get(i)[0] +
                    (1.25 * b2 - 0.5) * sl.get(i)[1] +
                    ((77.0 / 24) * b2 - (7.0 / 6)) * (exm.get(i) * sl.get(i)[2] - eym.get(i) * cl.get(i)[2]);
            ddelta_l.add(qq * f_l);
        }

        // effect of j3
        for (int i = 0; i < ddelta_l.size(); i++) {
            double f_l_j3 = g3 * (53 * b2 - 4 - 57.5 * b4);
            ddelta_l.set(i, ddelta_l.get(i) + ql.get(i) * f_l_j3);
        }

        // effect of j5
        for (int i = 0; i < ddelta_l.size(); i++) {
            double f_l_j5 = 2.5 * g5 * (4 - 96 * b2 + 269.5 * b4 - 183.75 * b6);
            ddelta_l.set(i, ddelta_l.get(i) + ql.get(i) * f_l_j5);
        }

        // 计算t时刻的瞬根
        List<CirData> forecastOsculatingCirDataList = new ArrayList<>();
        for (int i = 0; i < exm.size(); i++) {
            CirData oscCirElement = new CirData();
            oscCirElement.semiMajorAxis = am * (1 + delta_a.get(i));
            oscCirElement.eccentricityX = exm.get(i) + delta_ex.get(i);
            oscCirElement.eccentricityY = eym.get(i) + delta_ey.get(i);
            oscCirElement.raan = omm.get(i) + delta_gom.get(i);
            oscCirElement.inclination = MatlabUtil.mod(im + delta_i.get(i), pi2);
            oscCirElement.meanArgumentOfLatitude = MatlabUtil.mod(lm.get(i) + ddelta_l.get(i), pi2);
            forecastOsculatingCirDataList.add(oscCirElement);
        }

        return new Object[]{forecastMeanCirDataList, forecastOsculatingCirDataList};
    }

    /**
     * TEST PASS！
     * 根据给定的时间、平根数据和测量数据列表，计算平根和瞬根的轨道元素。
     *
     * @param meanCIR    平根数据对象
     * @param targetDate 指定的日期和时间，用于预测状态向量（UTC）
     * @return 返回一个对象数组，其中包含平根和瞬根的轨道元素
     */
    public static CirOrbitElementData forecastStateVectorByEcksteinHechler(MeanCirElementData meanCIR, LocalDateTime targetDate) {
        // 定义常量
        Double[] cn0 = Constant.EGM2008_NEGATE_J1J6;
        double er = Constant.EGM2008_EARTH_EQUATORIAL_RADIUS; // 地球引力常数，单位: km^3/s^2
        double pi2 = Math.PI * 2;

        /*
         * =========================================================================
         * Model for mean elements
         * =========================================================================
         * */
        double a0 = meanCIR.mean_smam; // 半长轴平根
        double ex0 = meanCIR.mean_exm; // 偏心率矢量X轴平根
        double ey0 = meanCIR.mean_eym; // 偏心率矢量Y轴平根
        double i0 = meanCIR.mean_incm; // 倾角平根
        double om0 = meanCIR.mean_raan; // 升交点赤经平根
        double l0 = meanCIR.mean_aol; // 纬度幅角平根

        double q = er / a0;
        double c = Math.cos(i0);

        // bi = sin(i0)^i
        double b1 = Math.sin(i0);
        double b2 = Math.pow(b1, 2);
        double b4 = Math.pow(b1, 4);
        double b6 = Math.pow(b1, 6);

        double g2 = cn0[1] * Math.pow(q, 2);
        double g3 = cn0[2] * Math.pow(q, 3);
        double g4 = cn0[3] * Math.pow(q, 4);
        double g5 = cn0[4] * Math.pow(q, 5);
        double g6 = cn0[5] * Math.pow(q, 6);

        LocalDateTime t0 = MjdUtil.toLocalDateTimeUTC(meanCIR.time);
        List<Double> xnot = CollectionUtil.newArrayList(targetDate)
                .stream()
                .map(t -> Math.sqrt(Constant.EGM2008_MU / Math.pow(a0, 3)) * (Duration.between(t0, t).getSeconds()))
                .toList();

        // 半长轴平根预报
        double am = a0;

        // 偏心率平根预报
        double delta_pom = -0.75 * g2 * (4 - 5 * b2);
        double delta_pomp = 7.5 * g4 * (1 - 31.0 / 8 * b2 + 49.0 / 16 * b4) -
                13.125 * g6 * (1 - 8 * b2 + 129.0 / 8 * b4 - 297.0 / 32 * b6);
        List<Double> x = xnot.stream().map(e -> (delta_pom + delta_pomp) * e).toList();
        List<Double> cx = x.stream().map(Math::cos).toList();
        List<Double> sx = x.stream().map(Math::sin).toList();
        q = (3.0 / 32) / delta_pom;
        double eps1 = q * g4 * b2 * (30 - 35 * b2) - 175 * q * g6 * b2 * (1 - 3 * b2 + (33.0 / 16) * b4);
        q = (3.0 / 8) * b1 / delta_pom;
        double eps2 = q * g3 * (4 - 5 * b2) - q * g5 * (10 - 35 * b2 + 26.25 * b4);

        List<Double> exm = new ArrayList<>();
        for (int i = 0; i < cx.size(); i++) {
            exm.add(ex0 * cx.get(i) - (1 - eps1) * (ey0 - eps2) * sx.get(i));
        }
        List<Double> eym = new ArrayList<>();
        for (int i = 0; i < cx.size(); i++) {
            eym.add(ex0 * sx.get(i) * (1 + eps1) + (ey0 - eps2) * cx.get(i) + eps2);
        }

        // 倾角平根预报
        double im = i0;

        // 升交点赤经平根预报
        q = 1.5 * g2 - 2.25 * Math.pow(g2, 2) * (2.5 - 19.0 / 6 * b2) +
                15.0 / 16 * g4 * (7 * b2 - 4) + 105.0 / 32 * g6 * (2 - 9 * b2 + 33.0 / 4 * b4);
        double finalQ = q;
        List<Double> omm = xnot.stream().map(e -> om0 + finalQ * c * e).toList();

        // 纬度幅角平根预报
        double delta_l = 1 - 1.5 * g2 * (3 - 4 * b2);
        q = delta_l + 2.25 * Math.pow(g2, 2) * (9 - 263.0 / 12 * b2 + 341.0 / 24 * b4) +
                15.0 / 16 * g4 * (8 - 31 * b2 + 24.5 * b4) + 105.0 / 32 * g6 * (-10.0 / 3 +
                25 * b2 - 48.75 * b4 + 27.5 * b6);
        double finalQ1 = q;
        List<Double> lm = xnot.stream().map(e -> l0 + finalQ1 * e).toList();

        // t时刻平根
        List<CirData> forecastMeanCirDataList = new ArrayList<>();
        for (int i = 0; i < exm.size(); i++) {
            CirData meanCirElementData = new CirData();
            meanCirElementData.semiMajorAxis = am;
            meanCirElementData.eccentricityX = exm.get(i);
            meanCirElementData.eccentricityY = eym.get(i);
            meanCirElementData.inclination = im;
            meanCirElementData.raan = MatlabUtil.mod(omm.get(i), pi2);
            meanCirElementData.meanArgumentOfLatitude = MatlabUtil.mod(lm.get(i), pi2);
            forecastMeanCirDataList.add(meanCirElementData);
        }

        /*
         * =========================================================================
         * Model for osculating elements
         * =========================================================================
         * */
        List<Double[]> cl = new ArrayList<>();
        List<Double[]> sl = new ArrayList<>();

        // 计算余弦和正弦值
        lm.forEach(l -> {
            cl.add(new Double[]{Math.cos(l), Math.cos(2 * l), Math.cos(3 * l), Math.cos(4 * l), Math.cos(5 * l), Math.cos(6 * l)});
            sl.add(new Double[]{Math.sin(l), Math.sin(2 * l), Math.sin(3 * l), Math.sin(4 * l), Math.sin(5 * l)});
        });

        double qq = -1.5 * g2 / delta_l;
        List<Double> qh = eym.stream().map(e -> (3.0 / 8) * (e - eps2) / delta_pom).toList();
        List<Double> ql = exm.stream().map(e -> (3.0 / 8) * e / b1 / delta_pom).toList();

        // 半长轴瞬根预报
        // effect of j2
        List<Double> f = new ArrayList<>();
        for (int i = 0; i < exm.size(); i++) {
            f.add((2 - 3.5 * b2) * exm.get(i) * cl.get(i)[0] + (2 - 2.5 * b2) * eym.get(i) * sl.get(i)[0] + b2 * cl.get(i)[1] + 3.5 * b2 * (exm.get(i) * cl.get(i)[2] + eym.get(i) * sl.get(i)[2]));
        }
        List<Double> delta_a = f.stream().map(e -> qq * e).collect(Collectors.toList());

        // effect of j2^2
        q = 0.75 * Math.pow(g2, 2) * b2;
        f = new ArrayList<>();
        for (Double[] doubles : cl) {
            f.add(7 * (2 - 3 * b2) * doubles[1] + b2 * doubles[3]);
        }
        for (int i = 0; i < delta_a.size(); i++) {
            delta_a.set(i, delta_a.get(i) + q * f.get(i));
        }

        // effect of j3
        q = -0.75 * g3 * b1;
        for (int i = 0; i < delta_a.size(); i++) {
            double f_j3 = (4 - 5 * b2) * sl.get(i)[0] + (5.0 / 3) * b2 * sl.get(i)[2];
            delta_a.set(i, delta_a.get(i) + q * f_j3);
        }

        // effect of j4
        q = 0.25 * g4 * b2;
        for (int i = 0; i < delta_a.size(); i++) {
            double f_j4 = (15 - 17.5 * b2) * cl.get(i)[1] + 4.375 * b2 * cl.get(i)[3];
            delta_a.set(i, delta_a.get(i) + q * f_j4);
        }

        // effect of j5
        q = 3.75 * g5 * b1;
        for (int i = 0; i < delta_a.size(); i++) {
            double f_j5 = (2.625 * b4 - 3.5 * b2 + 1) * sl.get(i)[0] +
                    (7.0 / 6) * b2 * (1 - 1.125 * b2) * sl.get(i)[2] +
                    (21.0 / 80) * b4 * sl.get(i)[4];
            delta_a.set(i, delta_a.get(i) + q * f_j5);
        }

        // effect of j6
        q = (105.0 / 16) * g6 * b2;
        for (int i = 0; i < delta_a.size(); i++) {
            double f_j6 = (3 * b2 - 1 - 33.0 / 16 * b4) * cl.get(i)[1] +
                    0.75 * (1.1 * b4 - b2) * cl.get(i)[3] -
                    (11.0 / 80) * b4 * cl.get(i)[5];
            delta_a.set(i, delta_a.get(i) + q * f_j6);
        }

        // 偏心率瞬根预报(ex)
        List<Double> delta_ex = new ArrayList<>();
        for (int i = 0; i < exm.size(); i++) {
            double f_ex = (1 - 1.25 * b2) * cl.get(i)[0] + 0.5 * (3 - 5 * b2) * exm.get(i) * cl.get(i)[1] +
                    (2 - 1.5 * b2) * eym.get(i) * sl.get(i)[1] + (7.0 / 12) * b2 * cl.get(i)[2] +
                    (17.0 / 8) * b2 * (exm.get(i) * cl.get(i)[3] + eym.get(i) * sl.get(i)[3]);
            delta_ex.add(qq * f_ex);
        }

        // 偏心率瞬根预报(ey)
        List<Double> delta_ey = new ArrayList<>();
        for (int i = 0; i < eym.size(); i++) {
            double f_ey = (1 - 1.75 * b2) * sl.get(i)[0] + (1 - 3 * b2) * exm.get(i) * sl.get(i)[1] +
                    (2 * b2 - 1.5) * eym.get(i) * cl.get(i)[1] + (7.0 / 12) * b2 * sl.get(i)[2] +
                    (17.0 / 8) * b2 * (exm.get(i) * sl.get(i)[3] - eym.get(i) * cl.get(i)[3]);
            delta_ey.add(qq * f_ey);
        }

        // 倾角瞬根预报
        double q_i = 0.5 * qq * b1 * c;
        List<Double> delta_i = new ArrayList<>();
        for (int i = 0; i < eym.size(); i++) {
            double f_i = eym.get(i) * sl.get(i)[0] - exm.get(i) * cl.get(i)[0] + cl.get(i)[1] +
                    (7.0 / 3) * (exm.get(i) * cl.get(i)[2] + eym.get(i) * sl.get(i)[2]);
            delta_i.add(q_i * f_i);
        }

        // effect of j3 on delta_i
        for (int i = 0; i < delta_i.size(); i++) {
            double f_i = g3 * c * (4 - 5 * b2);
            delta_i.set(i, delta_i.get(i) - qh.get(i) * f_i);
        }

        // effect of j5 on delta_i
        for (int i = 0; i < delta_i.size(); i++) {
            double f_i = 2.5 * g5 * c * (4 - 14 * b2 + 10.5 * b4);
            delta_i.set(i, delta_i.get(i) + qh.get(i) * f_i);
        }

        // 升交点赤经瞬根预报
        q = -qq * c;
        List<Double> delta_gom = new ArrayList<>();
        for (int i = 0; i < exm.size(); i++) {
            double f_gom = 3.5 * exm.get(i) * sl.get(i)[0] - 2.5 * eym.get(i) * cl.get(i)[0] - 0.5 * sl.get(i)[1] +
                    (7.0 / 6) * (eym.get(i) * cl.get(i)[2] - exm.get(i) * sl.get(i)[2]);
            delta_gom.add(q * f_gom);
        }

        // effect of j3
        for (int i = 0; i < delta_gom.size(); i++) {
            double f_gom_j3 = g3 * c * (4 - 15 * b2);
            delta_gom.set(i, delta_gom.get(i) + ql.get(i) * f_gom_j3);
        }

        // effect of j5
        for (int i = 0; i < delta_gom.size(); i++) {
            double f_gom_j5 = 2.5 * g5 * c * (4 - 42 * b2 + 52.5 * b4);
            delta_gom.set(i, delta_gom.get(i) - ql.get(i) * f_gom_j5);
        }

        // 纬度幅角瞬根预报
        List<Double> ddelta_l = new ArrayList<>();
        for (int i = 0; i < exm.size(); i++) {
            double f_l = (7 - (77.0 / 8) * b2) * exm.get(i) * sl.get(i)[0] +
                    ((55.0 / 8) * b2 - 7.5) * eym.get(i) * cl.get(i)[0] +
                    (1.25 * b2 - 0.5) * sl.get(i)[1] +
                    ((77.0 / 24) * b2 - (7.0 / 6)) * (exm.get(i) * sl.get(i)[2] - eym.get(i) * cl.get(i)[2]);
            ddelta_l.add(qq * f_l);
        }

        // effect of j3
        for (int i = 0; i < ddelta_l.size(); i++) {
            double f_l_j3 = g3 * (53 * b2 - 4 - 57.5 * b4);
            ddelta_l.set(i, ddelta_l.get(i) + ql.get(i) * f_l_j3);
        }

        // effect of j5
        for (int i = 0; i < ddelta_l.size(); i++) {
            double f_l_j5 = 2.5 * g5 * (4 - 96 * b2 + 269.5 * b4 - 183.75 * b6);
            ddelta_l.set(i, ddelta_l.get(i) + ql.get(i) * f_l_j5);
        }

        // 计算t时刻的瞬根
        List<CirData> forecastOsculatingCirDataList = new ArrayList<>();
        for (int i = 0; i < exm.size(); i++) {
            CirData oscCirElement = new CirData();
            oscCirElement.semiMajorAxis = am * (1 + delta_a.get(i));
            oscCirElement.eccentricityX = exm.get(i) + delta_ex.get(i);
            oscCirElement.eccentricityY = eym.get(i) + delta_ey.get(i);
            oscCirElement.raan = omm.get(i) + delta_gom.get(i);
            oscCirElement.inclination = MatlabUtil.mod(im + delta_i.get(i), pi2);
            oscCirElement.meanArgumentOfLatitude = MatlabUtil.mod(lm.get(i) + ddelta_l.get(i), pi2);
            forecastOsculatingCirDataList.add(oscCirElement);
        }

        return new CirOrbitElementData(forecastOsculatingCirDataList.get(0), forecastMeanCirDataList.get(0));
    }
}
