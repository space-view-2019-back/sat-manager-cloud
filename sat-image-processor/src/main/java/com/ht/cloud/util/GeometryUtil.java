package com.ht.cloud.util;

import com.ht.cloud.bo.CameraData;
import com.ht.cloud.bo.GnssData;
import com.ht.cloud.bo.SensorData;
import com.ht.cloud.enums.SatelliteEnum;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
public class GeometryUtil {

    public static BigDecimal b180 = BigDecimal.valueOf(180), b2 = BigDecimal.valueOf(2), curTime = BigDecimal.ONE;

    /**
     * 使用拉格朗日插值法计算卫星平台瞬间的位置与速度信息
     *
     * @param timestamp
     * @param gnssMap
     * @return
     */
    public static BigDecimal[] calcGNSS(BigDecimal timestamp, Map<BigDecimal, GnssData> gnssMap) {
        log.info("calcGNSS ==>> {}", timestamp);
        BigDecimal[] neighbors = calcNeighbor(timestamp, gnssMap);
        log.info("最近GNSS时间戳  ==>> {}", JacksonUtil.toJsonString(neighbors));
        BigDecimal[] weights = calcWeight(timestamp, neighbors);
        Map<BigDecimal, BigDecimal> weightDict = bigDecimalTransMap(neighbors, weights);
        // satelliteX satelliteY satelliteZ
        BigDecimal[] gnssParam = ArrayUtils.newArray(3);
        for (BigDecimal timeKey : weightDict.keySet()) {
            gnssParam[0] = BigDecimalUtil.add(gnssParam[0], BigDecimalUtil.multiply(weightDict.get(timeKey), gnssMap.get(timeKey).getSatelliteX()));
            gnssParam[1] = BigDecimalUtil.add(gnssParam[1], BigDecimalUtil.multiply(weightDict.get(timeKey), gnssMap.get(timeKey).getSatelliteY()));
            gnssParam[2] = BigDecimalUtil.add(gnssParam[2], BigDecimalUtil.multiply(weightDict.get(timeKey), gnssMap.get(timeKey).getSatelliteZ()));
        }
        return gnssParam;
    }


    public static <T> T getNearData(BigDecimal timestamp, Map<BigDecimal, T> dataMap) {
        List<BigDecimal> timeList = dataMap.keySet().stream().sorted().collect(Collectors.toList());
        BigDecimal checkTime = timeList.get(0);
        for (BigDecimal time : timeList) {
            if (BigDecimalUtil.gt(time, timestamp)) {
                checkTime = time;
            }
        }
        return dataMap.get(checkTime);
    }


    private static Map<BigDecimal, BigDecimal> bigDecimalTransMap(BigDecimal[] d1, BigDecimal[] d2) {
        if (d1.length != d1.length) {
            log.error("BigDecimalTransMap length error");
            return null;
        }
        Map<BigDecimal, BigDecimal> retMap = new HashMap<>();
        for (int index = 0; index < d1.length; index++) {
            retMap.put(d1[index], d2[index]);
        }
        return retMap;
    }

    /**
     * 使用拉格朗日插值方法模拟各时间戳的权重
     *
     * @param timestamp
     * @param neighbors
     * @return
     */
    private static BigDecimal[] calcWeight(BigDecimal timestamp, BigDecimal[] neighbors) {
        BigDecimal[] weights = ArrayUtils.newArray(neighbors.length);
        for (int index = 0; index < neighbors.length; index++) {
            BigDecimal numerator = BigDecimal.ONE, denominator = BigDecimal.ONE;
            for (int subIndex = 0; subIndex < neighbors.length; subIndex++) {
                if (index == subIndex) {
                    continue;
                }
                numerator = BigDecimalUtil.multiply(numerator, BigDecimalUtil.subtract(timestamp, neighbors[subIndex]));
                denominator = BigDecimalUtil.multiply(denominator, BigDecimalUtil.subtract(neighbors[index], neighbors[subIndex]));
            }
            weights[index] = BigDecimalUtil.divide(numerator, denominator);
        }
        return weights;
    }

    /**
     * 获取成像时间戳的最近GNSS时间戳
     *
     * @param calcTamp
     * @param gnssMap
     * @return
     */
    private static BigDecimal[] calcNeighbor(BigDecimal calcTamp, Map<BigDecimal, GnssData> gnssMap) {
        BigDecimal timestamp = calcTamp.setScale(0, BigDecimal.ROUND_FLOOR);
        BigDecimal[] timeValues = {timestamp,
                BigDecimalUtil.add(timestamp, 1),
                BigDecimalUtil.add(timestamp, -1),
                BigDecimalUtil.add(timestamp, 2),
                BigDecimalUtil.add(timestamp, -2),
                BigDecimalUtil.add(timestamp, 3),
                BigDecimalUtil.add(timestamp, -3),
                BigDecimalUtil.add(timestamp, 4),
                BigDecimalUtil.add(timestamp, -4),
                BigDecimalUtil.add(timestamp, 5),
                BigDecimalUtil.add(timestamp, -5),
                BigDecimalUtil.add(timestamp, 6)};
        int index = 0, size = 6;
        List<BigDecimal> neighbors = new ArrayList<>();
        for (BigDecimal time : timeValues) {
            if (gnssMap.get(time) != null) {
                neighbors.add(time);
                index++;
                if (index >= size) {
                    break;
                }
            }
        }
        return neighbors.toArray(new BigDecimal[neighbors.size()]);
    }

    /**
     * 使用球面线性插值模型模拟各矢量的权重
     *
     * @param timestamp
     * @param dataMap
     * @return
     */
    public static BigDecimal[] calcSphere(BigDecimal timestamp, Map<BigDecimal, SensorData> dataMap) {
        BigDecimal[] neighbors = calcNeigh(timestamp, dataMap);
        BigDecimal timestampLeft = neighbors[0], timestampRight = neighbors[1];
        SensorData left = dataMap.get(timestampLeft), right = dataMap.get(timestampRight);
        BigDecimal summary = BigDecimalUtil.add(
                BigDecimalUtil.multiply(left.getSensor_q1(), right.getSensor_q1()),
                BigDecimalUtil.multiply(left.getSensor_q2(), right.getSensor_q2()),
                BigDecimalUtil.multiply(left.getSensor_q3(), right.getSensor_q3()),
                BigDecimalUtil.multiply(left.getSensor_q4(), right.getSensor_q4()));
        BigDecimal[] leftQ = {left.getSensor_q4(), left.getSensor_q1(), left.getSensor_q2(), left.getSensor_q3()};
        BigDecimal leftb = PythonHttpUtil.linalgNorm(leftQ);

        BigDecimal[] rightQ = {right.getSensor_q4(), right.getSensor_q1(), right.getSensor_q2(), right.getSensor_q3()};
        BigDecimal righb = PythonHttpUtil.linalgNorm(rightQ);

        summary = BigDecimalUtil.divide(summary, BigDecimalUtil.multiply(leftb, righb));

        BigDecimal theta = BigDecimalUtil.acos(summary);
        BigDecimal ratio = BigDecimalUtil.divide(BigDecimalUtil.subtract(timestamp, timestampLeft), BigDecimalUtil.subtract(timestampRight, timestampLeft));

        BigDecimal ratioLeft = BigDecimalUtil.divide(BigDecimalUtil.sin(BigDecimalUtil.subtract(BigDecimal.valueOf(1), ratio).multiply(theta)), BigDecimalUtil.sin(theta));
        BigDecimal ratioRight = BigDecimalUtil.divide(BigDecimalUtil.sin(ratio.multiply(theta)), BigDecimalUtil.sin(theta));
        BigDecimal[] ret = ArrayUtils.newArray(4);
        ret[0] = BigDecimalUtil.add(ratioLeft.multiply(left.getSensor_q4()), ratioRight.multiply(right.getSensor_q4()));
        ret[1] = BigDecimalUtil.add(ratioLeft.multiply(left.getSensor_q1()), ratioRight.multiply(right.getSensor_q1()));
        ret[2] = BigDecimalUtil.add(ratioLeft.multiply(left.getSensor_q2()), ratioRight.multiply(right.getSensor_q2()));
        ret[3] = BigDecimalUtil.add(ratioLeft.multiply(left.getSensor_q3()), ratioRight.multiply(right.getSensor_q3()));
        return ret;
    }

    /**
     * 获取成像时间戳的最近星敏时间戳
     *
     * @param timestamp
     * @param dataMap
     * @return
     */
    private static BigDecimal[] calcNeigh(BigDecimal timestamp, Map<BigDecimal, SensorData> dataMap) {
        BigDecimal[] ret = ArrayUtils.newArray(2);
        BigDecimal[] arr = dataMap.keySet().stream().map(s -> s).toArray(BigDecimal[]::new);
        Arrays.sort(arr);
        int index = ArrayUtils.binaryLikeSearch(arr, 0, arr.length - 1, timestamp);
        index = (index == 0) ? 1 : index;
        try {
            ret[0] = arr[index - 1];
            ret[1] = arr[index];
        } catch (Exception e) {
            ret[0] = arr[0];
            ret[1] = arr[0];
        }
        log.info("{} calcNeigh \b==>>src {} \n calc=> {}", timestamp, JacksonUtil.toJsonString(arr), index);
        return ret;
    }

    /**
     * 使用双星敏四元数计算物方的经纬度信息
     *
     * @param cameraData
     * @param position
     * @param altitude
     * @param sensorA
     * @param sensorB
     * @param subCod
     * @return
     */
    public static BigDecimal[] calcQuaternion(CameraData cameraData, BigDecimal[] position, BigDecimal altitude, BigDecimal[] sensorA, BigDecimal[] sensorB, int[] subCod) {
        BigDecimal[] pixel_location = imageLocate(cameraData, subCod[0], subCod[1]);
        BigDecimal[][] camera2body_trans = camera2body(cameraData);
        BigDecimal[][] body2eci_trans = body2eci(cameraData, sensorA, sensorB);
        BigDecimal[][] eci2ecef_trans = eci2ecef(cameraData.getUtcTime());
        BigDecimal[][] attitude_trans = ArrayUtils.dot(ArrayUtils.dot(eci2ecef_trans, body2eci_trans), camera2body_trans);
        BigDecimal[] attitude_vector = ArrayUtils.flatten(ArrayUtils.dot(attitude_trans, ArrayUtils.reshape(pixel_location, 3, 1)));
        BigDecimal[] target_vector = equationSolver(altitude, attitude_vector, position);
        return ecef2geodetic(target_vector);
    }

    private static BigDecimal[] equationSolver(BigDecimal altitude, BigDecimal[] attitude_vector, BigDecimal[] position) {
        BigDecimal[] target_vector = ArrayUtils.newArray(3);
        BigDecimal A = BigDecimalUtil.add(altitude, 6378137.0), B = BigDecimalUtil.add(altitude, 6356752.3);
        BigDecimal x = attitude_vector[0], y = attitude_vector[1], z = attitude_vector[2],
                X = position[0], Y = position[1], Z = position[2];
        BigDecimal a =
                BigDecimalUtil.divide(BigDecimalUtil.pow(x, 2).add(BigDecimalUtil.pow(y, 2)), BigDecimalUtil.pow(A, 2)).add(
                        BigDecimalUtil.divide(BigDecimalUtil.pow(z, 2), BigDecimalUtil.pow(B, 2)));
        BigDecimal b = BigDecimalUtil.divide(BigDecimalUtil.multiply(X, x).add(BigDecimalUtil.multiply(Y, y)).multiply(b2), BigDecimalUtil.pow(A, 2)).add(
                BigDecimalUtil.divide(BigDecimalUtil.multiply(b2, Z, z), BigDecimalUtil.pow(B, 2)));
        BigDecimal c = BigDecimalUtil.add(BigDecimalUtil.divide(BigDecimalUtil.add(BigDecimalUtil.pow(X, 2), BigDecimalUtil.pow(Y, 2)), BigDecimalUtil.pow(A, 2)), BigDecimalUtil.divide(BigDecimalUtil.pow(Z, 2), BigDecimalUtil.pow(B, 2)), BigDecimal.ONE.negate());
        BigDecimal temp = BigDecimalUtil.add(BigDecimalUtil.pow(b, 2), BigDecimalUtil.multiply(BigDecimal.valueOf(4), a, c).negate());
        if (BigDecimalUtil.le(temp, BigDecimal.ZERO))
            return target_vector;
        BigDecimal ans1 = BigDecimalUtil.divide(BigDecimalUtil.add(b.negate(), BigDecimalUtil.sqrt(temp).negate()), BigDecimalUtil.multiply(b2, a)),
                ans2 = BigDecimalUtil.divide(BigDecimalUtil.add(b.negate(), BigDecimalUtil.sqrt(temp)), BigDecimalUtil.multiply(b2, a));
        BigDecimal ans = BigDecimalUtil.le(ans1, ans2) ? ans1 : ans2;
        return ArrayUtils.add(ArrayUtils.mul(attitude_vector, ans), position);
    }

    /**
     * WGS84地心直角坐标系到WGS84地理坐标系转换
     *
     * @param ecefPosition
     * @return
     */
    private static BigDecimal[] ecef2geodetic(BigDecimal[] ecefPosition) {
        return PythonHttpUtil.ecef2geodetic(ecefPosition[0], ecefPosition[1], ecefPosition[2]);
    }


    /**
     * J2000地心惯性协议坐标系到WGS84地心直角坐标系转换
     *
     * @param utcTimestamp
     * @return
     */
    private static BigDecimal[][] eci2ecef(BigDecimal utcTimestamp) {
        return PythonHttpUtil.eci2ecef(utcTimestamp);
    }


    private static BigDecimal[][] body2eci(CameraData cameraData, BigDecimal[] sensorA, BigDecimal[] sensorB) {
        BigDecimal[] quaternionABody = sensor2bodyQuaternion(cameraData, true);
        BigDecimal[] quaternionBBody = sensor2bodyQuaternion(cameraData, false);
        BigDecimal[] qAbody2eci = multiplication(sensorA, quaternionABody);
        BigDecimal[] qBbody2eci = multiplication(sensorB, quaternionBBody);
        BigDecimal[][] quaternionMatrix = ArrayUtils.mergeArray(qAbody2eci, qBbody2eci);
        BigDecimal[] quaternionBody2eci = PythonHttpUtil.averageQuaternions(quaternionMatrix);
        return ArrayUtils.T(quaternion2attitude(quaternionBody2eci));
    }


    /**
     * 四元数转换为欧拉旋转矩阵（标量在前）
     *
     * @return
     */
    private static BigDecimal[][] quaternion2attitude(BigDecimal[] quaternion) {
        BigDecimal q4 = quaternion[0], q1 = quaternion[1], q2 = quaternion[2], q3 = quaternion[3];
        BigDecimal[][] quaternionTrans = ArrayUtils.newArray(3, 3);
        quaternionTrans[0][0] = BigDecimalUtil.add(BigDecimalUtil.pow(q1, 2), BigDecimalUtil.pow(q2, 2).negate(), BigDecimalUtil.pow(q3, 2).negate(), BigDecimalUtil.pow(q4, 2));
        quaternionTrans[0][1] = BigDecimalUtil.multiply(2, BigDecimalUtil.add(BigDecimalUtil.multiply(q1, q2), BigDecimalUtil.multiply(q3, q4)));
        quaternionTrans[0][2] = BigDecimalUtil.multiply(2, BigDecimalUtil.subtract(BigDecimalUtil.multiply(q1, q3), BigDecimalUtil.multiply(q2, q4)));
        quaternionTrans[1][0] = BigDecimalUtil.multiply(2, BigDecimalUtil.subtract(BigDecimalUtil.multiply(q1, q2), BigDecimalUtil.multiply(q3, q4)));
        quaternionTrans[1][1] = BigDecimalUtil.add(BigDecimalUtil.pow(q1, 2).negate(), BigDecimalUtil.pow(q2, 2), BigDecimalUtil.pow(q3, 2).negate(), BigDecimalUtil.pow(q4, 2));
        quaternionTrans[1][2] = BigDecimalUtil.multiply(2, BigDecimalUtil.add(BigDecimalUtil.multiply(q2, q3), BigDecimalUtil.multiply(q1, q4)));
        quaternionTrans[2][0] = BigDecimalUtil.multiply(2, BigDecimalUtil.add(BigDecimalUtil.multiply(q1, q3), BigDecimalUtil.multiply(q2, q4)));
        quaternionTrans[2][1] = BigDecimalUtil.multiply(2, BigDecimalUtil.subtract(BigDecimalUtil.multiply(q2, q3), BigDecimalUtil.multiply(q1, q4)));
        quaternionTrans[2][2] = BigDecimalUtil.add(BigDecimalUtil.pow(q1, 2).negate(), BigDecimalUtil.pow(q2, 2).negate(), BigDecimalUtil.pow(q3, 2), BigDecimalUtil.pow(q4, 2));
        return quaternionTrans;
    }


    private static BigDecimal[] multiplication(BigDecimal[] sensor, BigDecimal[] body) {
        BigDecimal q0 = sensor[0], q1 = sensor[1], q2 = sensor[2], q3 = sensor[3];
        BigDecimal p0 = body[0], p1 = body[1], p2 = body[2], p3 = body[3];
        BigDecimal r0 = BigDecimalUtil.add(BigDecimalUtil.multiply(q0, p0), BigDecimalUtil.multiply(q1, p1).negate(), BigDecimalUtil.multiply(q2, p2).negate(), BigDecimalUtil.multiply(q3, p3).negate());
        BigDecimal r1 = BigDecimalUtil.add(BigDecimalUtil.multiply(q1, p0), BigDecimalUtil.multiply(q0, p1), BigDecimalUtil.multiply(q3, p2).negate(), BigDecimalUtil.multiply(q2, p3));
        BigDecimal r2 = BigDecimalUtil.add(BigDecimalUtil.multiply(q2, p0), BigDecimalUtil.multiply(q3, p1), BigDecimalUtil.multiply(q0, p2), BigDecimalUtil.multiply(q1, p3).negate());
        BigDecimal r3 = BigDecimalUtil.add(BigDecimalUtil.multiply(q3, p0), BigDecimalUtil.multiply(q2, p1).negate(), BigDecimalUtil.multiply(q1, p2), BigDecimalUtil.multiply(q0, p3));
        BigDecimal[] ret = {r0, r1, r2, r3};
        return ret;
    }


    private static BigDecimal[] sensor2bodyQuaternion(CameraData cameraData, boolean isSensorA) {
        double[] quaternion = null;
        if (SatelliteEnum.HN01.equals(cameraData.getSatellite())) {
            if (isSensorA) {
                quaternion = new double[]{-0.313728420156838, 0.862705194003492, -0.275432314827928, 0.285396662849771};
            } else {
                quaternion = new double[]{-0.283305726644662, -0.276525049520388, 0.863427008602928, 0.312674869932234};
            }
        } else {
            if (isSensorA) {
                quaternion = new double[]{-0.129598819754502, 0.868896620916705, 0.314315142924037, 0.359762167888063};
            } else {
                quaternion = new double[]{-0.359229609237426, 0.319256406289949, 0.867351424519257, 0.129348193901051};
            }
        }
        quaternion[1] = -quaternion[1];
        quaternion[2] = -quaternion[2];
        quaternion[3] = -quaternion[3];
        return ArrayUtils.transBigDecimalArrays(quaternion);
    }


    private static boolean isCamera1(CameraData cameraData) {
        return cameraData.getCameraID().equals("1");
    }

    /**
     * 相机坐标系下图像像素的位置信息
     *
     * @param cameraData
     * @param sample
     * @param line
     * @return
     */
    private static BigDecimal[] imageLocate(CameraData cameraData, int sample, int line) {
        double x = 0, y = 0, focalLength = 0;
        if (SatelliteEnum.HN01.equals(cameraData.getSatellite())) {
            if (isCamera1(cameraData)) {
                x = -0.000000001137 * (sample * sample) + 0.000058353740 * sample - 4.951677297874;
                y = -0.003503842682 * sample + 42.341053090394;
                focalLength = 350.634;
            } else {
                x = -0.000000001285 * (sample * sample) + 0.000061620286 * sample + 1.377794980394;
                y = -0.003504566472 * sample + 41.945730795053;
                focalLength = 352.896;
            }
        } else {
            //HN02
            if ("push".equals(cameraData.getWork_mode())) {
                x = 0.00000;
                y = -0.00461901 * sample * 2 + 17.79499881;
            } else if ("slice".equals(cameraData.getWork_mode())) {
                x = (3002 - line) * 0.0046;
                y = (3960 - sample) * 0.0046;
            } else {
                x = (1080 - line) * 0.0046;
                y = (1920 - sample) * 0.0046;
            }
            focalLength = 1500;
        }
        BigDecimal[] pixelLocation = {new BigDecimal(x), new BigDecimal(y), new BigDecimal(focalLength)};
        return ArrayUtils.div(pixelLocation, new BigDecimal(1000));
    }

    /**
     * 相机坐标系到卫星本体坐标系转换（多光谱相机安装矩阵）
     *
     * @param cameraData
     * @return
     */
    private static BigDecimal[][] camera2body(CameraData cameraData) {
        if (SatelliteEnum.HN01.equals(cameraData.getSatellite())) {
            if (isCamera1(cameraData)) {
                double[][] body2cameraTransform = {{0.999959737119903, -0.005853547247922, -0.000834375878138},
                        {0.005857397938850, 0.999971825213497, 0.004693413084377},
                        {0.000401219972118, 0.002254261571917, 0.999996440106007}};
                return ArrayUtils.T(body2cameraTransform);
            } else {
                double[][] body2cameraTransform = {{0.997638395447969, -0.006148826118643, 0.068145085495974},
                        {0.005865902103129, 0.999973363353891, 0.004344345147858},
                        {-0.068133782511131, 0.002069284857945, 0.997674039307597}};
                return ArrayUtils.T(body2cameraTransform);
            }
        }
        double[][] body2cameraTransform = {{0.999996507865434, 0.002637538507550, -0.000167377074485},
                {-0.002637713039868, 0.999996288663977, -0.000682249151678},
                {0.000165457212334, 0.000682598217447, 0.999999753250381}};
        return ArrayUtils.T(body2cameraTransform);
    }
}
