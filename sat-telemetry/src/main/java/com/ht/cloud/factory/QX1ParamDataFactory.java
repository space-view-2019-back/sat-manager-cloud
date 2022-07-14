package com.ht.cloud.factory;

import com.ht.cloud.bo.orbit.GPSData;
import com.ht.cloud.bo.orbit.OrbitElement;
import com.ht.cloud.bo.orbit.OrbitParam;
import com.ht.cloud.entity.BCustomizedParam;
import com.ht.cloud.exception.ParamDataNullException;
import com.ht.cloud.utils.*;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2022-06-20
 **/

public class QX1ParamDataFactory extends CustomizedParamDataFactory {
    public QX1ParamDataFactory(Long telemetryId, BCustomizedParam param, LocalDateTime satelliteTime, LocalDateTime insertTime) {
        super(telemetryId, param, satelliteTime, insertTime);
    }

    /**
     * 生成三轴欧拉角绝对值1
     */
    public Double produceEu1() throws ParamDataNullException {
        return this.produceEu(0);
    }

    /**
     * 生成三轴欧拉角绝对值2
     */
    public Double produceEu2() throws ParamDataNullException {
        return this.produceEu(1);
    }

    /**
     * 生成三轴欧拉角绝对值3
     */
    public Double produceEu3() throws ParamDataNullException {
        return this.produceEu(2);
    }

    /**
     * 计算三轴欧拉角绝对值
     */
    private double produceEu(int index) throws ParamDataNullException {
        /* 以下基准时间和参数均为QX-1的 */
        LocalDateTime baseTime = DateUtil.toLocalDateTime("2012-07-01 00:00:00", "yyyy-MM-dd HH:mm:ss");
        LocalDateTime satelliteTime = this.getSatelliteTime().minusHours(8); // 星时UTC
        double gpsTime = Duration.between(baseTime, satelliteTime).getSeconds(); // GPS时间

        Long satelliteId = this.getSatelliteId();
        Float za031 = ServiceUtil.getCustomRedisService().getTelemetryParamValueStrictly(satelliteId, "ZA031").floatValue();
        Float za032 = ServiceUtil.getCustomRedisService().getTelemetryParamValueStrictly(satelliteId, "ZA032").floatValue();
        Float za033 = ServiceUtil.getCustomRedisService().getTelemetryParamValueStrictly(satelliteId, "ZA033").floatValue();
        Float za034 = ServiceUtil.getCustomRedisService().getTelemetryParamValueStrictly(satelliteId, "ZA034").floatValue();
        Float[] Qbi = new Float[]{za031, za032, za033, za034}; // 闭环使用四元数Qbi(ZA031~ZA034)
        Float ys003 = ServiceUtil.getCustomRedisService().getTelemetryParamValueStrictly(satelliteId, "YS003").floatValue();
        Float ys004 = ServiceUtil.getCustomRedisService().getTelemetryParamValueStrictly(satelliteId, "YS004").floatValue();
        Float ys005 = ServiceUtil.getCustomRedisService().getTelemetryParamValueStrictly(satelliteId, "YS005").floatValue();
        Float[] gpsR = new Float[]{ys003, ys004, ys005}; // YS003-YS005
        Float ys006 = ServiceUtil.getCustomRedisService().getTelemetryParamValueStrictly(satelliteId, "YS006").floatValue();
        Float ys007 = ServiceUtil.getCustomRedisService().getTelemetryParamValueStrictly(satelliteId, "YS007").floatValue();
        Float ys008 = ServiceUtil.getCustomRedisService().getTelemetryParamValueStrictly(satelliteId, "YS008").floatValue();
        Float[] gpsV = new Float[]{ys006, ys007, ys008}; // YS006-YS008

        /* 计算各种儒略日 */
        final double dT_UTCTAI = 37;
        double JdTDB = OrbitDateUtil.toJDTDB(satelliteTime, dT_UTCTAI);
        final double dT = 0.591162;
        double JdUT1 = OrbitDateUtil.toJDUT1(satelliteTime, dT);
        double JC = OrbitDateUtil.getJC(satelliteTime, dT_UTCTAI);

        /* 计算格林尼治平恒星时(h) */
        Double dGMST = OrbitUtil.GMST(JdUT1, JC);

        /* 计算J2000到ECF的旋转四元数，获取qQEI */
        Float[] qQEI = new Float[4];
        OrbitUtil.J20002ECF(JdTDB, dGMST, qQEI);

        /* GPS数据转换，获取Ri、Vi和OE */
        // 构建GPSData
        GPSData gpsData = new GPSData();
        gpsData.setR(gpsR);
        gpsData.setV(gpsV);
        gpsData.setBFlagValid(true);
        gpsData.setGPSTime(gpsTime);  // YS001的值，绝对定位时间整秒
        // 进行GPS数据转换
        Float[] Ri = new Float[3];
        Float[] Vi = new Float[3];
        OrbitElement OE_GPS = new OrbitElement();
        OrbitParam OrbPram_GPS = new OrbitParam();
        OrbitUtil.GPSConversion(gpsData, true, qQEI, Ri, Vi, null, OE_GPS, OrbPram_GPS);

        /* 计算轨道系相对惯性系的姿态四元素Qoi */
        // 获取Qoi
        Float[] h = new Float[3];
        Float[] Qoi = new Float[4];
        OrbitUtil.OrbFrame(OE_GPS, null, Ri, Vi, h, Qoi, null);

        /* 计算Qoi和闭环使用四元数Qbi(ZA031~ZA034)的误差四元数Qerr */
        Float[] Qerr = new Float[4];
        OrbitMathUtil.QConjProd(Qoi, Qbi, Qerr);

        /* 误差四元数Qerr转三轴欧拉角 */
        Float[][] pMtx = OrbitMathUtil.Q2C(Qerr);
        Float[] EU = new Float[3];
        OrbitMathUtil.C2Eu321(pMtx, EU);

        return EU[index].doubleValue();
    }
}
