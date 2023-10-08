package com.ht.cloud.telemetry.param.factory;

import com.ht.cloud.exception.ParamDataNullException;
import com.ht.cloud.model.bo.geo.TLE;
import com.ht.cloud.model.entity.BCustomizedParam;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.BTle;
import com.ht.cloud.model.enums.DelayFlagEnum;
import com.ht.cloud.utils.CacheService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.ServiceUtil;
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
    public YTParamDataFactory(BSatellite satellite, BCustomizedParam param) {
        super(satellite, param);
    }

    /**
     * 计算△a
     */
    public Double produceDeltaA() throws ParamDataNullException {
        LocalDateTime satelliteTime = DateUtil.toLocalDateTime(CacheService.getSatelliteTime(super.satelliteId, DelayFlagEnum.REALTIME));
        BTle bTle = ServiceUtil.getTleService().getLatest(super.satelliteId, satelliteTime);
        TLE tle = new TLE(bTle.getTleLine1(), bTle.getTleLine2());

        double zd063 = CacheService.getParamValue(super.satelliteId, "ZD063", DelayFlagEnum.REALTIME);
        double revsPerDay = tle.getRevsPerDay();
        return Math.abs((zd063 / 1000) - (42241.097730 / Math.pow(revsPerDay, 2.0 / 3.0)));
    }

    /**
     * 计算△u
     */
    public Double produceDeltaU() throws ParamDataNullException {
        LocalDateTime satelliteTime = DateUtil.toLocalDateTime(CacheService.getSatelliteTime(super.satelliteId, DelayFlagEnum.REALTIME));
        BTle bTle = ServiceUtil.getTleService().getLatest(satelliteId, satelliteTime);
        TLE tle = new TLE(bTle.getTleLine1(), bTle.getTleLine2());

        double epoch = tle.getEpoch();
        double perigeeArgumentDeg = tle.getPerigeeArgumentDeg();
        double meanAnomalyDeg = tle.getMeanAnomalyDeg();
        double revsPerDay = tle.getRevsPerDay();

        double zd062 = CacheService.getParamValue(this.satelliteId, "ZD062", DelayFlagEnum.REALTIME);
        double yy001 = CacheService.getParamValue(this.satelliteId, "YY001", DelayFlagEnum.REALTIME);
        double yy002 = CacheService.getParamValue(this.satelliteId, "YY002", DelayFlagEnum.REALTIME);
        return Math.abs(zd062 - (perigeeArgumentDeg + meanAnomalyDeg + (revsPerDay / 240.0) * (yy001 + (yy002 / 1000) - 86400 * (2190 + epoch))) % 360);
    }

    /**
     * 计算△Ω
     */
    public Double produceDeltaΩ() throws ParamDataNullException {
        LocalDateTime satelliteTime = DateUtil.toLocalDateTime(CacheService.getSatelliteTime(super.satelliteId, DelayFlagEnum.REALTIME));
        BTle bTle = ServiceUtil.getTleService().getLatest(satelliteId, satelliteTime);
        TLE tle = new TLE(bTle.getTleLine1(), bTle.getTleLine2());

        double zd059 = CacheService.getParamValue(this.satelliteId, "ZD059", DelayFlagEnum.REALTIME);
        double yy001 = CacheService.getParamValue(this.satelliteId, "YY001", DelayFlagEnum.REALTIME);
        double yy002 = CacheService.getParamValue(this.satelliteId, "YY002", DelayFlagEnum.REALTIME);

        double epoch = tle.getEpoch();
        double iDeg = tle.getIDeg();
        double raanDeg = tle.getRaanDeg();
        Double revsPerDay = tle.getRevsPerDay();
        return Math.abs(zd059 - raanDeg + 0.013336763 * Math.pow(revsPerDay, 7.0 / 3) * ((yy001 + yy002 / 1000) / 86400 - 2190 - epoch) * Math.cos(Math.PI * iDeg / 180));
    }
}
