package com.ht.cloud.controller;

import cn.hutool.core.util.IdUtil;
import com.google.common.collect.Lists;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.MissionDemands;
import com.ht.cloud.bo.PolygonBO;
import com.ht.cloud.bo.ReceiveInfos;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.TypeEnums;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.DateUtil;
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
    @Autowired
    private IRSatelliteStationService satelliteStationService;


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
                                BParam param = new BParam();
                                BParamData paramData = new BParamData();
                                Object paramObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID, String.valueOf(id));
                                Object paramDataObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, String.valueOf(id));
                                if (null != paramObj) {
                                    param = JacksonUtil.parseObject(paramObj.toString(), BParam.class);
                                }
//                                else {
//                                    param = paramService.lambdaQuery().eq(BParam::getId,id).one();
//                                }
                                if (null != paramDataObj) {
                                    paramData = JacksonUtil.parseObject(paramDataObj.toString(), BParamData.class);
                                    Double paramValue = paramData.getParamValue();
                                    if (null != paramValue) {
                                        Double deep = (param.getMaxValue() - paramValue) / param.getMaxValue();
                                        map.put("蓄电池状态", deep);
                                    } else {
                                        map.put("蓄电池状态", "无数据");
                                    }
                                }
                            }
                            break;
                        case "DataTransmissionStatus":
                            Double record = 0.0;
                            Double playback = 0.0;
                            Double total = 65535.0;
                            for (Long id : ids) {
                                Object paramObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID, String.valueOf(id));
                                Object paramDataObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, String.valueOf(id));
                                BParam param = new BParam();
                                BParamData paramData = new BParamData();
                                if (null != paramObj) {
                                    param = JacksonUtil.parseObject(paramObj.toString(), BParam.class);
                                }
//                                else {
//                                    param = paramService.lambdaQuery().eq(BParam::getId,id).one();
//                                }
                                if (null != paramDataObj) {
                                    paramData = JacksonUtil.parseObject(paramDataObj.toString(), BParamData.class);
                                }
                                if (null != param.getParaName() && null != paramData.getParamValue()) {
                                    if (param.getParaName().equals("固存回放地址")) {
                                        playback = paramData.getParamValue();
                                    } else if (param.getParaName().equals("固存记录地址")) {
                                        playback = paramData.getParamValue();
                                    }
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
                                BParam param = new BParam();
                                BParamData paramData = new BParamData();
                                Object paramObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID, String.valueOf(id));
                                Object paramDataObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, String.valueOf(id));
                                if (null != paramObj) {
                                    param = JacksonUtil.parseObject(paramObj.toString(), BParam.class);
                                }
//                                else {
//                                    param = paramService.lambdaQuery().eq(BParam::getId,id).one();
//                                }
                                if (null != paramDataObj) {
                                    paramData = JacksonUtil.parseObject(paramDataObj.toString(), BParamData.class);
                                }
                                if ("星下点地理纬度".equals(param.getParaName())) {
                                    latitude = paramData.getParamValueDetail();
                                } else if ("星下点地理经度".equals(param.getParaName())) {
                                    longitude = paramData.getParamValueDetail();
                                }
                            }
                            if (null != latitude && !"".equals(latitude)) {
                                arr[0] = latitude;
                            }
                            if (null != longitude && !"".equals(longitude)) {
                                arr[1] = longitude;
                            }
                            map.put("星下点位置", arr);
                            break;
                        case "SatelliteAttitude":
                        case "LightConditions":
                            for (Long id : ids) {
//                                BParam param = paramService.lambdaQuery().eq(BParam::getId, id).one();
                                BParam param = new BParam();
                                BParamData paramData = new BParamData();
                                Object paramObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID, String.valueOf(id));
                                Object obj = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, String.valueOf(id));
                                if (null != paramObj) {
                                    param = JacksonUtil.parseObject(paramObj.toString(), BParam.class);
                                }
                                if (null != obj) {
                                    paramData = JacksonUtil.parseObject(obj.toString(), BParamData.class);
                                }
                                if (null != param && null != paramData) {
                                    map.put(param.getParaName(), paramData.getParamValueDetail());
                                }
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
    public CommonResponse<Map<Long, List<BDataTransmissionTask>>> receiveTask(Long[] satelliteIds, Long[] stationIds, String startTime, String endTime) {
        if (null == satelliteIds || satelliteIds.length == 0) {
            return CommonResponse.validateError("请输入卫星ID");
        }
        if ("" == startTime) {
            return CommonResponse.validateError("请输入开始时间");
        }
        if ("" == endTime) {
            return CommonResponse.validateError("请输入结束时间");
        }
        Map<Long, List<BDataTransmissionTask>> map = new LinkedHashMap<>();
        //参数处理
        List<BDataTransmissionTask> dataTransmissionTasks = new LinkedList<>();
        dataTransmissionTasks = transmissionTaskService.lambdaQuery()
                .in(BDataTransmissionTask::getSatelliteId, satelliteIds)
                .in(null != stationIds && stationIds.length > 0, BDataTransmissionTask::getStationId, stationIds)
                .le(!"".equals(endTime) && null != endTime, BDataTransmissionTask::getScheduledEndTime, DateUtil.parseLocalDateTime(endTime))
                .ge(!"".equals(startTime) && null != startTime, BDataTransmissionTask::getScheduledStartTime, DateUtil.parseLocalDateTime(startTime))
                .orderByAsc(BDataTransmissionTask::getScheduledStartTime)
                .list();
        for (BDataTransmissionTask dataTransmissionTask : dataTransmissionTasks) {
            BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, dataTransmissionTask.getSatelliteId()).select(BSatellite::getId, BSatellite::getCnName).one();
            BStation station = stationService.lambdaQuery().eq(BStation::getId, dataTransmissionTask.getStationId())
                    .select(BStation::getId, BStation::getName, BStation::getLongitude, BStation::getLatitude, BStation::getAltitude).one();
            dataTransmissionTask.setSatellite(satellite);
            if (null == station) {
                Double d = Double.NaN;
                BStation bStation = new BStation();
                bStation.setId(dataTransmissionTask.getStationId());
                bStation.setName("null");
                bStation.setLongitude(d);
                bStation.setLatitude(d);
                bStation.setAltitude(d);
                dataTransmissionTask.setStation(bStation);
            } else {
                dataTransmissionTask.setStation(station);
            }
        }
        map = dataTransmissionTasks.stream().collect(Collectors.groupingBy(BDataTransmissionTask::getId));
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
    public CommonResponse<Map<String, List<ReceiveInfos>>> stationReceivePlanStatisticsInfo(Long[] satelliteIds, Long[] stationIds, String startTime, String endTime) {
        if (null == satelliteIds || satelliteIds.length == 0) {
            return CommonResponse.validateError("请输入卫星ID");
        }
        if ("".equals(startTime)) {
            return CommonResponse.validateError("请输入正确的开始时间");
        }
        if ("".equals(endTime)) {
            return CommonResponse.validateError("请输入正确的结束时间");
        }
        LocalDateTime scheduledStartTime = DateUtil.parseLocalDateTime(startTime);
        LocalDateTime scheduledEndTime = DateUtil.parseLocalDateTime(endTime);
        List<ReceiveInfos> receiveInfos = new ArrayList<>();
        if (null != stationIds && stationIds.length > 0) {
            for (long satelliteId : satelliteIds) {
                for (Long stationId : stationIds) {
                    ReceiveInfos receiveInfos1 = new ReceiveInfos();
                    BStation station = stationService.lambdaQuery().eq(BStation::getId, stationId).one();
                    receiveInfos1.setStationName(station.getName());
                    List<BDataTransmissionTask> totalCount = transmissionTaskService.lambdaQuery()
                            .eq(BDataTransmissionTask::getSatelliteId, satelliteId)
                            .eq(BDataTransmissionTask::getStationId, stationId)
                            .le(null != scheduledEndTime, BDataTransmissionTask::getScheduledEndTime, scheduledEndTime)
                            .ge(null != scheduledStartTime, BDataTransmissionTask::getScheduledStartTime, scheduledStartTime)
                            .list();
                    List<BDataTransmissionTask> remainedCount = new ArrayList<>();
                    List<BDataTransmissionTask> passedCount = new ArrayList<>();
                    for (BDataTransmissionTask task : totalCount) {
                        if (2 == task.getDatFileParseFlag() || 3 == task.getDatFileParseFlag()) {
                            passedCount.add(task);
                        } else if (0 == task.getDatFileParseFlag() || 1 == task.getDatFileParseFlag()) {
                            remainedCount.add(task);
                        }
                    }
                    receiveInfos1.setStationName(station.getName());
                    receiveInfos1.setTotalCount(totalCount.size());
                    receiveInfos1.setRemainedCount(remainedCount.size());
                    receiveInfos1.setPassedCount(passedCount.size());
                    receiveInfos.add(receiveInfos1);
                }
            }
            Map<String, List<ReceiveInfos>> map = receiveInfos.stream().collect(Collectors.groupingBy(ReceiveInfos::getStationName));
            return CommonResponse.success(map);
        } else {
            List<RSatelliteStation> satelliteStations = satelliteStationService.lambdaQuery().in(RSatelliteStation::getSatelliteId, satelliteIds).list();
            for (RSatelliteStation satelliteStation : satelliteStations) {
                ReceiveInfos receiveInfos1 = new ReceiveInfos();
                BStation station = stationService.lambdaQuery().eq(BStation::getId, satelliteStation.getStationId()).one();
                List<BDataTransmissionTask> totalCount = transmissionTaskService.lambdaQuery()
                        .eq(BDataTransmissionTask::getSatelliteId, satelliteStation.getSatelliteId())
                        .eq(BDataTransmissionTask::getStationId, satelliteStation.getStationId())
                        .le(null != scheduledEndTime, BDataTransmissionTask::getScheduledEndTime, scheduledEndTime)
                        .ge(null != scheduledStartTime, BDataTransmissionTask::getScheduledStartTime, scheduledStartTime)
                        .list();
                List<BDataTransmissionTask> remainedCount = new ArrayList<>();
                List<BDataTransmissionTask> passedCount = new ArrayList<>();
                for (BDataTransmissionTask task : totalCount) {
                    Integer task1 = task.getDatFileParseFlag();
                    if ("2".equals(String.valueOf(task1)) || "3".equals(String.valueOf(task1))) {
                        passedCount.add(task);
                    } else if ("0".equals(String.valueOf(task1)) || "1".equals(String.valueOf(task1)) || "".equals(String.valueOf(task1)) || null == String.valueOf(task1)) {
                        remainedCount.add(task);
                    }
                }
                receiveInfos1.setStationName(station.getName());
                receiveInfos1.setTotalCount(totalCount.size());
                receiveInfos1.setRemainedCount(remainedCount.size());
                receiveInfos1.setPassedCount(passedCount.size());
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
        if (null == demands.getSatelliteId()) {
            return CommonResponse.validateError("请指定卫星id");
        }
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
        bUrgentTask.setSatelliteId(demands.getSatelliteId());
        urgentTaskService.saveUrgentTask(bUrgentTask);
        return CommonResponse.success();
    }

    /**
     * 地面站状态接口 6.3.6
     */
    @RequestMapping("/stationStatus")
    public CommonResponse<Map<Long, List<BStation>>> stationStatus(Long[] satelliteIds, Long[] stationIds) {
        if (null == satelliteIds || satelliteIds.length == 0) {
            return CommonResponse.validateError("请输入卫星ID");
        }
        if (null == stationIds) {
            List<RSatelliteStation> satelliteStations = satelliteStationService.lambdaQuery()
                    .in(RSatelliteStation::getSatelliteId, satelliteIds)
                    .in(null != stationIds && stationIds.length > 0, RSatelliteStation::getStationId, stationIds).list();
            List<BStation> stations = new ArrayList<>();
            for (RSatelliteStation satelliteStation : satelliteStations) {
                BStation station = stationService.lambdaQuery()
                        .eq(BStation::getId, satelliteStation.getStationId())
                        .select(BStation::getId, BStation::getName, BStation::getProviderId, BStation::getLongitude, BStation::getAltitude, BStation::getLatitude, BStation::getStatus)
                        .one();
                BProvider provider = providerService.lambdaQuery().eq(BProvider::getId, station.getProviderId()).select(BProvider::getName).one();
                station.setProvider(provider);
                String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, station.getProviderId().toString());
                Object obj = redisService.hGet(linkKey, 8 + "@" + 1);
                station.setConnectionStatus(null != obj);
                stations.add(station);
            }
            List<BStation> stations1 = stations.stream().distinct().collect(Collectors.toList());
            Map<Long, List<BStation>> map = stations1.stream().collect(Collectors.groupingBy(BStation::getProviderId));
            return CommonResponse.success(map);
        } else {
            List<BStation> stations = new ArrayList<>();
            for (Long stationId : stationIds) {
                BStation station = stationService.lambdaQuery()
                        .eq(BStation::getId, stationId)
                        .select(BStation::getId, BStation::getName, BStation::getProviderId, BStation::getLongitude, BStation::getAltitude, BStation::getLatitude, BStation::getStatus)
                        .one();
                BProvider provider = providerService.lambdaQuery().eq(BProvider::getId, station.getProviderId()).select(BProvider::getName).one();
                station.setProvider(provider);
                String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, station.getProviderId().toString());
                //获取气象卫星  遥测状态,不为空则链路状态为true
                Object obj = redisService.hGet(linkKey, 8 + "@" + 1);
                station.setConnectionStatus(null != obj);
                stations.add(station);
            }
            List<BStation> stations1 = stations.stream().distinct().collect(Collectors.toList());
            Map<Long, List<BStation>> map = stations1.stream().collect(Collectors.groupingBy(BStation::getProviderId));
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
