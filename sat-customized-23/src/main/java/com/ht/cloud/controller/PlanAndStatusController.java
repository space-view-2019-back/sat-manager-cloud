package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.google.common.collect.Lists;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.MissionDemands;
import com.ht.cloud.bo.PolygonBO;
import com.ht.cloud.bo.ReceiveInfos;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.TypeEnums;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.ArrayUtil;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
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
        if (ArrayUtil.isEmpty(satelliteIds)) {
            return CommonResponse.validateError("请输入卫星ID");
        }
        //目前只让查QX
        satelliteIds = Arrays.asList(8L).toArray(new Long[1]);
        Map<Long, BSatellite> satelliteMap = satelliteService.lambdaQuery().in(BSatellite::getId, satelliteIds).select(BSatellite::getId, BSatellite::getCnName).list().stream().collect(Collectors.toMap(BSatellite::getId, e -> e));
        Map<Long, List<DCustomizedEnumerate23>> enumConfigMap = idCustomizedEnumerate23Service.lambdaQuery().in(DCustomizedEnumerate23::getSatelliteId, satelliteIds).list().stream().collect(Collectors.groupingBy(DCustomizedEnumerate23::getSatelliteId));
        Map<String, Map<String, Object>> queryMap = new HashMap<>();
        satelliteMap.forEach((satId, configDetailList) -> {
            Map<String, Object> map = new HashMap<>();
            enumConfigMap.get(satId).forEach(configDetail -> {
                List<Long> ids = StrUtil.split(configDetail.getValue(), ",").stream().map(item -> Long.valueOf(item.trim())).collect(Collectors.toList());
                switch (configDetail.getLabel()) {
                    case "BatteryStatus":
                        for (Long id : ids) {
                            BParam param = new BParam();
                            BParamData paramData = new BParamData();
                            Object paramObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID, String.valueOf(id));
                            Object paramDataObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, String.valueOf(id));
                            if (null != paramObj) {
                                param = JacksonUtil.parseObject(paramObj.toString(), BParam.class);
                            }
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
                            if (null != paramDataObj) {
                                paramData = JacksonUtil.parseObject(paramDataObj.toString(), BParamData.class);
                            }
                            if (null != param.getParaName() && null != paramData.getParamValue()) {
                                if (param.getParaName().equals("固存回放地址")) {
                                    playback = paramData.getParamValue();
                                } else if (param.getParaName().equals("固存记录地址")) {
                                    record = paramData.getParamValue();
                                }
                            }
                        }
                        Double dataTransmissionStatus = 0.0;
                        if (null != record && null != playback) {
                            if (record >= playback) {
                                dataTransmissionStatus = (playback - record) / total;
                                map.put("数传固存状态", dataTransmissionStatus);
                            } else {
                                dataTransmissionStatus = ((record + 1) + (total - playback)) / total;
                                map.put("数传固存状态", dataTransmissionStatus);
                            }
                        }
                        break;
                    case "StartPointPosition":
                        String[] arr = {"未知", "未知"};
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
            });
            queryMap.put(satelliteMap.get(satId).getCnName(), map);
        });
        return CommonResponse.success(queryMap);
    }

    /**
     * 地面站接收计划信息接口 6.3.3
     */
    @RequestMapping("receiveTask")
    public CommonResponse<Map<Long, List<BDataTransmissionTask>>> receiveTask(Long[] satelliteIds, Long[] stationIds, String startTime, String endTime) {
        if (ArrayUtil.isEmpty(satelliteIds)) {
            return CommonResponse.validateError("请输入卫星ID");
        }
        //目前只让查QX
        satelliteIds = Arrays.asList(8L).toArray(new Long[1]);
        if (StrUtil.isBlank(startTime) || StrUtil.isBlank(endTime)) {
            return CommonResponse.validateError("请输入正确的开始/结束时间");
        }
        LocalDateTime scheduledStartTime = DateUtil.parseLocalDateTime(startTime);
        LocalDateTime scheduledEndTime = DateUtil.parseLocalDateTime(endTime);
        if (ObjectUtil.isEmpty(scheduledStartTime) || ObjectUtil.isEmpty(scheduledEndTime)) {
            return CommonResponse.validateError("请输入正确的开始/结束时间");
        }
        Map<Long, BSatellite> satelliteMap = satelliteService.lambdaQuery().in(BSatellite::getId, satelliteIds).select(BSatellite::getId, BSatellite::getCnName).list().stream().collect(Collectors.toMap(BSatellite::getId, e -> e));
        Map<Long, BStation> stationMap = getStationInfo(satelliteIds, stationIds);
        if(CollectionUtil.isEmpty(stationMap)){
            return CommonResponse.success();
        }
        List<BDataTransmissionTask> dataTransmissionTasks = transmissionTaskService.lambdaQuery()
                .select(BDataTransmissionTask::getId, BDataTransmissionTask::getStationId, BDataTransmissionTask::getSatelliteId, BDataTransmissionTask::getActualStartTime, BDataTransmissionTask::getActualEndTime, BDataTransmissionTask::getScheduledStartTime, BDataTransmissionTask::getScheduledEndTime)
                .in(BDataTransmissionTask::getSatelliteId, satelliteIds)
                .in(ArrayUtil.isNotEmpty(stationIds), BDataTransmissionTask::getStationId, stationIds)
                .le(BDataTransmissionTask::getScheduledEndTime, DateUtil.parseLocalDateTime(endTime))
                .ge(BDataTransmissionTask::getScheduledStartTime, DateUtil.parseLocalDateTime(startTime))
                .orderByAsc(BDataTransmissionTask::getScheduledStartTime).list();
        dataTransmissionTasks.forEach(task -> {
            task.setSatellite(satelliteMap.get(task.getSatelliteId()));
            BStation station = stationMap.get(task.getStationId());
            if (ObjectUtil.isEmpty(station)) {
                station = new BStation();
                station.setId(task.getStationId());
                station.setName("未知");
                station.setLongitude(Double.NaN);
                station.setLatitude(Double.NaN);
                station.setAltitude(Double.NaN);
            }
            task.setStation(station);
        });
        return CommonResponse.success(dataTransmissionTasks.stream().collect(Collectors.groupingBy(BDataTransmissionTask::getId)));
    }

    private Map<Long, BStation> getStationInfo(Long[] satelliteIds, Long[] stationIds) {
        List<RSatelliteStation> queryStaList = satelliteStationService.lambdaQuery()
                .in(RSatelliteStation::getSatelliteId, satelliteIds)
                .in(ArrayUtil.isNotEmpty(stationIds), RSatelliteStation::getStationId, stationIds).list();
       if(CollectionUtil.isEmpty(queryStaList)){
           return null;
       }
       return stationService.lambdaQuery().in(BStation::getId, queryStaList.stream().map(item -> item.getStationId()).collect(Collectors.toSet())).select(BStation::getId, BStation::getName, BStation::getProviderId, BStation::getLongitude, BStation::getAltitude, BStation::getLatitude, BStation::getStatus).list().stream().collect(Collectors.toMap(BStation::getId, e -> e));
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
        if (ArrayUtil.isEmpty(satelliteIds)) {
            return CommonResponse.validateError("请输入卫星ID");
        }
        //目前只让查QX
        satelliteIds = Arrays.asList(8L).toArray(new Long[1]);
        if (StrUtil.isBlank(startTime) || StrUtil.isBlank(endTime)) {
            return CommonResponse.validateError("请输入正确的开始/结束时间");
        }
        LocalDateTime scheduledStartTime = DateUtil.parseLocalDateTime(startTime);
        LocalDateTime scheduledEndTime = DateUtil.parseLocalDateTime(endTime);
        if (ObjectUtil.isEmpty(scheduledStartTime) || ObjectUtil.isEmpty(scheduledEndTime)) {
            return CommonResponse.validateError("请输入正确的开始/结束时间");
        }
        Map<Long, BStation> stationMap = getStationInfo(satelliteIds, stationIds);
        if(CollectionUtil.isEmpty(stationMap)){
            return CommonResponse.success();
        }
        List<BDataTransmissionTask> dataTaskList = transmissionTaskService.lambdaQuery()
                .select(BDataTransmissionTask::getSatelliteId, BDataTransmissionTask::getStationId, BDataTransmissionTask::getDatFileParseFlag)
                .in(BDataTransmissionTask::getSatelliteId, satelliteIds)
                .in(ArrayUtil.isNotEmpty(stationIds), BDataTransmissionTask::getStationId, stationIds)
                .le(BDataTransmissionTask::getScheduledEndTime, scheduledEndTime)
                .ge(BDataTransmissionTask::getScheduledStartTime, scheduledStartTime)
                .isNotNull(BDataTransmissionTask::getStationId)
                .list();
        Map<String, List<ReceiveInfos>> receiveInfosMap = new HashMap<>();
        stationMap.forEach((staId, staInfo) -> {
            receiveInfosMap.put(staInfo.getName(), Arrays.asList(new ReceiveInfos(staInfo.getName())));
        });
        //先按卫星分组
        Map<Long, List<BDataTransmissionTask>> satTaskMap = dataTaskList.stream().collect(Collectors.groupingBy(BDataTransmissionTask::getSatelliteId));
        satTaskMap.values().forEach(satTaskList -> {
            //再按照地面分组
            Map<Long, List<BDataTransmissionTask>> staTaskMap = satTaskList.stream().collect(Collectors.groupingBy(BDataTransmissionTask::getStationId));
            staTaskMap.forEach((staId, staTaskList) -> {
                AtomicInteger passedCount = new AtomicInteger(0), remainedCount = new AtomicInteger(0);
                staTaskList.forEach(taskInfo -> {
                    int flag = taskInfo.getDatFileParseFlag().intValue();
                    switch (flag) {
                        case 0:
                        case 1:
                            remainedCount.getAndIncrement();
                            break;
                        case 2:
                        case 3:
                            passedCount.getAndIncrement();
                            break;
                    }
                    BStation station = stationMap.get(staId);
                    if (ObjectUtil.isNotEmpty(station)) {
                        ReceiveInfos receiveInfos = receiveInfosMap.get(station.getName()).get(0);
                        receiveInfos.setTotalCount(staTaskList.size());
                        receiveInfos.setPassedCount(passedCount.get());
                        receiveInfos.setRemainedCount(remainedCount.get());
                    }
                });
            });
        });
        return CommonResponse.success(receiveInfosMap);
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
        if (ArrayUtil.isEmpty(satelliteIds)) {
            return CommonResponse.validateError("请输入卫星ID");
        }
        //目前只让查QX
        satelliteIds = Arrays.asList(8L).toArray(new Long[1]);
        List<RSatelliteStation> queryStaList = satelliteStationService.lambdaQuery()
                .in(RSatelliteStation::getSatelliteId, satelliteIds)
                .in(ArrayUtil.isNotEmpty(stationIds), RSatelliteStation::getStationId, stationIds).list();
        if(CollectionUtil.isEmpty(queryStaList)){
            return CommonResponse.success();
        }
        Map<Long, List<RSatelliteStation>> satStaMap = queryStaList.stream().collect(Collectors.groupingBy(RSatelliteStation::getSatelliteId));
        Map<Long, String> providerMap = providerService.lambdaQuery().select(BProvider::getName, BProvider::getId).list().stream().collect(Collectors.toMap(BProvider::getId, e -> e.getName()));
        Map<Long, BStation> stationMap = stationService.lambdaQuery().in(BStation::getId, queryStaList.stream().map(item -> item.getStationId()).collect(Collectors.toSet())).select(BStation::getId, BStation::getName, BStation::getProviderId, BStation::getLongitude, BStation::getAltitude, BStation::getLatitude, BStation::getStatus).list().stream().collect(Collectors.toMap(BStation::getId, e -> e));
        List<BStation> retStaList = new ArrayList<>();
        satStaMap.values().forEach(staList -> {
            staList.forEach(rSta -> {
                BStation staInfo = stationMap.get(rSta.getStationId());
                BProvider proInfo = new BProvider();
                proInfo.setName(providerMap.get(staInfo.getProviderId()));
                staInfo.setProvider(proInfo);
                String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, staInfo.getProviderId());
                Object obj = redisService.hGet(linkKey, rSta.getSatelliteId() + "@RECEIVE_TELEMETRY");
                staInfo.setConnectionStatus(null != obj);
                retStaList.add(staInfo);
            });
        });
        Map<Long, List<BStation>> map = retStaList.stream().collect(Collectors.groupingBy(BStation::getProviderId));
        return CommonResponse.success(map);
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