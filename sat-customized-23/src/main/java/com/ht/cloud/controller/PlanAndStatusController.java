package com.ht.cloud.controller;

import cn.hutool.core.util.IdUtil;
import com.google.common.collect.Lists;
import com.ht.cloud.bo.*;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.TypeEnums;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.beanutils.ConvertUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@Slf4j
@RequestMapping("/planAndStatus")
public class PlanAndStatusController {

    @Autowired
    private IBParamService paramService;
    @Autowired
    private IBParamDataService paramDataService;
    @Autowired
    private IBStationService stationService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IBUrgentTaskService urgentTaskService;
    @Autowired
    private IRedisService redisService;
    @Autowired
    private IBDataTransmissionTaskService transmissionTaskService;
    @Autowired
    private IBProviderService providerService;
    @Autowired
    private IBTleService ibTleService;
    @Autowired
    private IDCustomizedEnumerate23Service idCustomizedEnumerate23Service;


    /**
     * 轨道查询返回两行数6.3.1  √
     */
    @RequestMapping("/queryTle")
    public CommonResponse<List<BTle>> queryListByPaging(Long[] satelliteIds) {
        List<BTle> tleList = new ArrayList<>();
        for (Long satelliteId : satelliteIds) {
            List<BTle> tle = ibTleService.lambdaQuery().eq(BTle::getSatelliteId, satelliteId).orderByDesc(BTle::getInsertTime).last("limit 1 offset 0").list();
            tleList.addAll(tle);
        }
        tleList.stream().sorted(Comparator.comparing(BTle::getSatelliteId)).collect(Collectors.toList());
        return CommonResponse.success(tleList);
    }

    /**
     * 卫星状态信息查询  6.3.2
     *
     * @return
     */
    @RequestMapping("/querySatStatus")
    public CommonResponse<Map<String, Map<String, Object>>> querySatStatus(Long[] satelliteIds) {
        Map<String, Map<String, Object>> queryMap = new HashMap<>();
        Map<String, Object> map = new HashMap<>();
        //获取蓄电池组状态
        for (Long satelliteId : satelliteIds) {
            BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, satelliteId).one();
            List<DCustomizedEnumerate23> enumerate23s = idCustomizedEnumerate23Service.queryByAllLabel(satelliteId);
            if (enumerate23s.size() > 0) {
                for (DCustomizedEnumerate23 enumerate23 : enumerate23s) {
                    List<Long> ids = stringToLong(enumerate23.getValue());
                    switch (enumerate23.getLabel()) {
                        case "BatteryStatus":
                            for (Long id : ids) {
                                BParam param = paramService.lambdaQuery().eq(BParam::getId, id).one();
                                Double paramValue = paramDataService.lambdaQuery().eq(BParamData::getParamId, id).orderByDesc(BParamData::getInsertTime).last("limit 1 offset 0").one().getParamValue();
                                Double deep = (param.getMaxValue() - paramValue) / param.getMaxValue();
                                map.put("蓄电池状态", deep);
                            }
                            break;
                        case "DataTransmissionStatus":
                            Double record = 0.0;
                            Double playback = 0.0;
                            Double total = 65535.0;
                            for (Long id : ids) {
                                BParam param = paramService.lambdaQuery().eq(BParam::getId, id).one();
                                if (param.getParaName().equals("固存回放地址")) {
                                    playback = paramDataService.lambdaQuery().eq(BParamData::getParamId, id).orderByDesc(BParamData::getInsertTime).last("limit 1 offset 0").one().getParamValue();
                                } else if (param.getParaName().equals("固存记录地址")) {
                                    record = paramDataService.lambdaQuery().eq(BParamData::getParamId, id).orderByDesc(BParamData::getInsertTime).last("limit 1 offset 0").one().getParamValue();
                                }
                            }
                            Double dataTransmissionStatus = 0.0;
                            if (null != record && null != playback) {
                                if (record > playback) {
                                    dataTransmissionStatus = ((record + 1) + (total - playback)) / total;
                                    map.put("数传固存状态", dataTransmissionStatus);
                                } else if (record < playback) {
                                    dataTransmissionStatus = (playback - record) / total;
                                    map.put("数传固存状态", dataTransmissionStatus);
                                } else {
                                    map.put("数传固存状态", 0.0);
                                }
                            }
                            break;
                        case "StartPointPosition":
                            String[] arr = new String[2];
                            String latitude = "";
                            String longitude = "";
                            for (Long id : ids) {
                                BParam param = paramService.lambdaQuery().eq(BParam::getId, id).one();
                                if ("星下点地理纬度".equals(param.getParaName())) {
                                    latitude = paramDataService.lambdaQuery().eq(BParamData::getParamId, id).orderByDesc(BParamData::getInsertTime).last("limit 1 offset 0").one().getParamValueDetail();
                                } else if ("星下点地理经度".equals(param.getParaName())) {
                                    longitude = paramDataService.lambdaQuery().eq(BParamData::getParamId, id).orderByDesc(BParamData::getInsertTime).last("limit 1 offset 0").one().getParamValueDetail();
                                }
                            }
                            arr[0] = latitude;
                            arr[1] = longitude;
                            map.put("星下点位置", Arrays.toString(arr));
                            break;
                        case "SatelliteAttitude":
                        case "LightConditions":
                            for (Long id : ids) {
                                BParam param = paramService.lambdaQuery().eq(BParam::getId, id).one();
                                BParamData paramData = paramDataService.lambdaQuery().eq(BParamData::getParamId, id).orderByDesc(BParamData::getInsertTime).last("limit 1 offset 0").one();
                                map.put(param.getParaName(), paramData.getParamValueDetail());
                            }
                            break;
                    }
                }
                queryMap.put(satellite.getCnName(), map);
            }
        }
        return CommonResponse.success(queryMap);
    }

    //String 转List<Long>
    public List<Long> stringToLong(String str) {
        String idsWithNoBlank = str.replaceAll(" +", "");
        String[] idsNoBlankArray = idsWithNoBlank.split(",");
        Long[] convert = (Long[]) ConvertUtils.convert(idsNoBlankArray, Long.class);
        List<Long> idsLong = Arrays.asList(convert);
        return idsLong;
    }

    /**
     * 地面站接收计划信息接口 6.3.3
     */
    @RequestMapping("receiveTask")
    public CommonResponse<Map<Long, List<PlanInfosBO>>> receiveTask(String[] satelliteIds, String[] stationIds, String startTime, String endTime) {
        //参数处理
        if (satelliteIds.length == 0) {
            return CommonResponse.validateError("无卫星id");
        }
        if (0 == stationIds.length) {
            return CommonResponse.validateError("无地面站id");
        }
        long[] satIds = (long[]) ConvertUtils.convert(satelliteIds, long.class);
        long[] stationIds1 = (long[]) ConvertUtils.convert(stationIds, long.class);
        DateTimeFormatter df = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        LocalDateTime scheduleStartTime = LocalDateTime.parse(startTime, df);
        LocalDateTime scheduleEndTime = LocalDateTime.parse(endTime, df);
        List<PlanInfosBO> planInfos = new ArrayList<>();
        for (long satId : satIds) {
            BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, satId).select(BSatellite::getId, BSatellite::getCnName).one();
            for (long stationId : stationIds1) {
                List<PlanInfosBO> telemetryPlan = transmissionTaskService.queryInfo(satId, stationId, scheduleStartTime, scheduleEndTime);
                planInfos.addAll(telemetryPlan);
                for (PlanInfosBO planInfo : planInfos) {
                    BStation station = stationService.lambdaQuery().eq(BStation::getId, stationId).select(BStation::getId, BStation::getAltitude, BStation::getLongitude, BStation::getAltitude).one();
                    planInfo.setStation(station);
                    planInfo.setSatellite(satellite);
                }
            }
        }
        Map<Long, List<PlanInfosBO>> map = planInfos.stream().collect(Collectors.groupingBy(PlanInfosBO::getId));
        return CommonResponse.success(map);
    }

    /**
     * 地面站接收统计信息接口6.3.4
     *
     * @param stationIds 地面站id
     * @param startTime  开始时间
     * @param endTime    结束时间
     * @return
     */
    @RequestMapping("/stationReceivePlanStatisticsInfo")
    public CommonResponse<Map<String, List<ReceiveInfos>>> stationReceivePlanStatisticsInfo(long[] stationIds, String startTime, String endTime) {
        DateTimeFormatter df = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        LocalDateTime startTime1 = LocalDateTime.parse(startTime, df);
        LocalDateTime endTime1 = LocalDateTime.parse(endTime, df);
        List<ReceiveInfos> receiveInfos = new ArrayList<>();
        if (null != stationIds && stationIds.length > 0) {
            for (long stationId : stationIds) {
                ReceiveInfos receiveInfos1 = new ReceiveInfos();
                BStation station = stationService.lambdaQuery().eq(BStation::getId, stationId).one();
                receiveInfos1.setStationName(station.getName());
                int totalCount = transmissionTaskService.lambdaQuery().eq(BDataTransmissionTask::getStationId, stationId)
                        .between(BDataTransmissionTask::getScheduledStartTime, startTime1, endTime1).count();
                int remainedCount = transmissionTaskService.lambdaQuery().eq(BDataTransmissionTask::getStationId, stationId)
                        .eq(BDataTransmissionTask::getActualStartTime, null)
                        .between(BDataTransmissionTask::getScheduledStartTime, startTime1, endTime1).count();
                receiveInfos1.setTotalCount(totalCount);
                receiveInfos1.setRemainedCount(remainedCount);
                receiveInfos1.setPassedCount(totalCount - remainedCount);
                receiveInfos.add(receiveInfos1);
            }
            Map<String, List<ReceiveInfos>> map = receiveInfos.stream().collect(Collectors.groupingBy(ReceiveInfos::getStationName));
            return CommonResponse.success(map);
        } else {
            List<BStation> stations = stationService.list();
            for (BStation station : stations) {
                ReceiveInfos receiveInfos1 = new ReceiveInfos();
                receiveInfos1.setStationName(station.getName());
                int totalCount = transmissionTaskService.lambdaQuery().eq(BDataTransmissionTask::getStationId, station.getId())
                        .between(BDataTransmissionTask::getScheduledStartTime, startTime1, endTime1).count();
                int remainedCount = transmissionTaskService.lambdaQuery().eq(BDataTransmissionTask::getStationId, station.getId())
                        .eq(BDataTransmissionTask::getActualStartTime, null)
                        .between(BDataTransmissionTask::getScheduledStartTime, startTime1, endTime1).count();
                receiveInfos1.setTotalCount(totalCount);
                receiveInfos1.setRemainedCount(remainedCount);
                receiveInfos1.setPassedCount(totalCount - remainedCount);
                receiveInfos.add(receiveInfos1);
            }
            Map<String, List<ReceiveInfos>> map = receiveInfos.stream().collect(Collectors.groupingBy(ReceiveInfos::getStationName));
            return CommonResponse.success(map);
        }
    }

    /**
     * 应急任务接收6.3.5
     */
    @RequestMapping("/urgentTask")
    public CommonResponse urgentTask(String missionDemands) {
        MissionDemands demands = JacksonUtil.parseObject(missionDemands, MissionDemands.class);
        BUrgentTask bUrgentTask = new BUrgentTask();
        DateTimeFormatter df = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        //获取左上角和右下角经纬度
        Number[] leftTop = demands.getLeftTop();
        Number[] rightBottom = demands.getRightBottom();
        //校验参数正确性
        if (null == leftTop || leftTop.length == 0) {
            return CommonResponse.validateError("缺少区域左上角坐标");
        }
        if (null == rightBottom || rightBottom.length == 0) {
            return CommonResponse.validateError("缺少区域右下角坐标");
        }
        Double lefTopLongitude = 0.0;
        Double lefTopLatitude = 0.0;
        Double rigBotLongitude = 0.0;
        Double rigBotLatitude = 0.0;
        for (int i = 0; i < leftTop.length; i++) {
            lefTopLongitude = (Double) leftTop[0];
            lefTopLatitude = (Double) leftTop[1];
        }
        for (int i = 0; i < rightBottom.length; i++) {
            rigBotLongitude = (Double) rightBottom[0];
            rigBotLatitude = (Double) rightBottom[1];
        }
        //确定中心点
        Double cetreLong = (rigBotLongitude - lefTopLongitude) / 2 + lefTopLongitude;
        Double cetreAut = (rigBotLatitude - lefTopLatitude) / 2 + lefTopLatitude;
        bUrgentTask.setId(IdUtil.getSnowflake(0, 0).nextId());
        bUrgentTask.setCentrePoint(cetreLong + "," + cetreAut);
        String geom = geom(lefTopLongitude, lefTopLatitude, rigBotLongitude, rigBotLatitude);
        bUrgentTask.setGeom(geom);
        bUrgentTask.setStartTime(LocalDateTime.parse(demands.getStartTime(), df));
        bUrgentTask.setEndTime(LocalDateTime.parse(demands.getEndTime(), df));
        bUrgentTask.setPriority(1L);
        bUrgentTask.setCloudPercent(0.05);
        bUrgentTask.setUserId(35L);
        bUrgentTask.setSatelliteId(1L);
        urgentTaskService.saveUrgentTask(bUrgentTask);
        return CommonResponse.success();
    }

    /**
     * 地面站状态接口 6.3.6
     */
    @RequestMapping("/stationStatus")
    public CommonResponse<Map<Long, List<BStation>>> stationStatus(Long[] stationIds) {
        if (null != stationIds && stationIds.length > 0) {
            List<BStation> stations = new ArrayList<>();
            for (long id : stationIds) {
                BStation station = stationService.lambdaQuery()
                        .eq(BStation::getId, id)
                        .select(BStation::getId, BStation::getName, BStation::getProviderId, BStation::getLongitude, BStation::getAltitude, BStation::getLatitude, BStation::getStatus)
                        .one();
                BProvider provider = providerService.lambdaQuery().eq(BProvider::getId, station.getProviderId()).one();
                station.setProvider(provider);
                Object obj = redisService.hGet(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, String.valueOf(station.getProviderId()));
                station.setConnectionStatus(null == obj);
                stations.add(station);
            }
            Map<Long, List<BStation>> map = stations.stream().collect(Collectors.groupingBy(BStation::getProviderId));
            return CommonResponse.success(map);
        } else {
            List<BStation> stations = stationService.lambdaQuery()
                    .select(BStation::getId, BStation::getName, BStation::getProviderId, BStation::getLongitude, BStation::getAltitude, BStation::getLatitude, BStation::getStatus)
                    .list();
            for (BStation station : stations) {
                BProvider provider = providerService.lambdaQuery().eq(BProvider::getId, station.getProviderId()).one();
                station.setProvider(provider);
                Object obj = redisService.hGet(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, String.valueOf(station.getProviderId()));
                station.setConnectionStatus(null == obj);
            }
            Map<Long, List<BStation>> map = stations.stream().collect(Collectors.groupingBy(BStation::getProviderId));
            return CommonResponse.success(map);
        }
    }

    /**
     * 组装geom参数
     *
     * @param lefTopLongitude 需求左上角经度
     * @param lefTopLatitude  左上角纬度
     * @param rigBotLongitude 右下角经度
     * @param rigBotLatitude  右下角纬度
     * @return
     */
    private String geom(Double lefTopLongitude, Double lefTopLatitude, Double rigBotLongitude, Double rigBotLatitude) {
        /*组装GeomjSON*/
        PolygonBO polygonBO = new PolygonBO();
        polygonBO.setType(TypeEnums.POLYGON.getDesc());
        //左上角  右上角  右下角 左下角
        ArrayList<Double> a1 = new ArrayList<>();
        a1.add(lefTopLongitude);
        a1.add(lefTopLatitude);
        ArrayList<Double> a2 = new ArrayList<>();
        a2.add(rigBotLongitude);
        a2.add(lefTopLatitude);
        ArrayList<Double> a3 = new ArrayList<>();
        a3.add(rigBotLongitude);
        a3.add(rigBotLatitude);
        ArrayList<Double> a4 = new ArrayList<>();
        a4.add(lefTopLongitude);
        a4.add(rigBotLatitude);
        ArrayList<Double> a5 = new ArrayList<>();
        a5.add(lefTopLongitude);
        a5.add(lefTopLatitude);
        ArrayList<ArrayList<Double>> b1 = new ArrayList<>();
        b1.add(a1);
        b1.add(a2);
        b1.add(a3);
        b1.add(a4);
        b1.add(a5);
        ArrayList<ArrayList<ArrayList<Double>>> geom = Lists.newArrayListWithCapacity(1);
        geom.add(b1);
        polygonBO.setCoordinates(geom);
        return JacksonUtil.toJsonString(polygonBO);
    }
}
