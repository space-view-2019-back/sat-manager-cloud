package com.ht.cloud.controller;

import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.GnssPvtData;
import com.ht.cloud.model.bo.SatelliteState;
import com.ht.cloud.model.dto.GnssPredictDTO;
import com.ht.cloud.model.dto.ParamDataQueryConditionDTO;
import com.ht.cloud.model.entity.BParam;
import com.ht.cloud.model.entity.BTle;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import com.ht.cloud.model.enums.TimeTypeEnum;
import com.ht.cloud.model.vo.GnssPredictResultVO;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IBTleService;
import com.ht.cloud.service.feign.ISatTelemetryConsumerFeignService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.KalmanSatelliteStatePredictor;
import com.ht.cloud.utils.date.AbsoluteDateUtil;
import com.ht.cloud.utils.orbit.OrbitUtil;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import org.orekit.time.AbsoluteDate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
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
public class GnssOrbitDeterminateController {
    @Autowired
    private IBParamService paramService;

    @Autowired
    private ISatTelemetryConsumerFeignService satTelemetryConsumerFeignService;

    @Autowired
    private IBTleService tleService;


    @RequestMapping("/predictSatelliteState")
    public CommonResponse<?> predictSatelliteState(@RequestBody GnssPredictDTO gnssPredictDTO) {
        // 查询GNSS参数
        Long satelliteId = gnssPredictDTO.getSatelliteId();
        List<BParam> params = this.paramService.lambdaQuery()
                .eq(BParam::getSatelliteId, satelliteId)
                .in(BParam::getParaName, "绝对定位时间整秒", "卫星位置X方向", "卫星位置Y方向", "卫星位置Z方向", "卫星速度X方向", "卫星速度Y方向", "卫星速度Z方向", "D14：定位状态", "D15：定位、时间来源", "D11～D8：北斗可用星数", "D7～D4：GPS可用星数")
                .list();
        if (params.isEmpty()) {
            return CommonResponse.error("卫星不存在GNSS信息！");
        }

        // 查询GNSS历史遥测
        LocalDateTime t0 = gnssPredictDTO.getT0();
        Integer inputGnssDataMinutes = gnssPredictDTO.getInputGnssDataMinutes();
        LocalDateTime satelliteTime = satTelemetryConsumerFeignService.queryLatestSatelliteTime(satelliteId, new TelemetryTypeEnum[]{TelemetryTypeEnum.CAN_MIXED}, DateUtil.formatByDefault(t0)).getInfo();
        List<GnssPvtData> gnssPvtDataList = GnssPvtData.loadGnssPvtData(params, queryGnssData(satelliteId, params, satelliteTime, inputGnssDataMinutes));
        if (gnssPvtDataList.isEmpty()) {
            return CommonResponse.error(String.format("不存在指定条件的GNSS数据！卫星[%s]，类型[%s]，时间[%s]，向前查询时间分钟[%s]",
                    satelliteId, TelemetryTypeEnum.CAN_REALTIME, DateUtil.formatByDefault(satelliteTime), inputGnssDataMinutes));
        }

        // GNSS数据预处理
        gnssPvtDataList = gnssPvtDataList.stream()
                .sorted(Comparator.comparing(GnssPvtData::getSatelliteTime))
                .toList();
        GnssPvtData.cleanAndValidate(gnssPvtDataList);
        List<GnssPvtData> compliantGnssDataList = gnssPvtDataList.stream().filter(GnssPvtData::getDataCompliantFlag).toList();
        // 初始化卡尔曼滤波预测器
        KalmanSatelliteStatePredictor predictor = new KalmanSatelliteStatePredictor(compliantGnssDataList);

        // 获取离预测时间最近的两行数
        BTle tle = this.tleService.lambdaQuery()
                .eq(BTle::getSatelliteId, satelliteId)
                .lt(BTle::getTleTime, t0)
                .orderByDesc(BTle::getTleTime)
                .last("limit 1")
                .list()
                .get(0);


        // 预测指定时间的卫星状态
        LocalDateTime t0Utc = DateUtil.beijingTimeToUtcTime(t0);
        Integer predictMinutes = gnssPredictDTO.getPredictMinutes();
        List<PredictSatelliteState> predictSatelliteStateList = new ArrayList<>();
        for (int i = 0; i < predictMinutes * 60; i++) {
            LocalDateTime currentUtcTime = t0Utc.plusSeconds(i);
            AbsoluteDate targetDate = AbsoluteDateUtil.utcToAbsoluteDate(currentUtcTime);
            // 使用卡尔曼滤波算法预测
            SatelliteState kalmanPredictSatelliteState = predictor.predict(targetDate);
            // 使用TLE进行预测
            SatelliteState tlePredictSatelliteState = OrbitUtil.forecastSatelliteStateByTle(tle, targetDate);

            // 转换为与GNSS数据一致的ECEF坐标系
            kalmanPredictSatelliteState = SatelliteState.convertECItoECEF(kalmanPredictSatelliteState);
            tlePredictSatelliteState = SatelliteState.convertECItoECEF(tlePredictSatelliteState);

            // 存储预测的状态矢量
            PredictSatelliteState predictSatelliteState = new PredictSatelliteState();
            predictSatelliteState.setUtcTime(currentUtcTime);
            predictSatelliteState.setKalmanSatelliteState(kalmanPredictSatelliteState);
            predictSatelliteState.setTleSatelliteState(tlePredictSatelliteState);
            predictSatelliteStateList.add(predictSatelliteState);
        }

        /* 推演数据回测与向后推导指定时间与现有GNSS数据进行比对 */
        // 查询satelliteTime-inputGnssDataMinutes 到 t0+forecastMinutes之间的Gnss数据
        LocalDateTime start = satelliteTime.minusMinutes(inputGnssDataMinutes);
        ParamDataQueryConditionDTO conditionDTO = ParamDataQueryConditionDTO.builder()
                .satelliteId(satelliteId)
                .paramIds(params.stream().map(BParam::getId).toArray(Long[]::new))
                .paramTypes(new TelemetryTypeEnum[]{TelemetryTypeEnum.CAN_REALTIME, TelemetryTypeEnum.REALTIME})
                .timeType(TimeTypeEnum.SATELLITE_TIME)
                .searchTimeRange(new LocalDateTime[]{start, t0.plusMinutes(predictMinutes)})
                .build();
        List<Map<String, Object>> gnssParamDataMap = this.satTelemetryConsumerFeignService.queryForTable(conditionDTO).getInfo();

        // GNSS数据预处理
        List<GnssPvtData> compareGnssDataList = GnssPvtData.loadGnssPvtData(params, gnssParamDataMap);
        compareGnssDataList = compareGnssDataList.stream()
                .sorted(Comparator.comparing(GnssPvtData::getSatelliteTime))
                .toList();
        GnssPvtData.cleanAndValidate(compareGnssDataList);
        compareGnssDataList = compareGnssDataList.stream().filter(GnssPvtData::getDataCompliantFlag).toList();

        // 推演数据回测
        List<PredictSatelliteStateDifference> predictSatelliteStateDifferenceList = new ArrayList<>();
        compareGnssDataList.forEach(compareGnssData -> {
            LocalDateTime gnssTime = compareGnssData.getGnssTime();
            AbsoluteDate absoluteDate = AbsoluteDateUtil.utc8ToAbsoluteDate(gnssTime);

            // 使用卡尔曼滤波算法进行预测
            SatelliteState kalmanPredictSatelliteState = predictor.predict(absoluteDate);
            kalmanPredictSatelliteState = SatelliteState.convertECItoECEF(kalmanPredictSatelliteState);
            SatelliteStateDifference kalmanSatelliteStateDifference = new SatelliteStateDifference(kalmanPredictSatelliteState, compareGnssData);

            // 使用TLE进行预测
            SatelliteState tlePredictSatelliteState = OrbitUtil.forecastSatelliteStateByTle(tle, absoluteDate);
            tlePredictSatelliteState = SatelliteState.convertECItoECEF(tlePredictSatelliteState);
            SatelliteStateDifference tleSatelliteStateDifference = new SatelliteStateDifference(tlePredictSatelliteState, compareGnssData);

            // 存储预测的状态矢量
            PredictSatelliteStateDifference predictSatelliteStateDifference = new PredictSatelliteStateDifference();
            predictSatelliteStateDifference.setUtcTime(gnssTime);
            predictSatelliteStateDifference.setKalmanSatelliteStateDifference(kalmanSatelliteStateDifference);
            predictSatelliteStateDifference.setTleSatelliteStateDifference(tleSatelliteStateDifference);
            predictSatelliteStateDifferenceList.add(predictSatelliteStateDifference);
        });

        /* 返回预报信息 */
        GnssPredictResultVO gnssPredictResultVO = new GnssPredictResultVO();
        gnssPredictResultVO.setTle(tle);
        gnssPredictResultVO.setInputGnssPvtDataList(gnssPvtDataList);
        gnssPredictResultVO.setPredictSatelliteStates(predictSatelliteStateList);
        gnssPredictResultVO.setPredictSatelliteStateDifferences(predictSatelliteStateDifferenceList);

        return CommonResponse.success(gnssPredictResultVO);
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

    @Data
    @Accessors(chain = true)
    @EqualsAndHashCode(callSuper = false)
    public static class PredictSatelliteState {
        /**
         * 预报时间点（UTC+8）
         */
        private LocalDateTime time;

        /**
         * 数据时间点（UTC）
         */
        private LocalDateTime utcTime;

        /**
         * Kalman滤波算法预测出的卫星状态
         */
        private SatelliteState kalmanSatelliteState;

        /**
         * TLE预测出的卫星状态
         */
        private SatelliteState tleSatelliteState;

        /**
         * 实际的卫星状态
         */
        private SatelliteState actualSatelliteState;

        public PredictSatelliteState setTime(LocalDateTime time) {
            this.time = time;
            this.utcTime = time.minusHours(8);
            return this;
        }

        public PredictSatelliteState setUtcTime(LocalDateTime utcTime) {
            this.utcTime = utcTime;
            this.time = utcTime.plusHours(8);
            return this;
        }
    }


    @Data
    @Accessors(chain = true)
    @EqualsAndHashCode(callSuper = false)
    public static class PredictSatelliteStateDifference {
        /**
         * 预报时间点（UTC+8）
         */
        private LocalDateTime time;

        /**
         * 数据时间点（UTC）
         */
        private LocalDateTime utcTime;

        /**
         * Kalman算法预测出的卫星状态
         */
        private SatelliteStateDifference kalmanSatelliteStateDifference;

        /**
         * TLE预测出的卫星状态
         */
        private SatelliteStateDifference tleSatelliteStateDifference;

        public PredictSatelliteStateDifference setTime(LocalDateTime time) {
            this.time = time;
            this.utcTime = time.minusHours(8);
            return this;
        }

        public PredictSatelliteStateDifference setUtcTime(LocalDateTime utcTime) {
            this.utcTime = utcTime;
            this.time = utcTime.plusHours(8);
            return this;
        }
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Accessors(chain = true)
    public class SatelliteStateDifference {

        /**
         * UTC
         */
        private LocalDateTime utcTime;

        /**
         * UTC+8
         */
        private LocalDateTime time;

        /**
         * Object Position Vector X component.
         */
        private Double positionX;

        /**
         * Object Position Vector Y component.
         */
        private Double positionY;

        /**
         * Object Position Vector Z component.
         */
        private Double positionZ;

        /**
         * Object Position Vector.
         */
        private Double position;

        /**
         * Object Velocity Vector X component.
         */
        private Double velocityX;

        /**
         * Object Velocity Vector Y component.
         */
        private Double velocityY;

        /**
         * Object Velocity Vector Z component.
         */
        private Double velocityZ;

        /**
         * Object Velocity Vector.
         */
        private Double velocity;

        /**
         * 算法推演的卫星状态
         */
        private SatelliteState predictSatelliteState;

        /**
         * 用于求差值的GNSS数据
         */
        private GnssPvtData gnssData;

        public SatelliteStateDifference(SatelliteState satelliteState, GnssPvtData gnssPvtData) {
            this.predictSatelliteState = satelliteState;
            this.gnssData = gnssPvtData;
            this.time = gnssPvtData.getGnssTime();
            this.utcTime = this.time.minusHours(8);

            double pos_error_x = satelliteState.getX() - gnssPvtData.getPositionX();
            this.positionX = pos_error_x / 1.e3;
            double pos_error_y = satelliteState.getY() - gnssPvtData.getPositionY();
            this.positionY = pos_error_y / 1.e3;
            double pos_error_z = satelliteState.getZ() - gnssPvtData.getPositionZ();
            this.positionZ = pos_error_z / 1.e3;
            this.position = Math.sqrt(Math.pow(this.positionX, 2) + Math.pow(this.positionY, 2) + Math.pow(this.positionZ, 2));

            this.velocityX = satelliteState.getVx() - gnssPvtData.getVelocityX();
            this.velocityY = satelliteState.getVy() - gnssPvtData.getVelocityY();
            this.velocityZ = satelliteState.getVz() - gnssPvtData.getVelocityZ();
            this.velocity = Math.sqrt(Math.pow(this.velocityX, 2) + Math.pow(this.velocityY, 2) + Math.pow(this.velocityZ, 2));
        }
    }
}
