package com.ht.cloud.controller;

import com.ht.cloud.cache.CacheManager;
import com.ht.cloud.entity.bo.StateVector;
import com.ht.cloud.entity.bo.StateVectorDifference;
import com.ht.cloud.gnss.TMSofaGnssOrbitDeterminate;
import com.ht.cloud.gnss.entity.bo.*;
import com.ht.cloud.gnss.util.COEsAverageGnssUtil;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.dto.GnssForecastDTO;
import com.ht.cloud.model.dto.ParamDataQueryConditionDTO;
import com.ht.cloud.model.entity.BParam;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.BTle;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import com.ht.cloud.model.enums.TimeTypeEnum;
import com.ht.cloud.model.vo.GnssForecastResultVO;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IBTleService;
import com.ht.cloud.service.feign.ISatTelemetryConsumerFeignService;
import com.ht.cloud.utils.DateUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description: 天目GNSS定轨接口
 * @author: JiachengLai
 * @create: 2024-04-08
 **/
@Slf4j
@RestController
@RequestMapping("/gnssOrbitDeterminate")
public class GnssOrbitDeterminate {
    @Autowired
    private IBParamService paramService;

    @Autowired
    private ISatTelemetryConsumerFeignService satTelemetryConsumerFeignService;

    @Autowired
    private IBTleService tleService;

    @RequestMapping("/getGnssForecastTestInfo")
    public CommonResponse<?> getGnssForecastTestInfo(@RequestBody GnssForecastDTO gnssForecastDTO) {
        Long satelliteId = gnssForecastDTO.getSatelliteId();
        List<BParam> params = this.paramService.lambdaQuery()
                .eq(BParam::getSatelliteId, satelliteId)
                .in(BParam::getParaName, "绝对定位时间整秒", "卫星位置X方向", "卫星位置Y方向", "卫星位置Z方向", "卫星速度X方向", "卫星速度Y方向", "卫星速度Z方向", "D14：定位状态", "D15：定位、时间来源", "D11～D8：北斗可用星数", "D7～D4：GPS可用星数")
                .list();
        if (params.isEmpty()) {
            return CommonResponse.error("卫星不存在GNSS信息！");
        }

        /* 读取GNSS数据 */
        LocalDateTime t0 = gnssForecastDTO.getT0();
        Integer inputGnssDataMinutes = gnssForecastDTO.getInputGnssDataMinutes();
        LocalDateTime satelliteTime = satTelemetryConsumerFeignService.queryLatestSatelliteTime(satelliteId, new TelemetryTypeEnum[]{TelemetryTypeEnum.CAN_MIXED}, DateUtil.formatByDefault(t0)).getInfo();
        List<GnssData> gnssDataList = GnssData.loadGnssData(params, queryGnssData(satelliteId, params, satelliteTime, inputGnssDataMinutes));

        if (gnssDataList.isEmpty()) {
            return CommonResponse.error(String.format("不存在指定条件的GNSS数据！卫星[%s]，类型[%s]，时间[%s]，向前查询时间分钟[%s]",
                    satelliteId, TelemetryTypeEnum.CAN_REALTIME, DateUtil.formatByDefault(satelliteTime), inputGnssDataMinutes));
        }

        /* GNSS 数据预处理 */
        gnssDataList = GnssData.preprocessGnssData(gnssDataList);
        List<GnssData> validGnssDataList = gnssDataList.stream().filter(GnssData::getValidFlag).toList();

        /* 计算GNSS数据中每个点与其前一个点之间的时间差 */
        GnssData.calculateTimeDifferences(validGnssDataList);

        /* ========================拟平根确定与预报精度评估==================== */
        /* ECEF状态矢量转ECI */
        validGnssDataList.forEach(GnssData::transformEcefToEci);

        /* 一轨平均确定拟平根 */
        // maxStep 20/30
        Object[] calcResult = COEsAverageGnssUtil.calculateAverageOrbitalElementsForGnss(validGnssDataList, 1, 64);
        List<MeanCirElementData> meanCirElementDataList = (List<MeanCirElementData>) calcResult[0];
        if (meanCirElementDataList.isEmpty()) {
            return CommonResponse.error(String.format("最近的CAN数据星时为【%s】，在【%s至%s之间】，没有找到符合以下条件的两个升交点！" +
                            "1.2个交点时间间隔小于轨道周期的1.2倍；2.两个交点之间所有数据点的时间间隔小于64s，建议更换时间或延长输入数据时长",
                    DateUtil.formatByDefault(satelliteTime), DateUtil.formatByDefault(satelliteTime.minusMinutes(inputGnssDataMinutes)), DateUtil.formatByDefault(satelliteTime)));
        }

        /* 评估预报经度 */
        LocalDateTime t0Utc = DateUtil.beijingTimeToUtcTime(t0);
        Integer forecastMinutes = gnssForecastDTO.getForecastMinutes();
        List<ForecastStateVector> forecastStateVectorList = new ArrayList<>();
        BTle tle = this.tleService.lambdaQuery()
                .eq(BTle::getSatelliteId, satelliteId)
                .lt(BTle::getTleTime, t0)
                .orderByDesc(BTle::getTleTime)
                .last("limit 1")
                .list()
                .get(0);

        /* 往后推演指定时间 */
        for (int i = 0; i < forecastMinutes * 60; i++) {
            LocalDateTime currentUtcTime = t0Utc.plusSeconds(i);
            // 使用Sofa算法进行预测
            CirOrbitElementData sofaForecastCirOrbitElementData = TMSofaGnssOrbitDeterminate.forecastStateVectorByEcksteinHechler(meanCirElementDataList.get(meanCirElementDataList.size() - 1), currentUtcTime);
            // 使用TLE进行预测
            StateVector tleForecastStateVector = TMSofaGnssOrbitDeterminate.forecastStateVectorByTle(tle, currentUtcTime);

            // 存储预测的状态矢量
            ForecastStateVector forecastStateVector = new ForecastStateVector();
            forecastStateVector.setUtcTime(currentUtcTime);
            forecastStateVector.setSofaStateVector(CirData.cirToCar(sofaForecastCirOrbitElementData.getOsculatingCirData()));
            forecastStateVector.setTleStateVector(tleForecastStateVector);
            forecastStateVectorList.add(forecastStateVector);
        }

        /* 推演数据回测与向后推导指定时间与现有GNSS数据进行比对 */
        // 查询satelliteTime-inputGnssDataMinutes 到 t0+forecastMinutes之间的Gnss数据
        LocalDateTime start = satelliteTime.minusMinutes(inputGnssDataMinutes);
        ParamDataQueryConditionDTO conditionDTO = ParamDataQueryConditionDTO.builder()
                .satelliteId(satelliteId)
                .paramIds(params.stream().map(BParam::getId).toArray(Long[]::new))
                .paramTypes(new TelemetryTypeEnum[]{TelemetryTypeEnum.CAN_REALTIME, TelemetryTypeEnum.REALTIME})
                .timeType(TimeTypeEnum.SATELLITE_TIME)
                .searchTimeRange(new LocalDateTime[]{start, t0.plusMinutes(forecastMinutes)})
                .build();
        List<Map<String, Object>> gnssParamDataMap = this.satTelemetryConsumerFeignService.queryForTable(conditionDTO).getInfo();
        List<GnssData> compareGnssDataList = GnssData.loadGnssData(params, gnssParamDataMap);
        compareGnssDataList = GnssData.preprocessGnssData(compareGnssDataList);
        compareGnssDataList = compareGnssDataList.stream().filter(GnssData::getValidFlag).toList();

        BSatellite satellite = CacheManager.getSatellite(satelliteId);
        LocalDateTime baseTimeUtc = satellite.getBaseTime();
        List<ForecastStateVectorDifference> forecastStateVectorDifferenceList = new ArrayList<>();
        compareGnssDataList.forEach(compareGnssData -> {
            LocalDateTime currentUtcTime = baseTimeUtc.plusSeconds(compareGnssData.sec);
            compareGnssData = GnssData.transformEcefToEci(compareGnssData);
            // 使用Sofa算法进行预测
            CirOrbitElementData sofaForecastCirOrbitElementData = TMSofaGnssOrbitDeterminate.forecastStateVectorByEcksteinHechler(meanCirElementDataList.get(meanCirElementDataList.size() - 1), currentUtcTime);
            StateVector sofaStateVector = CirData.cirToCar(sofaForecastCirOrbitElementData.getOsculatingCirData());
            double pos_error_x = sofaStateVector.getX() - compareGnssData.ix;
            pos_error_x = pos_error_x / 1.e3;
            double pos_error_y = sofaStateVector.getY() - compareGnssData.iy;
            pos_error_y = pos_error_y / 1.e3;
            double pos_error_z = sofaStateVector.getZ() - compareGnssData.iz;
            pos_error_z = pos_error_z / 1.e3;
            double pos_error = Math.sqrt(Math.pow(pos_error_x, 2) + Math.pow(pos_error_y, 2) + Math.pow(pos_error_z, 2));
            double vel_error_vx = sofaStateVector.getXDot() - compareGnssData.ivx;
            double vel_error_vy = sofaStateVector.getYDot() - compareGnssData.ivy;
            double vel_error_vz = sofaStateVector.getZDot() - compareGnssData.ivz;
            double vel_error = Math.sqrt(Math.pow(vel_error_vx, 2) + Math.pow(vel_error_vy, 2) + Math.pow(vel_error_vz, 2));
            StateVectorDifference sofaStateVectorDifference = new StateVectorDifference(currentUtcTime, pos_error_x, pos_error_y, pos_error_z, pos_error, vel_error_vx, vel_error_vy, vel_error_vz, vel_error);

            // 使用TLE进行预测
            StateVector tleForecastStateVector = TMSofaGnssOrbitDeterminate.forecastStateVectorByTle(tle, currentUtcTime);
            pos_error_x = tleForecastStateVector.getX() - compareGnssData.ix;
            pos_error_x = pos_error_x / 1.e3;
            pos_error_y = tleForecastStateVector.getY() - compareGnssData.iy;
            pos_error_y = pos_error_y / 1.e3;
            pos_error_z = tleForecastStateVector.getZ() - compareGnssData.iz;
            pos_error_z = pos_error_z / 1.e3;
            pos_error = Math.sqrt(Math.pow(pos_error_x, 2) + Math.pow(pos_error_y, 2) + Math.pow(pos_error_z, 2));
            vel_error_vx = tleForecastStateVector.getXDot() - compareGnssData.ivx;
            vel_error_vy = tleForecastStateVector.getYDot() - compareGnssData.ivy;
            vel_error_vz = tleForecastStateVector.getZDot() - compareGnssData.ivz;
            vel_error = Math.sqrt(Math.pow(vel_error_vx, 2) + Math.pow(vel_error_vy, 2) + Math.pow(vel_error_vz, 2));
            StateVectorDifference tleStateVectorDifference = new StateVectorDifference(currentUtcTime, pos_error_x, pos_error_y, pos_error_z, pos_error, vel_error_vx, vel_error_vy, vel_error_vz, vel_error);

            // 存储预测的状态矢量
            ForecastStateVectorDifference forecastStateVectorDifference = new ForecastStateVectorDifference();
            forecastStateVectorDifference.setUtcTime(currentUtcTime);
            forecastStateVectorDifference.setSofaStateVectorDifference(sofaStateVectorDifference);
            forecastStateVectorDifference.setTleStateVectorDifference(tleStateVectorDifference);
            forecastStateVectorDifferenceList.add(forecastStateVectorDifference);
        });

        /* 返回预报信息 */
        GnssForecastResultVO gnssForecastResultVO = new GnssForecastResultVO();
        gnssForecastResultVO.setTle(tle);
        gnssForecastResultVO.setInputGnssDataList(gnssDataList);
        gnssForecastResultVO.setForecastStateVectorList(forecastStateVectorList);
        gnssForecastResultVO.setForecastStateVectorDifferentList(forecastStateVectorDifferenceList);

        return CommonResponse.success(gnssForecastResultVO);
    }

    public List<Map<String, Object>> queryGnssData(Long satelliteId, List<BParam> params, LocalDateTime t0, Integer inputGnssDataMinutes) {
        LocalDateTime start = t0.minusMinutes(inputGnssDataMinutes);
        ParamDataQueryConditionDTO conditionDTO = ParamDataQueryConditionDTO.builder()
                .satelliteId(satelliteId)
                .paramIds(params.stream().map(BParam::getId).toArray(Long[]::new))
                .paramTypes(new TelemetryTypeEnum[]{TelemetryTypeEnum.CAN_REALTIME})
                .timeType(TimeTypeEnum.SATELLITE_TIME)
                .searchTimeRange(new LocalDateTime[]{start, t0})
                .build();

        return this.satTelemetryConsumerFeignService.queryForTable(conditionDTO).getInfo();
    }
}
