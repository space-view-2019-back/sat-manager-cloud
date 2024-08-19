package com.ht.cloud.gnss.util;

import com.ht.cloud.gnss.entity.bo.*;
import com.ht.cloud.utils.MathUtil;
import com.ht.cloud.utils.date.AbsoluteDateUtil;
import lombok.extern.slf4j.Slf4j;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.orbits.*;
import org.orekit.propagation.analytical.EcksteinHechlerPropagator;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScalesFactory;
import org.orekit.utils.Constants;
import org.orekit.utils.PVCoordinates;

import java.util.ArrayList;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2024-03-07
 **/
@Slf4j
public class COEsAverageGnssUtil {
    public static long count = 0;

    /**
     * 根据GNSS测量数据列表，计算卫星轨道的平均开普勒轨道元素（COEs）。
     *
     * @param measurementDataList 原始测量数据列表，每个元素包含一个时间点上的GNSS数据。
     * @param node                指定需要检测的节点类型，1代表升交点，2代表降交点。
     * @param maxStep             允许的最大时间步长，用于过滤数据点。
     * @return 一个包含两个列表的数组，第一个列表存放的是平均CIR元素数据，第二个列表存放的是节点CIR元素数据。
     */
    public static Object[] calculateAverageOrbitalElementsForGnss(List<GnssData> measurementDataList, Integer node, Integer maxStep) {
        Object[] result = new Object[2]; // 准备返回的结果数组

        // 初始化平均CIR数据列表
        List<CirData> meanCirDataList = new ArrayList<>();

        // 转换测量数据为CIR型平根
        int errorCount = 0; // 错误数据计数器
        for (GnssData gnssData : measurementDataList) {
            try {
                CirData cirData = transformOsculatingToMeanCir(gnssData);
                meanCirDataList.add(cirData); // 添加到列表中
            } catch (Exception e) {
                // 出错时从列表中移除该测量数据，并打印错误信息
                measurementDataList.remove(gnssData);
                e.printStackTrace();
                errorCount++;
                System.out.println("移除第" + errorCount + "个出错数据");
            }
        }

        // 将原始测量数据转换为CIR瞬根
        List<CirData> osculatingCirDataList = measurementDataList.stream()
                .map(COEsAverageGnssUtil::convertToOsculatingCir)
                .toList();

        /* 绘制曲线图 */
        // GnssData.plotSemiMajorAxis(measurementDataList, osculatingCirDataList); // 半长轴瞬根图
        // GnssData.plotEccentricity(measurementDataList, osculatingCirDataList); // 偏心率瞬根图
        // GnssData.plotInclination(measurementDataList, osculatingCirDataList); // 倾角瞬根图
        // GnssData.plotRaan(measurementDataList, osculatingCirDataList); // 升交点赤经瞬根图
        // GnssData.plotArgumentOfLatitude(measurementDataList, osculatingCirDataList); // 纬度幅角瞬根图

        // 构建CirOrbitElement列表，每个元素包含对应的瞬根和平根数据
        int cirDataLen = osculatingCirDataList.size();
        List<CirOrbitElementData> cirOrbitElementDataList = new ArrayList<>(cirDataLen);
        for (int i = 0; i < cirDataLen; i++) {
            cirOrbitElementDataList.add(new CirOrbitElementData(osculatingCirDataList.get(i), meanCirDataList.get(i)));
        }

        /* 单轨平均计算交点平根 TEST PASS */
        boolean nodeTransformFlag; // 是否检测到交点
        int measurementDataLen = measurementDataList.size();
        List<MeanCirElementData> meanCirElementDataList = new ArrayList<>();
        List<NodeCirElementData> nodeCirElementDataList = new ArrayList<>();
        result[0] = meanCirElementDataList;
        result[1] = nodeCirElementDataList;
        for (int k = 1; k < measurementDataLen; k++) {
            GnssData previous = measurementDataList.get(k - 1);
            GnssData current = measurementDataList.get(k);
            List<GnssData> subMeasurementDataList = null;
            /* 识别交点模式，并检查数据交点附近的数据点时间间隔 */
            nodeTransformFlag = false;
            if ((node == 1 && previous.fz <= 0 && current.fz > 0)
                    || (node == 2 && previous.fz >= 0 && current.fz < 0)) {
                // k-1/k 组合对递归初始化而言更加直观
                // TODO：这里暂时+1，适配Matlab源代码中的错误逻辑，等待廖祥修正
                if (k < 3) { // 交点在数据首部，即在 PosData.z(1:4) 之间存在交点
                    subMeasurementDataList = measurementDataList.subList(k - 1, k + 5 + 1);
                    if (subMeasurementDataList.stream().allMatch(data -> data.secDifference <= maxStep)) { // 连续6个数据点正常
                        nodeTransformFlag = true; // 检测到升交点
                    }
                } else if (k > measurementDataLen - 4) { // 交点在数据尾部，即在 PosData.z(end-3:end) 之间存在交点
                    subMeasurementDataList = measurementDataList.subList(k - 6, k + 1);
                    if (subMeasurementDataList.stream().allMatch(data -> data.secDifference <= maxStep)) { // 连续6个数据点正常
                        nodeTransformFlag = true; // 检测到升交点
                    }
                } else { // 交点在数据中部，绝大多数情况
                    subMeasurementDataList = measurementDataList.subList(k - 3, k + 3 + 1);
                    if (subMeasurementDataList.stream().allMatch(data -> data.secDifference <= maxStep)) { // 连续6个数据点正常
                        nodeTransformFlag = true; // 检测到升交点
                    }
                }
            }

            /* 检测到交点后获取交点处的时间,坐标和轨道瞬/平根 */
            if (subMeasurementDataList != null && nodeTransformFlag) {
                /* 获取交点经度: 插值获得z=0时的地固系x/y值,lon = atan2(y,x), [rad] */
                NodeCirElementData nodeCirElementData = new NodeCirElementData();
                List<Double> subMeasurementDataFzList = subMeasurementDataList.stream()
                        .map(GnssData::getFz)
                        .toList();
                nodeCirElementData.fx = MathUtil.splineInterpolate(subMeasurementDataFzList, subMeasurementDataList.stream().map(GnssData::getFx).toList(), 0);
                nodeCirElementData.fy = MathUtil.splineInterpolate(subMeasurementDataFzList, subMeasurementDataList.stream().map(GnssData::getFy).toList(), 0);
                nodeCirElementData.fz = MathUtil.splineInterpolate(subMeasurementDataFzList, subMeasurementDataList.stream().map(GnssData::getFz).toList(), 0);
                nodeCirElementData.fvx = MathUtil.splineInterpolate(subMeasurementDataFzList, subMeasurementDataList.stream().map(GnssData::getFvx).toList(), 0);
                nodeCirElementData.fvy = MathUtil.splineInterpolate(subMeasurementDataFzList, subMeasurementDataList.stream().map(GnssData::getFvy).toList(), 0);
                nodeCirElementData.fvz = MathUtil.splineInterpolate(subMeasurementDataFzList, subMeasurementDataList.stream().map(GnssData::getFvz).toList(), 0);
                nodeCirElementData.lon = Math.atan2(nodeCirElementData.fy, nodeCirElementData.fx);
                /* 记录数据点z轴位置,数据点索引,并获取每轨交点历元 */
                nodeCirElementData.fz = 0.0;
                nodeCirElementData.kID = k;
                nodeCirElementData.time = MathUtil.splineInterpolate(subMeasurementDataFzList, subMeasurementDataList.stream().map(GnssData::getMjdUtc).toList(), 0);
                nodeCirElementData.sec = (long) Math.ceil(MathUtil.splineInterpolate(subMeasurementDataFzList, subMeasurementDataList.stream().map(e -> e.getSec() * 1.0).toList(), 0));
                /* 提取交点的轨道瞬/平根 */
                GnssData nodeGnssDate = new GnssData()
                        .setFx(nodeCirElementData.fx)
                        .setFy(nodeCirElementData.fy)
                        .setFz(nodeCirElementData.fz)
                        .setFvx(nodeCirElementData.fvx)
                        .setFvy(nodeCirElementData.fvy)
                        .setFvz(nodeCirElementData.fvz)
                        .setMjdUtc(nodeCirElementData.time)
                        .setSec(nodeCirElementData.sec);
                nodeGnssDate = GnssData.transformEcefToEci(nodeGnssDate);
                CirData nodeOsculatingCirData = convertToOsculatingCir(nodeGnssDate);
                CirData nodeMeanCirData = transformOsculatingToMeanCir(nodeGnssDate);
                /* 存储节点瞬/平根 [m, rad] */
                nodeCirElementData.sma = nodeOsculatingCirData.semiMajorAxis;
                nodeCirElementData.ex = nodeOsculatingCirData.eccentricityX;
                nodeCirElementData.ey = nodeOsculatingCirData.eccentricityY;
                nodeCirElementData.inc = nodeOsculatingCirData.inclination;
                nodeCirElementData.raan = nodeOsculatingCirData.raan;
                nodeCirElementData.aol = nodeOsculatingCirData.meanArgumentOfLatitude;
                nodeCirElementData.msma = nodeMeanCirData.semiMajorAxis;
                nodeCirElementData.mex = nodeMeanCirData.eccentricityX;
                nodeCirElementData.mey = nodeMeanCirData.eccentricityY;
                nodeCirElementData.minc = nodeMeanCirData.inclination;
                nodeCirElementData.mraan = nodeMeanCirData.raan;
                nodeCirElementData.maol = nodeMeanCirData.meanArgumentOfLatitude;
                /* 轨道周期计算 [sec] */
                nodeCirElementData.orbPeriod = Math.PI * 2 * Math.sqrt(Math.pow(nodeCirElementData.msma, 3) / Constants.EIGEN5C_EARTH_MU);
                nodeCirElementDataList.add(nodeCirElementData);
            }

            /* 节点平根计算 */
            if (nodeTransformFlag && checkNodeCirElementData(measurementDataList, nodeCirElementDataList, maxStep)) {
                MeanCirElementData meanCirElementData = new MeanCirElementData();
                /* 计算节点周期 */
                int nodeCirElementDataLen = nodeCirElementDataList.size();
                NodeCirElementData lastNodeCirElementData = nodeCirElementDataList.get(nodeCirElementDataLen - 1);
                NodeCirElementData secondLastNodeCirElementData = nodeCirElementDataList.get(nodeCirElementDataLen - 2);
                meanCirElementData.Tj = lastNodeCirElementData.time - secondLastNodeCirElementData.time; // day
                /* 数据点索引与历元获取 */
                int KN1 = secondLastNodeCirElementData.kID;
                int KN2 = lastNodeCirElementData.kID - 1;
                int KN3 = lastNodeCirElementData.kID - secondLastNodeCirElementData.kID + 1;

                List<Double> et = new ArrayList<>();
                et.add(secondLastNodeCirElementData.time);
                for (int i = KN1; i <= KN2; i++) {
                    et.add(measurementDataList.get(i).mjdUtc);
                }
                et.add(lastNodeCirElementData.time);

                /* 执行历元差分均值滤波(以瞬根为输入) */
                List<Double> sma = new ArrayList<>();
                sma.add(secondLastNodeCirElementData.sma);
                for (int i = KN1; i <= KN2; i++) {
                    sma.add(cirOrbitElementDataList.get(i).osculatingCirData.semiMajorAxis);
                }
                sma.add(lastNodeCirElementData.sma);

                List<Double> ex = new ArrayList<>();
                ex.add(secondLastNodeCirElementData.ex);
                for (int i = KN1; i <= KN2; i++) {
                    ex.add(cirOrbitElementDataList.get(i).osculatingCirData.eccentricityX);
                }
                ex.add(lastNodeCirElementData.ex);

                List<Double> ey = new ArrayList<>();
                ey.add(secondLastNodeCirElementData.ey);
                for (int i = KN1; i <= KN2; i++) {
                    ey.add(cirOrbitElementDataList.get(i).osculatingCirData.eccentricityY);
                }
                ey.add(lastNodeCirElementData.ey);

                List<Double> inc = new ArrayList<>();
                inc.add(secondLastNodeCirElementData.inc);
                for (int i = KN1; i <= KN2; i++) {
                    inc.add(cirOrbitElementDataList.get(i).osculatingCirData.inclination);
                }
                inc.add(lastNodeCirElementData.inc);

                /* 计算轨道元素的时间加权平均值 */
                double smam = 0, exm = 0, eym = 0, incm = 0;
                for (int q = 1; q <= KN3; q++) {
                    double det = et.get(q) - et.get(q - 1);
                    smam += (sma.get(q) + sma.get(q - 1)) / 2 * det;
                    exm += (ex.get(q) + ex.get(q - 1)) / 2 * det;
                    eym += (ey.get(q) + ey.get(q - 1)) / 2 * det;
                    incm += (inc.get(q) + inc.get(q - 1)) / 2 * det;
                }
                meanCirElementData.smam = smam / meanCirElementData.Tj;
                meanCirElementData.exm = exm / meanCirElementData.Tj;
                meanCirElementData.eym = eym / meanCirElementData.Tj;
                meanCirElementData.incm = incm / meanCirElementData.Tj;

                /* 执行历元差分均值滤波(以平根为输入) */
                List<Double> mean_sma = new ArrayList<>();
                mean_sma.add(secondLastNodeCirElementData.msma);
                for (int i = KN1; i <= KN2; i++) {
                    mean_sma.add(cirOrbitElementDataList.get(i).meanCirData.semiMajorAxis);
                }
                mean_sma.add(lastNodeCirElementData.msma);

                List<Double> mean_ex = new ArrayList<>();
                mean_ex.add(secondLastNodeCirElementData.mex);
                for (int i = KN1; i <= KN2; i++) {
                    mean_ex.add(cirOrbitElementDataList.get(i).meanCirData.eccentricityX);
                }
                mean_ex.add(lastNodeCirElementData.mex);

                List<Double> mean_ey = new ArrayList<>();
                mean_ey.add(secondLastNodeCirElementData.mey);
                for (int i = KN1; i <= KN2; i++) {
                    mean_ey.add(cirOrbitElementDataList.get(i).meanCirData.eccentricityY);
                }
                mean_ey.add(lastNodeCirElementData.mey);

                List<Double> mean_inc = new ArrayList<>();
                mean_inc.add(secondLastNodeCirElementData.inc);
                for (int i = KN1; i <= KN2; i++) {
                    mean_inc.add(cirOrbitElementDataList.get(i).meanCirData.inclination);
                }
                mean_inc.add(lastNodeCirElementData.inc);

                double mean_smam = 0, mean_exm = 0, mean_eym = 0, mean_incm = 0;

                for (int q = 1; q <= KN3; q++) {
                    double det = et.get(q) - et.get(q - 1);
                    mean_smam += (mean_sma.get(q) + mean_sma.get(q - 1)) / 2 * det;
                    mean_exm += (mean_ex.get(q) + mean_ex.get(q - 1)) / 2 * det;
                    mean_eym += (mean_ey.get(q) + mean_ey.get(q - 1)) / 2 * det;
                    mean_incm += (mean_inc.get(q) + mean_inc.get(q - 1)) / 2 * det;
                }
                meanCirElementData.mean_smam = mean_smam / meanCirElementData.Tj;
                meanCirElementData.mean_exm = mean_exm / meanCirElementData.Tj;
                meanCirElementData.mean_eym = mean_eym / meanCirElementData.Tj;
                meanCirElementData.mean_incm = mean_incm / meanCirElementData.Tj;

                /* 交点处的升交点赤经, [rad] */
                meanCirElementData.mean_raan = nodeCirElementDataList.get(nodeCirElementDataLen - 1).mraan;
                /* 交点处的纬度幅角, [rad] */
                meanCirElementData.mean_aol = nodeCirElementDataList.get(nodeCirElementDataLen - 1).maol;
                /* 换算节点周期, [sec] */
                meanCirElementData.Tj = meanCirElementData.Tj * 86400;
                /* 平根的交点索引 */
                meanCirElementData.ID = nodeCirElementDataLen;
                /* 平根时间, [MJD-UTC] */
                meanCirElementData.time = nodeCirElementDataList.get(nodeCirElementDataLen - 1).time;
                /* 加入List */
                meanCirElementDataList.add(meanCirElementData);
            }
        }
        return result;
    }

    private static boolean checkNodeCirElementData(List<GnssData> measurementDataList, List<NodeCirElementData> nodeCirElementDataList, Integer maxStep) {
        /*
         * 需满足：
         * 1）检测到交点
         * 2）检测到的交点数量不小于2
         * 3）最近两个交点之间的所有相邻数据点之间的时间间隔小于最大允许间隔maxStep
         * 4）两个交点之间的时间间隔小于轨道周期的1.2倍
         * */
        // 判断检测到的交点数量是否小于2
        int nodeCirElementDataLen = nodeCirElementDataList.size();
        if (nodeCirElementDataLen < 2) {
            return false;
        }
        // 判断最近两个交点之间的所有相邻数据点之间的时间间隔小于最大允许间隔maxStep
        Integer secondLastIndex = nodeCirElementDataList.get(nodeCirElementDataLen - 2).kID;
        Integer lastIndex = nodeCirElementDataList.get(nodeCirElementDataLen - 1).kID;
        boolean intervalsOK = true;
        for (int i = secondLastIndex; i < lastIndex; i++) {
            if (measurementDataList.get(i).secDifference > maxStep) {
                intervalsOK = false;
                break;
            }
        }
        if (!intervalsOK) {
            return false;
        }
        /* 判断两个交点之间的时间间隔小于轨道周期的1.2倍 */
        double timeDifference = measurementDataList.get(lastIndex).sec - measurementDataList.get(secondLastIndex).sec;
        return timeDifference < 1.2 * nodeCirElementDataList.get(nodeCirElementDataLen - 1).orbPeriod;
    }

    /**
     * 将惯性系状态矢量转换为CIR型瞬根（以开普勒轨道元素作为代表）。
     * 状态矢量包括卫星的位置和速度。转换后的开普勒轨道元素能更加直观地描述卫星的轨道。
     *
     * @param measurementData 包含测量数据的对象，包括卫星的位置(ix, iy, iz)和速度(ivx, ivy, ivz)，以及观测的时间(sec)
     * @return 转换后的CIR型瞬根数据，包含卫星轨道的开普勒元素
     */
    public static CirData convertToOsculatingCir(GnssData measurementData) {
        // 定义基准时间
        AbsoluteDate baseTime = new AbsoluteDate("2017-01-01T00:00:00.000", TimeScalesFactory.getUTC());
        // 根据测量数据的时间偏移量，计算实际的观测时间
        AbsoluteDate date = baseTime.shiftedBy(measurementData.sec);

        // 根据测量数据创建位置和速度向量
        PVCoordinates pv = new PVCoordinates(
                new Vector3D(measurementData.ix, measurementData.iy, measurementData.iz), // 位置向量
                new Vector3D(measurementData.ivx, measurementData.ivy, measurementData.ivz) // 速度向量
        );

        // 设置使用的惯性参考框架为ICRF
        Frame inertialFrame = FramesFactory.getICRF();

        // 通过位置和速度向量，以及观测时间和地球引力常数，创建笛卡尔轨道对象
        Orbit orbit = new CartesianOrbit(pv, inertialFrame, date, Constants.WGS84_EARTH_MU);

        // 将笛卡尔轨道对象转换为开普勒轨道对象
        KeplerianOrbit keplerianOrbit = (KeplerianOrbit) OrbitType.KEPLERIAN.convertType(orbit);

        // 从开普勒轨道对象中提取轨道元素
        double semiMajorAxis = keplerianOrbit.getA(); // 半长轴
        double eccentricityX = keplerianOrbit.getE() * Math.cos(keplerianOrbit.getPerigeeArgument()); // 偏心率向量的x分量
        double eccentricityY = keplerianOrbit.getE() * Math.sin(keplerianOrbit.getPerigeeArgument()); // 偏心率向量的y分量
        double inclination = keplerianOrbit.getI(); // 倾角
        double raan = keplerianOrbit.getRightAscensionOfAscendingNode(); // 升交点赤经
        // 通过计算轨道的平近点角（Mean Anomaly）和近地点幅角（Argument of Perigee），然后将它们相加来间接获得平纬度幅角，如果不在0到2π范围内，通过调整使其符合范围
        double meanArgumentOfLatitude = MatlabUtil.mod(keplerianOrbit.getMeanAnomaly() + keplerianOrbit.getPerigeeArgument(), 2 * Math.PI);

        // 返回包含转换后开普勒轨道元素的CIR型瞬根数据对象
        return new CirData(AbsoluteDateUtil.toUTCLocaldateTime(date), semiMajorAxis, eccentricityX, eccentricityY, inclination, raan, meanArgumentOfLatitude);
    }

    /**
     * 将瞬根轨道参数（Osculating Orbit Parameters）转换为平根轨道参数（Mean Orbit Parameters）。
     * 瞬根轨道参数是指在特定时刻，考虑到所有微小扰动影响下的轨道参数，而平根轨道参数是对轨道参数进行平均，
     * 忽略短周期和长周期扰动后的结果，常用于长期轨道预测。
     *
     * @param measurementData 包含GNSS测量数据的对象，其中包含卫星的位置和速度信息
     * @return 转换后的平根轨道参数数据对象
     */
    private static CirData transformOsculatingToMeanCir(GnssData measurementData) {
        // 初始化基准时间，并根据测量数据计算出具体的测量时间
        AbsoluteDate baseTime = new AbsoluteDate("2017-01-01T00:00:00.000", TimeScalesFactory.getUTC());
        AbsoluteDate date = baseTime.shiftedBy(measurementData.sec);

        // 根据测量数据创建位置向量和速度向量
        PVCoordinates pv = new PVCoordinates(
                new Vector3D(measurementData.ix, measurementData.iy, measurementData.iz), // 位置向量
                new Vector3D(measurementData.ivx, measurementData.ivy, measurementData.ivz) // 速度向量
        );

        // 使用ICRF（国际天球参考框架）作为惯性参考框架
        Frame inertialFrame = FramesFactory.getICRF();

        // 根据位置、速度、时间和引力常数创建笛卡尔轨道对象
        Orbit orbit = new CartesianOrbit(pv, inertialFrame, date, Constants.WGS84_EARTH_MU);

        // 将笛卡尔轨道转换为开普勒轨道，获取开普勒轨道参数
        KeplerianOrbit keplerianOrbit = (KeplerianOrbit) OrbitType.KEPLERIAN.convertType(orbit);

        // 设置收敛阈值和最大迭代次数，用于计算平根轨道
        double epsilon = 1e-10; // 收敛阈值
        int maxIterations = 100; // 最大迭代次数

        // 使用Eckstein-Hechler Propagator计算平根轨道参数
        CircularOrbit circularOrbit = EcksteinHechlerPropagator.computeMeanOrbit(keplerianOrbit,
                Constants.EIGEN5C_EARTH_EQUATORIAL_RADIUS,
                Constants.EIGEN5C_EARTH_MU,
                Constants.EIGEN5C_EARTH_C20,
                Constants.EIGEN5C_EARTH_C30,
                Constants.EIGEN5C_EARTH_C40,
                Constants.EIGEN5C_EARTH_C50,
                Constants.EIGEN5C_EARTH_C60,
                epsilon,
                maxIterations);

        // 将计算出的平根轨道参数转换回开普勒轨道参数
        keplerianOrbit = (KeplerianOrbit) OrbitType.KEPLERIAN.convertType(circularOrbit);

        // 从开普勒轨道参数中提取并计算所需的平根CIR数据
        double semiMajorAxis = keplerianOrbit.getA(); // 半长轴
        double eccentricityX = keplerianOrbit.getE() * Math.cos(keplerianOrbit.getPerigeeArgument()); // 偏心率向量的x分量，e*cos(ω)
        double eccentricityY = keplerianOrbit.getE() * Math.sin(keplerianOrbit.getPerigeeArgument()); // 偏心率向量的y分量，e*sin(ω)
        double inclination = keplerianOrbit.getI(); // 倾角
        double raan = keplerianOrbit.getRightAscensionOfAscendingNode(); // 升交点赤经

        // 通过计算轨道的平近点角（Mean Anomaly）和近地点幅角（Argument of Perigee），然后将它们相加来间接获得平纬度幅角，确保其在0到2π的范围内
        double meanArgumentOfLatitude = MatlabUtil.mod(keplerianOrbit.getMeanAnomaly() + keplerianOrbit.getPerigeeArgument(), 2 * Math.PI);

        // 返回包含平根轨道参数的数据对象
        return new CirData(AbsoluteDateUtil.toUTCLocaldateTime(date), semiMajorAxis, eccentricityX, eccentricityY, inclination, raan, meanArgumentOfLatitude);
    }
}
