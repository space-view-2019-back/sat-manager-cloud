package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.io.IoUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.poi.excel.BigExcelWriter;
import cn.hutool.poi.excel.ExcelUtil;
import cn.hutool.poi.excel.StyleSet;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.HealthCheckMessageBO;
import com.ht.cloud.bo.param.ProtocolParam;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.dto.ParamReportQueryDTO;
import com.ht.cloud.dto.QueryLiveParam;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.CustomizedParamHandleTypeEnum;
import com.ht.cloud.enums.NumberSystemEnum;
import com.ht.cloud.enums.SaveDataSource;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import com.ht.cloud.vo.ParamReportVO;
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import java.io.File;
import java.io.UnsupportedEncodingException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description: 遥测参数对应controller
 * @author: JiachengLai
 * @create: 2021-04-28
 **/

@Slf4j
@RestController
@RequestMapping("/paramData")
public class ParamDataController {
    @Autowired
    private IBParamService paramService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IBParamDataService paramDataService;

    @Autowired
    private InstructionFeignService instructionFeignService;

    @Autowired
    private ITDBParamDataService tdParamDataService;

    @Autowired
    private IBCustomizedPackageService customizedPackageService;

    @Autowired
    private IBCustomizedParamService customizedParamService;

    @Autowired
    private IRedisService redisService;

    /**
     * 获取参数的最新数据
     *
     * @param satelliteId 卫星id
     * @param paraCodes   查询参数的paramCode
     */
    @RequestMapping("/queryLatest")
    public CommonResponse<?> queryLatest(Long satelliteId, String[] paraCodes) {
        List<BParam> paramList = this.paramService.lambdaQuery()
                .eq(BParam::getSatelliteId, satelliteId)
                .in(BParam::getParaCode, paraCodes)
                .list();

        Map<Long, BParam> idBParamMap = paramList.stream().collect(Collectors.toMap(BParam::getId, e -> e));
        List<Long> paramIds = paramList.stream().map(BParam::getId).collect(Collectors.toList());
        Map<Long, String> idParamCodeMap = paramList.stream().collect(Collectors.toMap(BParam::getId, BParam::getParaCode));

        /* 获取对应参数最新数据 */
        QueryWrapper<BParamData> paramDataQueryWrapper = new QueryWrapper<>();
        paramDataQueryWrapper.select("param_id", "max(insert_time) insert_time");
        paramDataQueryWrapper.eq("satellite_id", satelliteId);
        paramDataQueryWrapper.eq("delay_flag", false);
        paramDataQueryWrapper.in("param_id", paramIds);
        paramDataQueryWrapper.groupBy("param_id");
        List<BParamData> newestParamDataList = this.paramDataService.list(paramDataQueryWrapper);

        /* 上一步得到的只有最新数据的paramId与insertTime */
        List<BParamData> paramDataList = new ArrayList<>();
        newestParamDataList.forEach(newestParamData -> {
            BParamData paramData = this.paramDataService.lambdaQuery()
                    .eq(BParamData::getParamId, newestParamData.getParamId())
                    .eq(BParamData::getInsertTime, newestParamData.getInsertTime())
                    .list().get(0);
            Long paramId = paramData.getParamId();
            paramData.setParam(idBParamMap.get(paramId));
            paramDataList.add(paramData);
        });

        /* 生成最终返回给页面的格式 */
        Map<String, BParamData> paramCodeBParamDataMap = new HashMap<>();
        paramDataList.forEach(data -> {
            Long paramId = data.getParamId();
            String paramCode = idParamCodeMap.get(paramId);
            paramCodeBParamDataMap.put(paramCode, data);
        });

        /* 从td也拿一遍数据 */
        paramIds.forEach(paramId -> {
            BParamData tdLastData = tdParamDataService.getLast(satelliteId, paramId);
            if (ObjectUtil.isNotNull(tdLastData)) {
                String paraCode = idParamCodeMap.get(paramId);
                BParamData mapData = paramCodeBParamDataMap.get(paraCode);
                if (ObjectUtil.isNull(mapData)) {
                    /* 若pg中不存在，而td中存在，使用td的数据 */
                    paramCodeBParamDataMap.put(paraCode, tdLastData);
                } else {
                    LocalDateTime pgInsertTime = mapData.getInsertTime();
                    LocalDateTime tdInsertTime = tdLastData.getInsertTime();
                    if (tdInsertTime.isAfter(pgInsertTime)) {
                        /* 如果td中数据比pg中数据还新，使用td中的数据 */
                        paramCodeBParamDataMap.put(paraCode, tdLastData);
                    }
                }
            }
        });

        return CommonResponse.success(paramCodeBParamDataMap);
    }


    @RequestMapping("/paramReport")
    public CommonResponse<List<ParamReportVO>> paramReport(@Valid @RequestBody ParamReportQueryDTO queryDTO) {
        String redisKey = String.format(RedisGlobalConstant.STRING_SMC_BASIC_PARAM_REPORT,queryDTO.getReportId());
        if(redisService.hasKey(redisKey)){
            try{
              return CommonResponse.success(tdParamDataService.runSql(queryDTO.getSql()));
            }catch (Exception e){
                log.error("查询错误==》》{}",queryDTO.getSql());
            }finally {
                redisService.del(redisKey);
            }
        }
        return CommonResponse.error("请求参数错误");
    }

    /**
     * 获得历史遥测遥测参数数据(按照星时分组)
     *
     * @param queryCondition 查询条件
     */
    @RequestMapping("/query")
    public CommonResponse<?> query(@RequestBody QueryCondition queryCondition) {
        /* 参数校验 */
        Long[] paramIds = queryCondition.getParamIds();
        LocalDateTime[] searchTimeRange = queryCondition.getSearchTimeRange();
        if (ArrayUtil.isEmpty(paramIds)) {
            return CommonResponse.validateError("传入参数id数组paramIds为空！");
        }
        if (ArrayUtil.isEmpty(searchTimeRange)) {
            return CommonResponse.validateError("传入查询时间范围searchTimeRange为空！");
        }

        /* 历史数据查询 */
        Long satelliteId = queryCondition.getSatelliteId();
        Integer paramType = queryCondition.getParamType();
        Integer timeType = queryCondition.getTimeType();
        List<BParamData> paramDatas = this.paramDataService.combineQuery(satelliteId, paramIds, timeType, paramType, searchTimeRange[0], searchTimeRange[1]);

        /* 根据星时与参数名去重 */
        List<BParamData> distinctParamDatas = new ArrayList<>();
        paramDatas.stream()
                .filter(distinctByKey(o -> o.getParamId() + "_" + o.getSatelliteTime()))
                .forEach(distinctParamDatas::add);

        /* 指令根据星时分组 */
        Map<String, Object> result = new LinkedHashMap<>();
        distinctParamDatas.stream()
                .collect(Collectors.groupingBy(item -> DateUtil.formatByDefault(item.getSatelliteTime())))
                .entrySet()
                .stream()
                .sorted(Map.Entry.comparingByKey())
                .forEachOrdered(e -> result.put(e.getKey(), e.getValue()));

        return CommonResponse.success(result);
    }

    /**
     * 获得历史遥测遥测参数数据(为Table显示特殊优化，遥测参数查询页面专用)
     *
     * @param queryCondition 查询条件
     */
    @RequestMapping("/queryForTable")
    public CommonResponse<?> queryForTable(@RequestBody QueryCondition queryCondition) {
        /* 参数校验 */
        Long[] paramIds = queryCondition.getParamIds();
        LocalDateTime[] searchTimeRange = queryCondition.getSearchTimeRange();
        if (ArrayUtil.isEmpty(paramIds)) {
            return CommonResponse.validateError("传入参数id数组paramIds为空！");
        }
        if (ArrayUtil.isEmpty(searchTimeRange)) {
            return CommonResponse.validateError("传入查询时间范围searchTimeRange为空！");
        }
        /* 历史数据查询 */
        Long satelliteId = queryCondition.getSatelliteId();
        Integer paramType = queryCondition.getParamType();
        Integer timeType = queryCondition.getTimeType();
        Boolean showInstructionInfo = queryCondition.getShowInstructionInfo();
        Boolean accurateSatelliteTime = queryCondition.getAccurateSatelliteTime();
        List<Map<String, Object>> result = new ArrayList<>();
        List<BParamData> paramDatas = paramDataService.combineQuery(satelliteId, paramIds, timeType, paramType, searchTimeRange[0], searchTimeRange[1]);
        if (timeType == 1) {
            /* 根据星时与参数名去重 */
            List<BParamData> distinctParamDatas = new ArrayList<>();
            paramDatas.stream()
                    .filter(distinctByKey(o -> {
                        String distinctKey = o.getParamId() + "_";
                        if (accurateSatelliteTime) {
                            return distinctKey + DateUtil.formatAccurately(o.getSatelliteTime());
                        }
                        return distinctKey + DateUtil.formatByDefault(o.getSatelliteTime());
                    }))
                    .forEach(distinctParamDatas::add);
            paramDatas = distinctParamDatas;

            /* 获取指令日志信息 */
            if (showInstructionInfo && CollectionUtil.isNotEmpty(paramDatas)) {
                LocalDateTime insLogStartTime = paramDatas.get(0).getSatelliteTime().minusMinutes(1);
                LocalDateTime insLogEndTime = paramDatas.get(paramDatas.size() - 1).getSatelliteTime().plusMinutes(1);
                List<STelemetryPlanInstructionLog> instructionLogs = instructionFeignService.queryInstructionLogs(satelliteId, insLogStartTime, insLogEndTime).getInfo();

                /* 将指令日志封装为BParamData对象 */
                /* 根据星上时间分组 */
                Map<String, List<STelemetryPlanInstructionLog>> satelliteTimeInstructionsMap = new LinkedHashMap<>();
                instructionLogs.stream()
                        .collect(Collectors.groupingBy(item -> {
                            LocalDateTime satelliteTime = item.getSatelliteTime();
                            if (accurateSatelliteTime) {
                                return DateUtil.formatAccurately(satelliteTime);
                            }
                            return DateUtil.formatByDefault(satelliteTime);
                        }))
                        .entrySet()
                        .stream()
                        .sorted(Map.Entry.comparingByKey())
                        .forEachOrdered(e -> satelliteTimeInstructionsMap.put(e.getKey(), e.getValue().stream().sorted(Comparator.comparing(STelemetryPlanInstructionLog::getInsertTime)).collect(Collectors.toList())));

                /* 将分组后日志组装成paramValueDetail字段中内容 */
                for (Map.Entry<String, List<STelemetryPlanInstructionLog>> entry : satelliteTimeInstructionsMap.entrySet()) {
                    List<STelemetryPlanInstructionLog> insLogList = entry.getValue();
                    BParamData bParamData = new BParamData();
                    bParamData.setParamValueDetail("");
                    for (STelemetryPlanInstructionLog insLog : insLogList) {
                        RTelemetryPlanInstruction planInstruction = insLog.getPlanInstruction();
                        bParamData.setSatelliteId(satelliteId);
                        bParamData.setParamId(-1L);
                        bParamData.setRawValue(insLog.getInstructionId().toString());
                        bParamData.setDelayFlag(false);
                        bParamData.setSatelliteTime(insLog.getSatelliteTime());
                        bParamData.setInsertTime(insLog.getInsertTime());
                        if (ObjectUtil.isNull(planInstruction)) {
                            continue;
                        }
                        bParamData.setParamValueDetail(bParamData.getParamValueDetail() + planInstruction.getDescription() + "," + insLog.getNewDesc() + "<br/>");
                    }
                    paramDatas.add(bParamData);
                }
            }

            /* 指令根据星时分组 */
            Map<String, List<BParamData>> satTimeBParamDataListMap = new LinkedHashMap<>();
            paramDatas.stream()
                    .collect(Collectors.groupingBy(item -> {
                        LocalDateTime satelliteTime = item.getSatelliteTime();
                        if (accurateSatelliteTime) {
                            return DateUtil.formatAccurately(satelliteTime);
                        }
                        return DateUtil.formatByDefault(satelliteTime);
                    }))
                    .entrySet()
                    .stream()
                    .sorted(Map.Entry.comparingByKey())
                    .forEachOrdered(e -> satTimeBParamDataListMap.put(e.getKey(), e.getValue()));

            /* 处理为前端Table显示专用格式
             *   [{
             *      satelliteTime:'2021-06-03 00:00:00',
             *      paramId1:BParamData1,
             *      paramId2:BParamData2,
             *      ...
             *  }]
             *  */
            satTimeBParamDataListMap.forEach((satelliteTime, paraDataList) -> {
                Map<String, Object> tempMap = new HashMap<>();
                tempMap.put("satelliteTime", satelliteTime);
                paraDataList.forEach(paraData -> tempMap.put(paraData.getParamId().toString(), paraData));
                result.add(tempMap);
            });

        } else if (timeType == 2) {
            /* 根据插入时间与参数名去重 */
            List<BParamData> distinctParamDatas = new ArrayList<>();
            paramDatas.stream()
                    .filter(distinctByKey(o -> o.getParamId() + "_" + DateUtil.formatByDefault(o.getInsertTime())))
                    .forEach(distinctParamDatas::add);
            paramDatas = distinctParamDatas;

            /* 获取指令日志信息 */
            if (showInstructionInfo && CollectionUtil.isNotEmpty(paramDatas)) {
                LocalDateTime insLogStartTime = paramDatas.get(0).getSatelliteTime().minusMinutes(1);
                LocalDateTime insLogEndTime = paramDatas.get(paramDatas.size() - 1).getSatelliteTime().plusMinutes(1);
                List<STelemetryPlanInstructionLog> instructionLogs = instructionFeignService.queryInstructionLogs(satelliteId, insLogStartTime, insLogEndTime).getInfo();

                /* 将指令日志封装为BParamData对象 */
                /* 根据插入时间分组 */
                Map<String, List<STelemetryPlanInstructionLog>> insertTimeInstructionsMap = new LinkedHashMap<>();
                instructionLogs.stream()
                        .collect(Collectors.groupingBy(item -> DateUtil.formatByDefault(item.getInsertTime())))
                        .entrySet()
                        .stream()
                        .sorted(Map.Entry.comparingByKey())
                        .forEachOrdered(e -> insertTimeInstructionsMap.put(e.getKey(), e.getValue().stream().sorted(Comparator.comparing(STelemetryPlanInstructionLog::getInsertTime)).collect(Collectors.toList())));
                /* 将分组后日志组装成paramValueDetail字段中内容 */
                for (Map.Entry<String, List<STelemetryPlanInstructionLog>> entry : insertTimeInstructionsMap.entrySet()) {
                    List<STelemetryPlanInstructionLog> insLogList = entry.getValue();
                    BParamData bParamData = new BParamData();
                    bParamData.setParamValueDetail("");
                    for (STelemetryPlanInstructionLog insLog : insLogList) {
                        RTelemetryPlanInstruction planInstruction = insLog.getPlanInstruction();
                        bParamData.setSatelliteId(satelliteId);
                        bParamData.setParamId(-1L);
                        bParamData.setRawValue(insLog.getInstructionId().toString());
                        bParamData.setDelayFlag(false);
                        bParamData.setSatelliteTime(insLog.getSatelliteTime());
                        bParamData.setInsertTime(insLog.getInsertTime());
                        if (ObjectUtil.isNull(planInstruction)) {
                            continue;
                        }
                        bParamData.setParamValueDetail(bParamData.getParamValueDetail() + planInstruction.getDescription() + "," + insLog.getNewDesc() + "<br/>");
                    }
                    paramDatas.add(bParamData);
                }
            }

            /* 指令根据插入时间分组 */
            Map<String, List<BParamData>> insertTimeBParamDataListMap = new LinkedHashMap<>();
            paramDatas.stream().collect(Collectors.groupingBy(item -> DateUtil.formatByDefault(item.getInsertTime())))
                    .entrySet().stream().sorted(Map.Entry.comparingByKey())
                    .forEachOrdered(e -> insertTimeBParamDataListMap.put(e.getKey(), e.getValue()));

            /* 处理为前端Table显示专用格式
             *   [{
             *      insertTime:'2021-06-03 00:00:00',
             *      paramId1:BParamData1,
             *      paramId2:BParamData2,
             *      ...
             *  }]
             *  */
            insertTimeBParamDataListMap.forEach((insertTime, paraDataList) -> {
                Map<String, Object> tempMap = new HashMap<>();
                tempMap.put("insertTime", insertTime);
                paraDataList.forEach(paraData -> {
                    tempMap.put(paraData.getParamId().toString(), paraData);
                });
                result.add(tempMap);
            });
        }

        return CommonResponse.success(result);
    }

    /**
     * 获得历史遥测遥测参数数据(为Table显示特殊优化，遥测参数查询页面专用)
     *
     * @param query 查询条件
     */
    @RequestMapping("/queryForTableNew")
    public CommonResponse<?> queryForTableNew(@Valid @RequestBody QueryLiveParam query) {
        /* 批量取出卫星参数 */
        Map<String,List<String>> paramCodeMap = new HashMap<>();
        query.getParamIds().forEach(paramId->{
           List<String> paramInfoList = StrUtil.split(paramId,"_");
           String paramCode = paramInfoList.get(1);
           StrUtil.split(paramInfoList.get(0),",").forEach(satelliteId->{
               List<String> paramList =  paramCodeMap.putIfAbsent(satelliteId,new ArrayList<>());
               paramList.add(paramCode);
           });
        });
        Integer paramType = query.getParamType().getType();
        Integer timeType = query.getTimeType().getType();
        Boolean showInstructionInfo = query.isShowInstructionInfo();
        Boolean accurateSatelliteTime = query.isAccurateSatelliteTime();
        List<Map<String, Object>> result = new ArrayList<>();
        paramCodeMap.forEach((satelliteIdStr,paramCodeList)->{
           List<Object> paramObjectList = redisService.hGetBatch(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BPARAM_SATELLITEID_PARACODE_BPARAM,satelliteIdStr),paramCodeList.stream().collect(Collectors.toList()));
           Long[] paramIds =  paramObjectList.stream().filter(paramDataJson->ObjectUtil.isNotNull(paramDataJson)).map(paramDataJson-> JacksonUtil.parseObject(paramDataJson, BParam.class).getId())
                   .collect(Collectors.toList()).toArray(new Long[]{});
            Long satelliteId = Long.valueOf(satelliteIdStr);
            BSatellite satellite  = satelliteService.getById(satelliteId);
            List<BParamData> paramDatas = paramDataService.combineQuery(satelliteId, paramIds, timeType, paramType, query.getStartTime(), query.getEndTime());
            if (timeType == 1) {
                /* 根据星时与参数名去重 */
                List<BParamData> distinctParamDatas = new ArrayList<>();
                paramDatas.stream()
                        .filter(distinctByKey(o -> {
                            String distinctKey = o.getParamId() + "_";
                            if (accurateSatelliteTime) {
                                return distinctKey + DateUtil.formatAccurately(o.getSatelliteTime());
                            }
                            return distinctKey + DateUtil.formatByDefault(o.getSatelliteTime());
                        }))
                        .forEach(distinctParamDatas::add);
                paramDatas = distinctParamDatas;
                /* 获取指令日志信息 */
                if (showInstructionInfo && CollectionUtil.isNotEmpty(paramDatas)) {
                    LocalDateTime insLogStartTime = paramDatas.get(0).getSatelliteTime().minusMinutes(1);
                    LocalDateTime insLogEndTime = paramDatas.get(paramDatas.size() - 1).getSatelliteTime().plusMinutes(1);
                    List<STelemetryPlanInstructionLog> instructionLogs = instructionFeignService.queryInstructionLogs(satelliteId, insLogStartTime, insLogEndTime).getInfo();

                    /* 将指令日志封装为BParamData对象 */
                    /* 根据星上时间分组 */
                    Map<String, List<STelemetryPlanInstructionLog>> satelliteTimeInstructionsMap = new LinkedHashMap<>();
                    instructionLogs.stream()
                            .collect(Collectors.groupingBy(item -> {
                                LocalDateTime satelliteTime = item.getSatelliteTime();
                                if (accurateSatelliteTime) {
                                    return DateUtil.formatAccurately(satelliteTime);
                                }
                                return DateUtil.formatByDefault(satelliteTime);
                            }))
                            .entrySet()
                            .stream()
                            .sorted(Map.Entry.comparingByKey())
                            .forEachOrdered(e -> satelliteTimeInstructionsMap.put(e.getKey(), e.getValue().stream().sorted(Comparator.comparing(STelemetryPlanInstructionLog::getInsertTime)).collect(Collectors.toList())));

                    /* 将分组后日志组装成paramValueDetail字段中内容 */
                    for (Map.Entry<String, List<STelemetryPlanInstructionLog>> entry : satelliteTimeInstructionsMap.entrySet()) {
                        List<STelemetryPlanInstructionLog> insLogList = entry.getValue();
                        BParamData bParamData = new BParamData();
                        bParamData.setParamValueDetail("");
                        for (STelemetryPlanInstructionLog insLog : insLogList) {
                            RTelemetryPlanInstruction planInstruction = insLog.getPlanInstruction();
                            bParamData.setSatelliteId(satelliteId);
                            bParamData.setParamId(-1L);
                            bParamData.setRawValue(insLog.getInstructionId().toString());
                            bParamData.setDelayFlag(false);
                            bParamData.setSatelliteTime(insLog.getSatelliteTime());
                            bParamData.setInsertTime(insLog.getInsertTime());
                            if (ObjectUtil.isNull(planInstruction)) {
                                continue;
                            }
                            bParamData.setParamValueDetail(bParamData.getParamValueDetail() + planInstruction.getDescription() + "," + insLog.getNewDesc() + "<br/>");
                        }
                        paramDatas.add(bParamData);
                    }
                }

                /* 指令根据星时分组 */
                Map<String, List<BParamData>> satTimeBParamDataListMap = new LinkedHashMap<>();
                paramDatas.stream()
                        .collect(Collectors.groupingBy(item -> {
                            LocalDateTime satelliteTime = item.getSatelliteTime();
                            if (accurateSatelliteTime) {
                                return DateUtil.formatAccurately(satelliteTime);
                            }
                            return DateUtil.formatByDefault(satelliteTime);
                        }))
                        .entrySet()
                        .stream()
                        .sorted(Map.Entry.comparingByKey())
                        .forEachOrdered(e -> satTimeBParamDataListMap.put(e.getKey(), e.getValue()));

                /* 处理为前端Table显示专用格式
                 *   [{
                 *      satelliteTime:'2021-06-03 00:00:00',
                 *      paramId1:BParamData1,
                 *      paramId2:BParamData2,
                 *      ...
                 *  }]
                 *  */
                satTimeBParamDataListMap.forEach((satelliteTime, paraDataList) -> {
                    Map<String, Object> tempMap = new HashMap<>();
                    tempMap.put("satelliteTime", satelliteTime);
                    tempMap.put("satelliteInfo", satellite.getCnName());
                    paraDataList.forEach(paraData -> tempMap.put(paraData.getParamId().toString(), paraData));
                    result.add(tempMap);
                });

            } else if (timeType == 2) {
                /* 根据插入时间与参数名去重 */
                List<BParamData> distinctParamDatas = new ArrayList<>();
                paramDatas.stream()
                        .filter(distinctByKey(o -> o.getParamId() + "_" + DateUtil.formatByDefault(o.getInsertTime())))
                        .forEach(distinctParamDatas::add);
                paramDatas = distinctParamDatas;

                /* 获取指令日志信息 */
                if (showInstructionInfo && CollectionUtil.isNotEmpty(paramDatas)) {
                    LocalDateTime insLogStartTime = paramDatas.get(0).getSatelliteTime().minusMinutes(1);
                    LocalDateTime insLogEndTime = paramDatas.get(paramDatas.size() - 1).getSatelliteTime().plusMinutes(1);
                    List<STelemetryPlanInstructionLog> instructionLogs = instructionFeignService.queryInstructionLogs(satelliteId, insLogStartTime, insLogEndTime).getInfo();

                    /* 将指令日志封装为BParamData对象 */
                    /* 根据插入时间分组 */
                    Map<String, List<STelemetryPlanInstructionLog>> insertTimeInstructionsMap = new LinkedHashMap<>();
                    instructionLogs.stream()
                            .collect(Collectors.groupingBy(item -> DateUtil.formatByDefault(item.getInsertTime())))
                            .entrySet()
                            .stream()
                            .sorted(Map.Entry.comparingByKey())
                            .forEachOrdered(e -> insertTimeInstructionsMap.put(e.getKey(), e.getValue().stream().sorted(Comparator.comparing(STelemetryPlanInstructionLog::getInsertTime)).collect(Collectors.toList())));
                    /* 将分组后日志组装成paramValueDetail字段中内容 */
                    for (Map.Entry<String, List<STelemetryPlanInstructionLog>> entry : insertTimeInstructionsMap.entrySet()) {
                        List<STelemetryPlanInstructionLog> insLogList = entry.getValue();
                        BParamData bParamData = new BParamData();
                        bParamData.setParamValueDetail("");
                        for (STelemetryPlanInstructionLog insLog : insLogList) {
                            RTelemetryPlanInstruction planInstruction = insLog.getPlanInstruction();
                            bParamData.setSatelliteId(satelliteId);
                            bParamData.setParamId(-1L);
                            bParamData.setRawValue(insLog.getInstructionId().toString());
                            bParamData.setDelayFlag(false);
                            bParamData.setSatelliteTime(insLog.getSatelliteTime());
                            bParamData.setInsertTime(insLog.getInsertTime());
                            if (ObjectUtil.isNull(planInstruction)) {
                                continue;
                            }
                            bParamData.setParamValueDetail(bParamData.getParamValueDetail() + planInstruction.getDescription() + "," + insLog.getNewDesc() + "<br/>");
                        }
                        paramDatas.add(bParamData);
                    }
                }

                /* 指令根据插入时间分组 */
                Map<String, List<BParamData>> insertTimeBParamDataListMap = new LinkedHashMap<>();
                paramDatas.stream().collect(Collectors.groupingBy(item -> DateUtil.formatByDefault(item.getInsertTime())))
                        .entrySet().stream().sorted(Map.Entry.comparingByKey())
                        .forEachOrdered(e -> insertTimeBParamDataListMap.put(e.getKey(), e.getValue()));

                /* 处理为前端Table显示专用格式
                 *   [{
                 *      insertTime:'2021-06-03 00:00:00',
                 *      paramId1:BParamData1,
                 *      paramId2:BParamData2,
                 *      ...
                 *  }]
                 *  */
                insertTimeBParamDataListMap.forEach((insertTime, paraDataList) -> {
                    Map<String, Object> tempMap = new HashMap<>();
                    tempMap.put("insertTime", insertTime);
                    tempMap.put("satelliteInfo", satellite.getCnName());
                    paraDataList.forEach(paraData -> {
                        tempMap.put(paraData.getParamId().toString(), paraData);
                    });
                    result.add(tempMap);
                });
            }
        });
        return CommonResponse.success(result);
    }

    /**
     * 导出参数数据到Excel
     *
     * @param queryCondition 查询条件
     */
    @RequestMapping("/exportToExcel")
    public void exportToExcel(@RequestBody QueryCondition queryCondition, HttpServletResponse response) throws Exception {
        /* 参数校验 */
        Long[] paramIds = queryCondition.getParamIds();
        LocalDateTime[] searchTimeRange = queryCondition.getSearchTimeRange();
        if (ArrayUtil.isEmpty(paramIds) || ArrayUtil.isEmpty(searchTimeRange)) {
            return;
        }

        /* 获取导出配置 */
        Long satelliteId = queryCondition.getSatelliteId();
        Integer paramType = queryCondition.getParamType();
        Integer timeType = queryCondition.getTimeType();
        Boolean showInstructionInfo = queryCondition.getShowInstructionInfo();
        Boolean accurateSatelliteTime = queryCondition.getAccurateSatelliteTime();

        /* 根据查询参数数据动态设定单次查询的天数与时间范围 */
        int dayInterval = 1;
//        int paramSize = paramIds.length;
//        if (paramSize >= 5 && paramSize < 10) {
//            dayInterval = 20;
//        } else if (paramSize >= 10 && paramSize < 15) {
//            dayInterval = 15;
//        } else if (paramSize >= 15 && paramSize < 25) {
//            dayInterval = 10;
//        } else if (paramSize >= 25) {
//            dayInterval = 7;
//        }
        List<LocalDateTime[]> searchTimeSplits = DateUtil.splitByDay(searchTimeRange[0], searchTimeRange[1], dayInterval);

        /* 设定一些初始值 */
        Boolean showSatelliteTime = queryCondition.getShowSatelliteTime();
        Boolean showInsertTime = queryCondition.getShowInsertTime();
        Boolean showRawValue = queryCondition.getShowRawValue();
        Boolean showParamValue = queryCondition.getShowParamValue();
        Boolean showParamValueDetail = queryCondition.getShowParamValueDetail();
        Map<Long, BParam> idBParamMap = this.paramService.lambdaQuery()
                .eq(BParam::getSatelliteId, satelliteId)
                .list()
                .stream()
                .collect(Collectors.toMap(BParam::getId, e -> e));
        List<Long> paramIdList = new ArrayList<>(Arrays.asList(paramIds));
        List<String> headerRow = new ArrayList<>();
        headerRow.add("序号");
        headerRow.add(timeType == 1 ? "星上时间" : "插入时间");
        for (Long paraId : paramIds) {
            BParam param = idBParamMap.get(paraId);
            if (showRawValue) {
                headerRow.add(String.format("%s_%s(源码值)", param.getParaCode(), param.getParaName()));
            }
            if (showParamValue) {
                headerRow.add(String.format("%s_%s(工程值)", param.getParaCode(), param.getParaName()));
            }
            if (showParamValueDetail) {
                headerRow.add(String.format("%s_%s(工程值详情)", param.getParaCode(), param.getParaName()));
            }
            if ((timeType == 1 && showInsertTime) || (timeType == 2 && showSatelliteTime)) {
                headerRow.add(String.format("%s_%s", param.getParaCode(), timeType == 1 ? "插入时间" : "星上时间"));
            }
        }
        if (showInstructionInfo) {
            headerRow.add("指令发送日志");
            paramIdList.add(-1L); // 指令发送日志的Id为-1
        }

        /* 设置Excel输出配置 */
        String sysTempDir = System.getProperty("java.io.tmpdir") + File.separator;
        String tempFilePath = sysTempDir + IdUtil.fastSimpleUUID() + ".xlsx";
        /* 通过工具类创建writer，默认创建xls格式 */
        File tempFile = new File(tempFilePath);// 创建这个file只是为了创建BigExcelWriter
        BigExcelWriter bigWriter = ExcelUtil.getBigWriter(tempFile);
        /* 设置输出文件文件名 */
        Map<Integer, String> paramTypeDescMap = new HashMap<Integer, String>() {{
            put(1, "");
            put(2, "(实时)");
            put(3, "(延时)");
        }};
        String fileName = String.format("遥测参数数据%s_%s-%s.xlsx", paramTypeDescMap.get(paramType)
                , DateUtil.format(searchTimeRange[0], "yyyyMMddHHmmss")
                , DateUtil.format(searchTimeRange[1], "yyyyMMddHHmmss"));
        /* 将中文字符转码，否则在response中会变成???? */
//        try {
//            fileName = new String(fileName.getBytes(StandardCharsets.UTF_8), "ISO8859-1");
//        } catch (UnsupportedEncodingException e) {
//            log.error("Excel导出文件名转码失败！", e);
//        }
        AtomicInteger excelDataIndex = new AtomicInteger(1);
        int count = 0;
        for (LocalDateTime[] searchTimes : searchTimeSplits) {
            // log.info("正在处理{}到{}之间的数据", searchTimes[0], searchTimes[1]);

            /* 历史数据查询 */
            List<Map<String, Object>> result = new ArrayList<>();
            List<BParamData> paramDatas = paramDataService.combineQuery(satelliteId, paramIds, timeType, paramType, searchTimes[0], searchTimes[1]);

            if (timeType == 1) {
                /* 根据星时与参数名去重 */
                List<BParamData> distinctParamDatas = new ArrayList<>();
                paramDatas.stream()
                        .filter(distinctByKey(o -> {
                            String distinctKey = o.getParamId() + "_";
                            if (accurateSatelliteTime) {
                                return distinctKey + DateUtil.formatAccurately(o.getSatelliteTime());
                            }
                            return distinctKey + DateUtil.formatByDefault(o.getSatelliteTime());
                        }))
                        .forEach(distinctParamDatas::add);
                paramDatas = distinctParamDatas;

                /* 获取指令日志信息 */
                if (showInstructionInfo && CollectionUtil.isNotEmpty(paramDatas)) {
                    LocalDateTime insLogStartTime = paramDatas.get(0).getSatelliteTime().minusMinutes(1);
                    LocalDateTime insLogEndTime = paramDatas.get(paramDatas.size() - 1).getSatelliteTime().plusMinutes(1);
                    List<STelemetryPlanInstructionLog> instructionLogs = instructionFeignService.queryInstructionLogs(satelliteId, insLogStartTime, insLogEndTime).getInfo();

                    /* 将指令日志封装为BParamData对象 */
                    /* 根据星上时间分组 */
                    Map<String, List<STelemetryPlanInstructionLog>> satelliteTimeInstructionsMap = new LinkedHashMap<>();
                    instructionLogs.stream()
                            .collect(Collectors.groupingBy(item -> {
                                LocalDateTime satelliteTime = item.getSatelliteTime();
                                if (accurateSatelliteTime) {
                                    return DateUtil.formatAccurately(satelliteTime);
                                }
                                return DateUtil.formatByDefault(satelliteTime);
                            }))
                            .entrySet()
                            .stream()
                            .sorted(Map.Entry.comparingByKey())
                            .forEachOrdered(e -> satelliteTimeInstructionsMap.put(e.getKey(), e.getValue()));
                    /* 将分组后日志组装成paramValueDetail字段中内容 */
                    for (Map.Entry<String, List<STelemetryPlanInstructionLog>> entry : satelliteTimeInstructionsMap.entrySet()) {
                        List<STelemetryPlanInstructionLog> insLogList = entry.getValue();
                        BParamData bParamData = new BParamData();
                        bParamData.setParamValueDetail("");
                        for (STelemetryPlanInstructionLog insLog : insLogList) {
                            RTelemetryPlanInstruction planInstruction = insLog.getPlanInstruction();
                            bParamData.setSatelliteId(satelliteId);
                            bParamData.setParamId(-1L);
                            bParamData.setRawValue(insLog.getInstructionId().toString());
                            bParamData.setDelayFlag(false);
                            bParamData.setSatelliteTime(insLog.getSatelliteTime());
                            bParamData.setInsertTime(insLog.getInsertTime());
                            if (ObjectUtil.isNull(planInstruction)) {
                                continue;
                            }
                            bParamData.setParamValueDetail(bParamData.getParamValueDetail() + planInstruction.getDescription() + "," + insLog.getNewDesc() + "<br/>");
                        }
                        paramDatas.add(bParamData);
                    }
                }

                /* 指令根据星时分组 */
                Map<String, List<BParamData>> satTimeBParamDataListMap = new LinkedHashMap<>();
                paramDatas.stream()
                        .collect(Collectors.groupingBy(item -> {
                            LocalDateTime satelliteTime = item.getSatelliteTime();
                            if (accurateSatelliteTime) {
                                return DateUtil.formatAccurately(satelliteTime);
                            }
                            return DateUtil.formatByDefault(satelliteTime);
                        }))
                        .entrySet()
                        .stream()
                        .sorted(Map.Entry.comparingByKey())
                        .forEachOrdered(e -> satTimeBParamDataListMap.put(e.getKey(), e.getValue()));

                /* 处理为前端Table显示专用格式
                 *   [{
                 *      satelliteTime:'2021-06-03 00:00:00',
                 *      paramId1:BParamData1,
                 *      paramId2:BParamData2,
                 *      ...
                 *  }]
                 *  */
                satTimeBParamDataListMap.forEach((satelliteTime, paraDataList) -> {
                    Map<String, Object> tempMap = new HashMap<>();
                    tempMap.put("satelliteTime", satelliteTime);
                    paraDataList.forEach(paraData -> {
                        tempMap.put(paraData.getParamId().toString(), paraData);
                    });
                    result.add(tempMap);
                });

            } else if (timeType == 2) {
                /* 根据插入时间与参数名去重 */
                List<BParamData> distinctParamDatas = new ArrayList<>();
                paramDatas.stream()
                        .filter(distinctByKey(o -> o.getParamId() + "_" + DateUtil.formatByDefault(o.getInsertTime())))
                        .forEach(distinctParamDatas::add);
                paramDatas = distinctParamDatas;

                /* 获取指令日志信息 */
                if (showInstructionInfo && CollectionUtil.isNotEmpty(paramDatas)) {
                    LocalDateTime insLogStartTime = paramDatas.get(0).getSatelliteTime().minusMinutes(1);
                    LocalDateTime insLogEndTime = paramDatas.get(paramDatas.size() - 1).getSatelliteTime().plusMinutes(1);
                    List<STelemetryPlanInstructionLog> instructionLogs = instructionFeignService.queryInstructionLogs(satelliteId, insLogStartTime, insLogEndTime).getInfo();

                    /* 将指令日志封装为BParamData对象 */
                    /* 根据插入时间分组 */
                    Map<String, List<STelemetryPlanInstructionLog>> insertTimeInstructionsMap = new LinkedHashMap<>();
                    instructionLogs.stream()
                            .collect(Collectors.groupingBy(item -> DateUtil.formatByDefault(item.getInsertTime())))
                            .entrySet()
                            .stream()
                            .sorted(Map.Entry.comparingByKey())
                            .forEachOrdered(e -> insertTimeInstructionsMap.put(e.getKey(), e.getValue()));
                    /* 将分组后日志组装成paramValueDetail字段中内容 */
                    for (Map.Entry<String, List<STelemetryPlanInstructionLog>> entry : insertTimeInstructionsMap.entrySet()) {
                        List<STelemetryPlanInstructionLog> insLogList = entry.getValue();
                        BParamData bParamData = new BParamData();
                        bParamData.setParamValueDetail("");
                        for (STelemetryPlanInstructionLog insLog : insLogList) {
                            RTelemetryPlanInstruction planInstruction = insLog.getPlanInstruction();
                            bParamData.setSatelliteId(satelliteId);
                            bParamData.setParamId(-1L);
                            bParamData.setRawValue(insLog.getInstructionId().toString());
                            bParamData.setDelayFlag(false);
                            bParamData.setSatelliteTime(insLog.getSatelliteTime());
                            bParamData.setInsertTime(insLog.getInsertTime());
                            if (ObjectUtil.isNull(planInstruction)) {
                                continue;
                            }
                            bParamData.setParamValueDetail(bParamData.getParamValueDetail() + planInstruction.getDescription() + "," + insLog.getNewDesc() + "<br/>");
                        }
                        paramDatas.add(bParamData);
                    }
                }

                /* 指令根据插入时间分组 */
                Map<String, List<BParamData>> insertTimeBParamDataListMap = new LinkedHashMap<>();
                paramDatas.stream()
                        .collect(Collectors.groupingBy(item -> DateUtil.formatByDefault(item.getInsertTime())))
                        .entrySet()
                        .stream()
                        .sorted(Map.Entry.comparingByKey())
                        .forEachOrdered(e -> insertTimeBParamDataListMap.put(e.getKey(), e.getValue()));

                insertTimeBParamDataListMap.forEach((insertTime, paraDataList) -> {
                    Map<String, Object> tempMap = new HashMap<>();
                    tempMap.put("insertTime", insertTime);
                    paraDataList.forEach(paraData -> {
                        tempMap.put(paraData.getParamId().toString(), paraData);
                    });
                    result.add(tempMap);
                });
            }

            /* 导出数据到Excel */
            List<List<String>> rows = new ArrayList<>();
            if (count == 0) {
                rows.add(headerRow);
            }
            result.forEach(detail -> {
                List<String> row = new ArrayList<>();
                row.add(String.valueOf(excelDataIndex.getAndIncrement())); // 数据序号
                row.add(timeType == 1 ? detail.get("satelliteTime").toString() : detail.get("insertTime").toString()); // 星时/插入时间
                for (Long paramId : paramIdList) {
                    BParamData paramData = (BParamData) detail.get(paramId.toString());
                    /* 指令日志信息 */
                    if (paramId == -1L) {
                        if (paramData == null) {
                            row.add("");
                            continue;
                        }
                        String paramValueDetail = paramData.getParamValueDetail();
                        paramValueDetail = paramValueDetail.replaceAll("<br/>", String.valueOf((char) 10));
                        paramData.setParamValueDetail(paramValueDetail);
                        row.add(paramData.getParamValueDetail());
                    } else {
                        if (paramData == null) {
                            if (showRawValue) {
                                row.add("");
                            }
                            if (showParamValue) {
                                row.add("");
                            }
                            if (showParamValueDetail) {
                                row.add("");
                            }
                            if ((timeType == 1 && showInsertTime) || (timeType == 2 && showSatelliteTime)) {
                                row.add("");
                            }
                            continue;
                        }

                        if (showRawValue) {
                            row.add(paramData.getRawValue());
                        }
                        if (showParamValue) {
                            /* 若值中有科学计数e */
                            Double paramValue = paramData.getParamValue();
                            BigDecimal bigDecimal = new BigDecimal(paramValue);
                            String paramValueStr = bigDecimal.setScale(4, BigDecimal.ROUND_HALF_DOWN).toString(); // 保留到4位小数点
                            /* 若值无小数，则去掉.0  */
                            if (paramValueStr.endsWith(".0000")) {
                                paramValueStr = paramValueStr.substring(0, paramValueStr.length() - 5);
                            }
                            row.add(paramValueStr);
                        }
                        if (showParamValueDetail) {
                            row.add(paramData.getParamValueDetail());
                        }
                        if ((timeType == 1 && showInsertTime) || (timeType == 2 && showSatelliteTime)) {
                            row.add(timeType == 1 ? DateUtil.format(paramData.getInsertTime(), "yyyy-MM-dd HH:mm:ss.SSS") : DateUtil.format(paramData.getSatelliteTime(), "yyyy-MM-dd HH:mm:ss.SSS"));
                        }
                    }
                }
                rows.add(row);
            });

            // 一次性写出内容，使用默认样式，强制输出标题
            bigWriter.write(rows, true);
            ++count;
        }

        /* 计算列宽，列宽度自适应 */
        SXSSFSheet sheet = (SXSSFSheet) bigWriter.getSheet();
        sheet.trackAllColumnsForAutoSizing();
        bigWriter.autoSizeColumnAll();
        for (int i = 0; i < headerRow.size(); i++) {
            // 解决自动设置列宽中文失效的问题
            int lastRowNum = sheet.getLastRowNum();// 标题
            int firstRowNum = sheet.getFirstRowNum();// 内容
            int headerRowWidth = sheet.getColumnWidth(firstRowNum);
            int contentRowWidth = sheet.getColumnWidth(lastRowNum);
            int width = Math.max(headerRowWidth, contentRowWidth) * 20 / 10;
            sheet.setColumnWidth(i, Math.min(width, 65280));
        }

        /* 数据自动换行 */
        StyleSet styleSet = bigWriter.getStyleSet();
        styleSet.setWrapText();
        sheet.untrackAllColumnsForAutoSizing();

        /* 输出Excel字节流到页面， response为HttpServletResponse对象 */
        response.setContentType("application/vnd.ms-excel;charset=UTF-8");
//        response.setHeader("Content-Disposition", "attachment;filename=" + fileName);
//        response.setHeader("File-Name", fileName);
        response.setHeader("Content-Disposition", "attachment;filename=" +  URLEncoder.encode(fileName, "UTF-8"));
        response.setHeader("File-Name",  URLEncoder.encode(fileName, "UTF-8"));
        response.setHeader("Access-Control-Expose-Headers", "Content-Disposition,File-Name");
        tempFile.deleteOnExit();
        ServletOutputStream out = response.getOutputStream();
        bigWriter.flush(out, true);
        bigWriter.close();
        // 关闭输出Servlet流
        IoUtil.close(out);
    }

    /**
     * 获得历史遥测遥测参数数据(为Echarts显示特殊优化，遥测参数曲线页面专用)
     *
     * @param queryCondition 查询条件
     */
    @RequestMapping("/queryForEcharts")
    public CommonResponse<?> queryForEcharts(@Valid @RequestBody QueryCondition queryCondition) {
        /* 参数校验 */
        Long[] paramIds = queryCondition.getParamIds();
        LocalDateTime[] searchTimeRange = queryCondition.getSearchTimeRange();
        if (ArrayUtil.isEmpty(paramIds)) {
            return CommonResponse.validateError("传入参数id数组paramIds为空！");
        }
        if (ArrayUtil.isEmpty(searchTimeRange)) {
            return CommonResponse.validateError("传入查询时间范围searchTimeRange为空！");
        }

        /* 历史数据查询 */
        Long satelliteId = queryCondition.getSatelliteId();
        Integer paramType = queryCondition.getParamType();
        Integer timeType = queryCondition.getTimeType();
        List<BParamData> paramDatas = this.paramDataService.combineQuery(satelliteId, paramIds, timeType, paramType, searchTimeRange[0], searchTimeRange[1]);

        /* 根据星时与参数名去重 */
        List<BParamData> distinctParamDatas = new ArrayList<>();
        paramDatas.stream()
                .filter(distinctByKey(o -> o.getParamId() + "_" + o.getSatelliteTime()))
                .forEach(distinctParamDatas::add);

        /* 处理为前端Table显示专用格式
         *  {
         *      paramId1: [[satelliteTime1,paramValue1,paramValueDetail1],[satelliteTime2,paramValue2,paramValueDetail2],....]
         *      paramId2: [[satelliteTime1,paramValue1,paramValueDetail1],[satelliteTime2,paramValue2,paramValueDetail2],....]
         *  }
         *  */
        Map<String, List<Object[]>> paramIdDataMap = new HashMap<>();
        distinctParamDatas.forEach(paramData -> {
            String paramId = paramData.getParamId().toString();
            paramIdDataMap.computeIfAbsent(paramId, k -> new ArrayList<>());
            paramIdDataMap.get(paramId).add(new Object[]{paramData.getSatelliteTime(), paramData.getParamValue(), paramData.getParamValueDetail()});
        });

        return CommonResponse.success(paramIdDataMap);
    }

    /**
     * 对象去重断言
     */
    private static <T> Predicate<T> distinctByKey(Function<? super T, ?> keyExtractor) {
        Map<Object, Boolean> seen = new ConcurrentHashMap<>();
        //putIfAbsent方法添加键值对，如果map集合中没有该key对应的值，则直接添加，并返回null，如果已经存在对应的值，则依旧为原来的值。
        //如果返回null表示添加数据成功(不重复)，不重复(null==null :TRUE)
        return t -> seen.putIfAbsent(keyExtractor.apply(t), Boolean.TRUE) == null;
    }

    @RequestMapping("/migrateParamData")
    public CommonResponse<?> migrateParamData(Long satelliteId, Long planId) {
        final int batchSize = 100000;

        BSatellite satellite = this.satelliteService.getById(satelliteId);
        String satelliteCnName = satellite.getCnName();

        /* 查询出对应圈次遥测参数 */
        LambdaQueryWrapper<BParamData> pgQueryWrapper = Wrappers.lambdaQuery(BParamData.class);
        pgQueryWrapper.eq(BParamData::getSatelliteId, satelliteId).eq(BParamData::getTaskId, planId);

        /* 获取卫星待迁移数据数 */
        int totalMigrateNum = this.paramDataService.count(pgQueryWrapper);
        int totalMigrateCount = (int) Math.ceil(totalMigrateNum * 1.0 / batchSize);

        if (totalMigrateCount == 0) {
            return CommonResponse.error(String.format("卫星[%s]在圈次[%s]中不存在待迁移数据..", satelliteCnName, planId));
        }

        log.info("检测到卫星[{}]在圈次[{}]中存在[{}]条待迁移数据...", satelliteCnName, planId, totalMigrateNum);
        for (int count = 0; count < totalMigrateCount; count++) {
            /* 每次查询batchSize条数据 */
            int offset = count * batchSize;
            log.info("正在迁移卫星[{}]中[{} ~ {}]条，总数{},迁移数据...", satelliteCnName, offset, offset + batchSize, totalMigrateNum);
            pgQueryWrapper.last(String.format(" limit %s offset %s", batchSize, offset));
            List<BParamData> paramDataListToMigrate = this.paramDataService.list(pgQueryWrapper);

            /* 将查询出的数据转成JSON放入Redis，等待同步服务同步 */
            List<String> paramDataJsonListToMigrate = new ArrayList<>();
            paramDataListToMigrate.forEach(paramDataJsonToMigrate -> paramDataJsonListToMigrate.add(JacksonUtil.toJsonString(paramDataJsonToMigrate)));
            redisService.lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PARAMDATA, paramDataJsonListToMigrate.toArray());
        }

        /* 数据迁移完毕，删除pg中原始数据 */
        this.paramDataService.lambdaUpdate()
                .eq(BParamData::getSatelliteId, satelliteId)
                .eq(BParamData::getTaskId, planId)
                .remove();
        return CommonResponse.success();
    }

    /**
     * 解析协议类型自定义包
     *
     * @param satelliteId 卫星id
     * @param packageName 自定义包名称
     * @param packageData 自定义包数据（Hex）
     * @param planId      圈次id
     */
    @RequestMapping("/handleCustomizedPackage")
    public void handleCustomizedPackage(Long satelliteId, String packageName, String packageData, Long planId) {
        BSatellite satellite = this.satelliteService.getById(satelliteId);

        /* 查询自定义包 */
        BCustomizedPackage customizedPackage = this.customizedPackageService.lambdaQuery()
                .eq(BCustomizedPackage::getSatelliteId, satelliteId)
                .eq(BCustomizedPackage::getPkgDesc, packageName)
                .one();

        /* 校验自定义包timeConfig字段 */
        if (ObjectUtil.isNull(customizedPackage.getTimeConfigObj())) {
            throw new RuntimeException("自定义包timeConfig字段为空或格式错误！");
        }

        /* 根据自定义包查询包内自定义参 */
        List<BCustomizedParam> customizedParams = this.customizedParamService.lambdaQuery()
                .eq(BCustomizedParam::getCustomizedPackageId, customizedPackage.getId())
                .eq(BCustomizedParam::getHandleType, CustomizedParamHandleTypeEnum.PROTOCOL)
                .orderByAsc(BCustomizedParam::getParaCode)
                .list();

        /* 解析自定义包 */
        LocalDateTime now = LocalDateTime.now();

        List<BParamData> paramDatas = new ArrayList<>();
        customizedParams.forEach(customizedParam -> {
            BCustomizedPackage.TimeConfig timeConfigObj = customizedPackage.getTimeConfigObj();
            try {
                String second = ProtocolParam.extractRawValue(packageData, NumberSystemEnum.HEX, timeConfigObj.getSecondLen(), timeConfigObj.getSecondOffset(), timeConfigObj.getSecondMask());
                String millisecond = ProtocolParam.extractRawValue(packageData, NumberSystemEnum.HEX, timeConfigObj.getMillisecondLen(), timeConfigObj.getMillisecondOffset(), timeConfigObj.getMillisecondMask());
                /* 获取当前星时 */
                LocalDateTime satelliteTime = timeConfigObj.getBaseTime()
                        .plusSeconds(Long.parseLong(second, 16))
                        .plusNanos(Long.parseLong(millisecond, 16) * 1000000);

                /* 生成遥测参数数据配置 */
                TelemetryParseConfig telemetryParseConfig = new TelemetryParseConfig(planId, now, false, false, true, false);
                ProtocolParam.ParamDataConfig paramDataConfig = new ProtocolParam.ParamDataConfig(
                        false, satelliteTime, telemetryParseConfig,
                        ObjectUtil.isNull(customizedParam.getUserId()) ? SaveDataSource.TD_ENGINE : SaveDataSource.POSTGRE_SQL
                );

                /* 解析协议类型自定义参数 */
                ProtocolParam protocolParam = ProtocolParam.make(satellite, customizedParam, packageData, NumberSystemEnum.HEX, paramDataConfig);
                BParamData paramData = protocolParam.unpack();
                paramDatas.add(paramData);

                /* 缓存数据 */
                CacheUtil.cacheParamData(satelliteId, customizedParam.getId(), paramData);

            } catch (Exception e) {
                e.printStackTrace();
            }
        });

        BParamData firstParamData = paramDatas.get(0);
        BPackageData pkgData = new BPackageData();
        pkgData.setDelayFlag(firstParamData.getDelayFlag());
        pkgData.setPackageId(customizedPackage.getId());
        pkgData.setBPackage(BPackage.convertBCustomizedPackage(customizedPackage));
        pkgData.setSatelliteId(firstParamData.getSatelliteId());
        pkgData.setTaskId(null);
        pkgData.setInsertTime(firstParamData.getInsertTime());
        pkgData.setValidFlag(Boolean.TRUE);
        pkgData.setParamDataList(paramDatas);

        /* 发送数据到MQ */
        HealthCheckMessageBO healthCheckMessage = new HealthCheckMessageBO();
        healthCheckMessage.setSatelliteId(satelliteId);
        healthCheckMessage.setPackageDataList(Collections.singletonList(pkgData));
        healthCheckMessage.setSatelliteTime(firstParamData.getSatelliteTime());
        healthCheckMessage.setFrameInsertTime(now);
        ServiceUtil.serviceUtil.rocketMQService.syncSendOrderly(RocketMQGlobalConstant.TOPIC_PARAM_DATA_HEALTH_MSG.concat(satelliteId.toString()), healthCheckMessage);
    }

    /**
     * 遥测参数查询条件类
     */
    @Data
    public static class QueryCondition {
        /**
         * 卫星ID
         */
        @NotNull(message = "卫星ID必填")
        private Long satelliteId;

        /**
         * 参数ID数组
         */
        private Long[] paramIds;

        /**
         * 参数类型 1-全部类型 2-实时遥测参数 3-延时遥测参数
         */
        @NotNull(message = "参数类型必填")
        private Integer paramType;

        /**
         * 查询时间类型 1-星上时间 2-插入时间
         */
        @NotNull(message = "查询时间类型必填")
        private Integer timeType;

        /**
         * 查询时间范围
         */
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
        private LocalDateTime[] searchTimeRange;

        /**
         * 是否关联指令查询（queryForTable接口用）
         */
        private Boolean showInstructionInfo;

        /**
         * 是否显示源码值（exportToExcel接口用）
         */
        private Boolean showRawValue;

        /**
         * 是否显示工程值（不带单位）（exportToExcel接口用）
         */
        private Boolean showParamValue;

        /**
         * 是否显示工程值（带单位）（exportToExcel接口用）
         */
        private Boolean showParamValueDetail;

        /**
         * 是否显示插入时间（exportToExcel接口用）
         */
        private Boolean showInsertTime;

        /**
         * 是否显示星上时间（exportToExcel接口用）
         */
        private Boolean showSatelliteTime;

        /**
         * 是否显示精确的星上时间（星时根据毫秒值聚合）
         */
        private Boolean accurateSatelliteTime = false;
    }

}