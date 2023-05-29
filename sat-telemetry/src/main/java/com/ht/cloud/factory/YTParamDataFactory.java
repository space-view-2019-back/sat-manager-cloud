package com.ht.cloud.factory;

import com.ht.cloud.bo.orekit.TLE;
import com.ht.cloud.bo.param.ProtocolParam;
import com.ht.cloud.entity.BCustomizedParam;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTle;
import com.ht.cloud.exception.ParamDataNullException;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.TelemetryCacheUtil;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2022-06-20
 **/

@Getter
@Setter
public class YTParamDataFactory extends CustomizedParamDataFactory {
    private Long satelliteId;

    public YTParamDataFactory(BSatellite satellite, BCustomizedParam param, ProtocolParam.ParamDataConfig paramDataConfig) {
        super(satellite, param, paramDataConfig);
        this.satelliteId = this.getSatellite().getId();
    }

    /**
     * 计算△a
     */
    public Double produceDeltaA() throws ParamDataNullException {
        LocalDateTime satelliteTime = TelemetryCacheUtil.getSatelliteTime(satelliteId, true);
        BTle bTle = ServiceUtil.serviceUtil.tleService.getLatest(satelliteId, satelliteTime);
        TLE tle = new TLE(bTle.getTleLine1(), bTle.getTleLine2());

        double zd063 = TelemetryCacheUtil.getParamValueStrictly(this.satelliteId, "ZD063");
        double revsPerDay = tle.getRevsPerDay();
        return Math.abs((zd063 / 1000) - (42241.097730 / Math.pow(revsPerDay, 2.0 / 3.0)));
    }

    /**
     * 计算△u
     */
    public Double produceDeltaU() throws ParamDataNullException {
        LocalDateTime satelliteTime = TelemetryCacheUtil.getSatelliteTime(satelliteId, true);
        BTle bTle = ServiceUtil.serviceUtil.tleService.getLatest(satelliteId, satelliteTime);
        TLE tle = new TLE(bTle.getTleLine1(), bTle.getTleLine2());

        double epoch = tle.getEpoch();
        double perigeeArgumentDeg = tle.getPerigeeArgumentDeg();
        double meanAnomalyDeg = tle.getMeanAnomalyDeg();
        double revsPerDay = tle.getRevsPerDay();

        double zd062 = TelemetryCacheUtil.getParamValueStrictly(this.satelliteId, "ZD062");
        double yy001 = TelemetryCacheUtil.getParamValueStrictly(this.satelliteId, "YY001");
        double yy002 = TelemetryCacheUtil.getParamValueStrictly(this.satelliteId, "YY002");
        return Math.abs(zd062 - (perigeeArgumentDeg + meanAnomalyDeg + (revsPerDay / 240.0) * (yy001 + (yy002 / 1000) - 86400 * (2190 + epoch))) % 360);
    }

    /**
     * 计算△Ω
     */
    public Double produceDeltaΩ() throws ParamDataNullException {
        LocalDateTime satelliteTime = TelemetryCacheUtil.getSatelliteTime(satelliteId, true);
        BTle bTle = ServiceUtil.serviceUtil.tleService.getLatest(satelliteId, satelliteTime);
        TLE tle = new TLE(bTle.getTleLine1(), bTle.getTleLine2());

        double zd059 = TelemetryCacheUtil.getParamValueStrictly(this.satelliteId, "ZD059");
        double yy001 = TelemetryCacheUtil.getParamValueStrictly(this.satelliteId, "YY001");
        double yy002 = TelemetryCacheUtil.getParamValueStrictly(this.satelliteId, "YY002");

        double epoch = tle.getEpoch();
        double iDeg = tle.getIDeg();
        double raanDeg = tle.getRaanDeg();
        Double revsPerDay = tle.getRevsPerDay();
        return Math.abs(zd059 - raanDeg + 0.013336763 * Math.pow(revsPerDay, 7.0 / 3) * ((yy001 + yy002 / 1000) / 86400 - 2190 - epoch) * Math.cos(Math.PI * iDeg / 180));
    }
}
