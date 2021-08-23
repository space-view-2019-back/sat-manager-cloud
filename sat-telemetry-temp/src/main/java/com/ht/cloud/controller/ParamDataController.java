package com.ht.cloud.controller;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.InstructionFeignService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ZipUtil;
import lombok.extern.slf4j.Slf4j;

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
    IBParamDataService paramDataService;

    @Autowired
    IBParamService paramService;

    @Autowired
    InstructionFeignService instructionFeignService;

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
        paramDataQueryWrapper.select("param_id", "max(satellite_time) satellite_time");
        paramDataQueryWrapper.eq("satellite_id", satelliteId);
        paramDataQueryWrapper.eq("delay_flag", false);
        paramDataQueryWrapper.in("param_id", paramIds);
        paramDataQueryWrapper.groupBy("param_id");
        List<BParamData> newestParamDataList = this.paramDataService.exueteQuery(paramDataQueryWrapper);

        /* 上一步得到的只有最新数据的paramId与insertTime（受到pg语法限制） */
        List<BParamData> paramDataList = new ArrayList<>();
        newestParamDataList.forEach(newestParamData -> {
            BParamData paramData =  this.paramDataService.exueteQuery(this.paramDataService.lambdaQuery()
                .eq(BParamData::getParamId, newestParamData.getParamId())
                .eq(BParamData::getSatelliteTime, newestParamData.getSatelliteTime()))
                    .get(0);
//            Long paramId = paramData.getParamId();
//            paramData.setParam(idBParamMap.get(paramId));
            paramDataList.add(paramData);
        });

        /* 生成最终返回给页面的格式 */
        Map<String, BParamData> paramCodeBParamDataMap = new HashMap<>();
        paramDataList.forEach(data -> {
            String paramCode = idParamCodeMap.get(data.getParamId());
            paramCodeBParamDataMap.put(paramCode, data);
        });

        return CommonResponse.success(paramCodeBParamDataMap);
    }

    /**
     * 获得历史遥测遥测参数数据(按照星时分组)
     *
     * @param paramIds        参数id数组
     * @param paraCodes       参数代号数组
     * @param paramType       错误标记 not null：查询所有不为null标记的数据
     * @param timeType        查询时间类型 1-星上时间 2-插入时间
     * @param searchTimeRange 查询时间范围
     */
    @RequestMapping("/query")
    public CommonResponse<? extends Object> query(@RequestParam("satelliteId") Long satelliteId
            , @RequestParam(value = "paramIds", required = false) Long[] paramIds
            , @RequestParam(value = "paraCodes", required = false) String[] paraCodes
            , @RequestParam(value = "errorFlag", required = false) Integer errorFlag
            , @RequestParam("paramType") Integer paramType, @RequestParam("timeType") Integer timeType
            , @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime[] searchTimeRange) {
        /* 参数校验 */
        if (ArrayUtil.isEmpty(paramIds) && ArrayUtil.isEmpty(paraCodes)) {
            return CommonResponse.validateError("传入参数数组paramIds 和 paraCodes 不能同时为空！");
        }
        if (ArrayUtil.isEmpty(searchTimeRange)) {
            return CommonResponse.validateError("传入查询时间范围searchTimeRange为空！");
        }

        if (ArrayUtil.isNotEmpty(paraCodes)) {
            paramIds = paramService.lambdaQuery().eq(BParam::getSatelliteId, satelliteId)
                    .in(BParam::getParaCode, paraCodes).list().stream().map(BParam::getId).toArray(Long[]::new);
            if (ArrayUtil.isEmpty(paramIds)) {
                return CommonResponse.validateError("传入参数数组 paraCodes 错误！");
            }
        }
        
        /* 历史数据查询 */
        LambdaQueryChainWrapper<BParamData> lambdaQuery = paramDataService.lambdaQuery();
        lambdaQuery.select(BParamData::getRawValue, BParamData::getParamValue, BParamData::getParamValueDetail
                , BParamData::getDelayFlag, BParamData::getErrorFlag, BParamData::getSatelliteTime, BParamData::getInsertTime,
                BParamData::getParamId, BParamData::getSatelliteId, BParamData::getTelemetryPlanId);
        lambdaQuery.eq(BParamData::getSatelliteId, satelliteId).in(BParamData::getParamId, paramIds);
        switch (timeType) {
            case 2:
                lambdaQuery.between(BParamData::getInsertTime, searchTimeRange[0], searchTimeRange[1]);
                break;
            case 1:
            default:
                lambdaQuery.between(BParamData::getSatelliteTime, searchTimeRange[0], searchTimeRange[1]);
        }
        switch (paramType) {
            case 2:
                lambdaQuery.eq(BParamData::getDelayFlag, false);
                break;
            case 3:
                lambdaQuery.eq(BParamData::getDelayFlag, true);
                break;
            case 1:
            default:
                // do nothing
        }
        lambdaQuery.isNotNull(null != errorFlag, BParamData::getErrorFlag);
        lambdaQuery.orderByAsc(BParamData::getSatelliteTime);
        List<BParamData> paramDataList = paramDataService.exueteQuery(lambdaQuery);

        /* 根据星时与参数名去重 */
        paramDataList = paramDataList.stream().collect(
                Collectors.collectingAndThen(
                        Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(o -> o.getParamId() + "_" + o.getSatelliteTime()))), ArrayList::new)
        );

        /* 指令根据星时分组 */
        Map<String, Object> result = new LinkedHashMap<>();
        paramDataList.stream().collect(Collectors.groupingBy(item -> {
            return DateUtil.formatByDefault(item.getSatelliteTime());
        })).entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEachOrdered(e -> result.put(e.getKey(), e.getValue()));

        return CommonResponse.success(ZipUtil.gzip(JacksonUtil.toJsonString(result), StandardCharsets.UTF_8.displayName()));
    }

    /**
     * 获得历史遥测遥测参数数据(为Table显示特殊优化，遥测参数查询页面专用)
     *
     * @param paramIds              参数id数组
     * @param paramType             参数类型 1-全部类型 2-实时遥测参数 3-延时遥测参数
     * @param timeType              查询时间类型 1-星上时间 2-插入时间
     * @param searchTimeRange       查询时间范围
     * @param isShowInstructionInfo 是否显示遥测指令
     */
    @RequestMapping("/queryForTable")
    public CommonResponse<? extends Object> queryForTable(
            @RequestParam("satelliteId") Long satelliteId, @RequestParam("paramIds") Long[] paramIds
            , @RequestParam("paramType") Integer paramType, @RequestParam("timeType") Integer timeType
            , @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime[] searchTimeRange
            , @RequestParam("isShowInstructionInfo") Boolean isShowInstructionInfo) {
        /* 参数校验 */
        if (ArrayUtil.isEmpty(paramIds)) {
            return CommonResponse.validateError("传入参数id数组paramIds为空！");
        }
        if (ArrayUtil.isEmpty(searchTimeRange)) {
            return CommonResponse.validateError("传入查询时间范围searchTimeRange为空！");
        }

        /* 历史数据查询 */
        LambdaQueryChainWrapper<BParamData> lambdaQuery = paramDataService.lambdaQuery();
        lambdaQuery.select(BParamData::getRawValue, BParamData::getParamValueDetail, BParamData::getErrorFlag
                , BParamData::getSatelliteTime, BParamData::getParamId, BParamData::getSatelliteId);
        lambdaQuery.eq(BParamData::getSatelliteId, satelliteId).in(BParamData::getParamId, paramIds);
        switch (timeType) {
            case 2:
                lambdaQuery.between(BParamData::getInsertTime, searchTimeRange[0], searchTimeRange[1]);
                break;
            case 1:
            default:
                lambdaQuery.between(BParamData::getSatelliteTime, searchTimeRange[0], searchTimeRange[1]);
        }
        switch (paramType) {
            case 2:
                lambdaQuery.eq(BParamData::getDelayFlag, false);
                break;
            case 3:
                lambdaQuery.eq(BParamData::getDelayFlag, true);
                break;
            case 1:
            default:
                // do nothing
        }
        lambdaQuery.orderByAsc(BParamData::getSatelliteTime);
        List<BParamData> paramDataList = paramDataService.exueteQuery(lambdaQuery);

        /* 根据星时与参数名去重 */
        paramDataList = paramDataList.stream().collect(
                Collectors.collectingAndThen(
                        Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(o -> o.getParamId() + "_" + o.getSatelliteTime()))), ArrayList::new)
        );

        /* 获取指令日志信息 */
        if (isShowInstructionInfo && CollectionUtil.isNotEmpty(paramDataList)) {
            LocalDateTime insLogStartTime = paramDataList.get(0).getSatelliteTime();
            LocalDateTime insLogEndTime = paramDataList.get(paramDataList.size() - 1).getSatelliteTime();
            List<STelemetryPlanInstructionLog> instructionLogs = instructionFeignService.queryInstructionLogs(satelliteId, insLogStartTime, insLogEndTime).getInfo();

            /* 将指令日志封装为BParamData对象 */
            // 根据星上时间分组，
            Map<String, List<STelemetryPlanInstructionLog>> satelliteTimeInstructionsMap = new LinkedHashMap<>();
            instructionLogs.stream().collect(Collectors.groupingBy(item -> {
                LocalDateTime satelliteTime = item.getSatelliteTime();
                return DateUtil.formatByDefault(satelliteTime);
            })).entrySet().stream().sorted(Map.Entry.comparingByKey())
                    .forEachOrdered(e -> satelliteTimeInstructionsMap.put(e.getKey(), e.getValue()));
            // 将分组后日志组装成paramValueDetail字段中内容
            for (Map.Entry<String, List<STelemetryPlanInstructionLog>> entry : satelliteTimeInstructionsMap.entrySet()) {
                List<STelemetryPlanInstructionLog> list = entry.getValue();
                BParamData bParamData = new BParamData();
                bParamData.setParamValueDetail("");
                list.forEach(log -> {
                    bParamData.setSatelliteId(satelliteId);
                    bParamData.setParamId(-1L);
                    bParamData.setRawValue(log.getInstructionId().toString());
                    bParamData.setParamValueDetail(bParamData.getParamValueDetail() + log.getInstruction().getDescription() + "," + log.getNewDesc() + "<br/>");
                    bParamData.setDelayFlag(false);
                    bParamData.setSatelliteTime(log.getSatelliteTime());
                });
                paramDataList.add(bParamData);
            }
        }

        /* 指令根据星时分组 */
        Map<String, List<BParamData>> satTimeBParamDataListMap = new LinkedHashMap<>();
        paramDataList.stream().collect(Collectors.groupingBy(item -> {
            return DateUtil.formatByDefault(item.getSatelliteTime());
        })).entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEachOrdered(e -> satTimeBParamDataListMap.put(e.getKey(), e.getValue()));

        /* 处理为前端Table显示专用格式
         *   [{
         *      satelliteTime:'2021-06-03 00:00:00',
         *      paramId1:BParamData1,
         *      paramId2:BParamData2,
         *      ...
         *  }]
         *  */
        List<Map<String, Object>> result = new ArrayList<>();
        satTimeBParamDataListMap.forEach((satelliteTime, paraDataList) -> {
            Map<String, Object> tempMap = new HashMap<>();
            tempMap.put("satelliteTime", satelliteTime);
            paraDataList.forEach(paraData -> {
                tempMap.put(paraData.getParamId().toString(), paraData);
            });
            result.add(tempMap);
        });

        return CommonResponse.success(ZipUtil.gzip(JacksonUtil.toJsonString(result), StandardCharsets.UTF_8.displayName()));
    }

    /**
     * 获得历史遥测遥测参数数据(为Echarts显示特殊优化，遥测参数曲线页面专用)
     *
     * @param paramIds        参数id数组
     * @param paramType       参数类型 1-全部类型 2-实时遥测参数 3-延时遥测参数
     * @param timeType        查询时间类型 1-星上时间 2-插入时间
     * @param searchTimeRange 查询时间范围
     */
    @RequestMapping("/queryForEcharts")
    public CommonResponse<? extends Object> queryForEcharts(
            @RequestParam("satelliteId") Long satelliteId, @RequestParam("paramIds") Long[] paramIds
            , @RequestParam("paramType") Integer paramType, @RequestParam("timeType") Integer timeType
            , @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime[] searchTimeRange) {
        /* 参数校验 */
        if (ArrayUtil.isEmpty(paramIds)) {
            return CommonResponse.validateError("传入参数id数组paramIds为空！");
        }
        if (ArrayUtil.isEmpty(searchTimeRange)) {
            return CommonResponse.validateError("传入查询时间范围searchTimeRange为空！");
        }

        /* 历史数据查询 */
        LambdaQueryChainWrapper<BParamData> lambdaQuery = paramDataService.lambdaQuery();
        lambdaQuery.select(BParamData::getRawValue, BParamData::getParamValue, BParamData::getParamValueDetail
                , BParamData::getDelayFlag, BParamData::getErrorFlag, BParamData::getSatelliteTime, BParamData::getInsertTime,
                BParamData::getParamId, BParamData::getSatelliteId, BParamData::getTelemetryPlanId);
        lambdaQuery.eq(BParamData::getSatelliteId, satelliteId).in(BParamData::getParamId, paramIds);
        switch (timeType) {
            case 2:
                lambdaQuery.between(BParamData::getInsertTime, searchTimeRange[0], searchTimeRange[1]);
                break;
            case 1:
            default:
                lambdaQuery.between(BParamData::getSatelliteTime, searchTimeRange[0], searchTimeRange[1]);
        }
        switch (paramType) {
            case 2:
                lambdaQuery.eq(BParamData::getDelayFlag, false);
                break;
            case 3:
                lambdaQuery.eq(BParamData::getDelayFlag, true);
                break;
            case 1:
            default:
                // do nothing
        }
        lambdaQuery.orderByAsc(BParamData::getSatelliteTime);
        List<BParamData> paramDataList = paramDataService.exueteQuery(lambdaQuery);

        /* 根据星时与参数名去重 */
        paramDataList = paramDataList.stream().collect(
                Collectors.collectingAndThen(
                        Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(o -> o.getParamId() + "_" + o.getSatelliteTime()))), ArrayList::new)
        );

        /* 指令根据星时分组 */
        Map<String, List<BParamData>> satTimeBParamDataListMap = new LinkedHashMap<>();
        paramDataList.stream().collect(Collectors.groupingBy(item -> {
            return DateUtil.formatByDefault(item.getSatelliteTime());
        })).entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEachOrdered(e -> satTimeBParamDataListMap.put(e.getKey(), e.getValue()));

        /* 处理为前端Table显示专用格式
         *  {
         *      paramId1: [[satelliteTime1,paramValue1,paramValueDetail1],[satelliteTime2,paramValue2,paramValueDetail2],....]
         *      paramId2: [[satelliteTime1,paramValue1,paramValueDetail1],[satelliteTime2,paramValue2,paramValueDetail2],....]
         *  }
         *  */
        Map<String, List<Object[]>> paramIdDataMap = new HashMap<>();
        satTimeBParamDataListMap.forEach((satelliteTime, paraDataList) -> {
            paraDataList.forEach(paraData -> {
                String paramId = paraData.getParamId().toString();
                paramIdDataMap.computeIfAbsent(paramId, k -> new ArrayList<>());
                paramIdDataMap.get(paramId).add(new Object[]{paraData.getSatelliteTime(), paraData.getParamValue(), paraData.getParamValueDetail()});
            });
        });

        return CommonResponse.success(ZipUtil.gzip(JacksonUtil.toJsonString(paramIdDataMap), StandardCharsets.UTF_8.displayName()));
    }
}