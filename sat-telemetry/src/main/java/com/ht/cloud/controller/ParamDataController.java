package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.io.IoUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.ZipUtil;
import cn.hutool.poi.excel.BigExcelWriter;
import cn.hutool.poi.excel.ExcelUtil;
import cn.hutool.poi.excel.StyleSet;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.InstructionFeignService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletResponse;
import java.io.File;
import java.io.UnsupportedEncodingException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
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
        paramDataQueryWrapper.select("param_id", "max(insert_time) insert_time");
        paramDataQueryWrapper.eq("satellite_id", satelliteId);
        paramDataQueryWrapper.eq("delay_flag", false);
        paramDataQueryWrapper.in("param_id", paramIds);
        paramDataQueryWrapper.groupBy("param_id");
        List<BParamData> newestParamDataList = this.paramDataService.list(paramDataQueryWrapper);

        /* 上一步得到的只有最新数据的paramId与insertTime（受到pg语法限制） */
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
        LambdaQueryWrapper<BParamData> lambdaQuery = Wrappers.lambdaQuery();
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
        List<BParamData> paramDataList = paramDataService.list(lambdaQuery);

        /* 根据星时与参数名去重 */
        paramDataList = paramDataList.stream().collect(
                Collectors.collectingAndThen(
                        Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(o -> o.getParamId() + "_" + o.getSatelliteTime()))), ArrayList::new)
        );

        /* 指令根据星时分组 */
        Map<String, Object> result = new LinkedHashMap<>();
        paramDataList.stream().collect(Collectors.groupingBy(item -> {
                    LocalDateTime satelliteTime = item.getSatelliteTime();
                    return DateUtil.formatByDefault(satelliteTime);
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
    public Object queryForTable(@RequestParam("satelliteId") Long satelliteId
            , @RequestParam("paramType") Integer paramType
            , @RequestParam("paramIds") Long[] paramIds
            , @RequestParam("timeType") Integer timeType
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
        List<Map<String, Object>> result = new ArrayList<>();
        LambdaQueryWrapper<BParamData> lambdaQuery = Wrappers.lambdaQuery();
        lambdaQuery.select(BParamData::getRawValue, BParamData::getParamValueDetail, BParamData::getErrorFlag
                        , BParamData::getSatelliteTime, BParamData::getInsertTime, BParamData::getParamId, BParamData::getSatelliteId)
                .eq(BParamData::getSatelliteId, satelliteId)
                .in(BParamData::getParamId, paramIds)
                .eq(paramType != 1, BParamData::getDelayFlag, paramType == 3)
                .orderByAsc(BParamData::getSatelliteTime);

        if (timeType == 1) {
            lambdaQuery.between(BParamData::getSatelliteTime, searchTimeRange[0], searchTimeRange[1]);
            List<BParamData> paramDataList = paramDataService.list(lambdaQuery);

            /* 根据星时与参数名去重 */
            paramDataList = paramDataList.stream().collect(
                    Collectors.collectingAndThen(
                            Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(o -> o.getParamId() + "_" + o.getSatelliteTime())))
                            , ArrayList::new
                    )
            );

            /* 获取指令日志信息 */
            if (isShowInstructionInfo && CollectionUtil.isNotEmpty(paramDataList)) {
                LocalDateTime insLogStartTime = paramDataList.get(0).getInsertTime();
                LocalDateTime insLogEndTime = paramDataList.get(paramDataList.size() - 1).getInsertTime();
                List<STelemetryPlanInstructionLog> instructionLogs = instructionFeignService.queryInstructionLogs(satelliteId, insLogStartTime, insLogEndTime).getInfo();

                /* 将指令日志封装为BParamData对象 */
                /* 根据星上时间分组 */
                Map<String, List<STelemetryPlanInstructionLog>> satelliteTimeInstructionsMap = new LinkedHashMap<>();
                instructionLogs.stream().collect(Collectors.groupingBy(item -> DateUtil.formatByDefault(item.getSatelliteTime())))
                        .entrySet().stream().sorted(Map.Entry.comparingByKey())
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
                    paramDataList.add(bParamData);
                }
            }

            /* 指令根据星时分组 */
            Map<String, List<BParamData>> satTimeBParamDataListMap = new LinkedHashMap<>();
            paramDataList.stream().collect(Collectors.groupingBy(item -> DateUtil.formatByDefault(item.getSatelliteTime())))
                    .entrySet().stream().sorted(Map.Entry.comparingByKey())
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
            lambdaQuery.between(BParamData::getInsertTime, searchTimeRange[0], searchTimeRange[1]);
            List<BParamData> paramDataList = paramDataService.list(lambdaQuery);

            /* 根据星时与参数名去重 */
            paramDataList = paramDataList.stream().collect(
                    Collectors.collectingAndThen(
                            Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(o -> o.getParamId() + "_" + o.getInsertTime()))), ArrayList::new)
            );

            /* 获取指令日志信息 */
            if (isShowInstructionInfo && CollectionUtil.isNotEmpty(paramDataList)) {
                LocalDateTime insLogStartTime = paramDataList.get(0).getInsertTime();
                LocalDateTime insLogEndTime = paramDataList.get(paramDataList.size() - 1).getInsertTime();
                List<STelemetryPlanInstructionLog> instructionLogs = instructionFeignService.queryInstructionLogs(satelliteId, insLogStartTime, insLogEndTime).getInfo();

                /* 将指令日志封装为BParamData对象 */
                /* 根据插入时间分组 */
                Map<String, List<STelemetryPlanInstructionLog>> insertTimeInstructionsMap = new LinkedHashMap<>();
                instructionLogs.stream().collect(Collectors.groupingBy(item -> DateUtil.formatByDefault(item.getInsertTime())))
                        .entrySet().stream().sorted(Map.Entry.comparingByKey())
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
                    paramDataList.add(bParamData);
                }
            }

            /* 指令根据插入时间分组 */
            Map<String, List<BParamData>> insertTimeBParamDataListMap = new LinkedHashMap<>();
            paramDataList.stream().collect(Collectors.groupingBy(item -> DateUtil.formatByDefault(item.getInsertTime())))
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

        return CommonResponse.success(ZipUtil.gzip(JacksonUtil.toJsonString(result), StandardCharsets.UTF_8.displayName()));
    }

    /**
     * 导出参数数据到Excel
     *
     * @param paramIds              参数id数组
     * @param paramType             参数类型 1-全部类型 2-实时遥测参数 3-延时遥测参数
     * @param timeType              查询时间类型 1-星上时间 2-插入时间
     * @param searchTimeRange       查询时间范围
     * @param isShowInstructionInfo 是否显示遥测指令
     */
    @RequestMapping("/exportToExcel")
    public void exportToExcel(HttpServletResponse response
            , @RequestParam("satelliteId") Long satelliteId
            , @RequestParam("paramType") Integer paramType
            , @RequestParam("paramIds") Long[] paramIds
            , @RequestParam("timeType") Integer timeType
            , @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime[] searchTimeRange
            , @RequestParam("isShowInstructionInfo") Boolean isShowInstructionInfo)
            throws Exception {
        /* 参数校验 */
        if (ArrayUtil.isEmpty(paramIds) || ArrayUtil.isEmpty(searchTimeRange)) {
            return;
        }

        /* 每半月查询一次数据，防止一次处理数据过多 */
        int dayInterval = 30;
        int paramSize = paramIds.length;
        if (paramSize >= 5 && paramSize < 10) {
            dayInterval = 20;
        } else if (paramSize >= 10 && paramSize < 15) {
            dayInterval = 15;
        } else if (paramSize >= 15 && paramSize < 25) {
            dayInterval = 10;
        } else if (paramSize >= 25) {
            dayInterval = 7;
        }
        List<LocalDateTime[]> searchTimeSplits = DateUtil.splitByDay(searchTimeRange[0], searchTimeRange[1], dayInterval);

        /* 设定一些初始值 */
        Map<Long, BParam> idBParamMap = this.paramService.lambdaQuery().eq(BParam::getSatelliteId, satelliteId)
                .list().stream().collect(Collectors.toMap(BParam::getId, e -> e));
        List<Long> paramIdList = new ArrayList<>(Arrays.asList(paramIds));
        Map<Integer, String> paramTypeDescMap = new HashMap<Integer, String>() {{
            put(1, "");
            put(2, "(实时)");
            put(3, "(延时)");
        }};
        List<String> headerRow = new ArrayList<>();
        headerRow.add("序号");
        headerRow.add(timeType == 1 ? "星上时间" : "插入时间");
        for (Long paraId : paramIds) {
            BParam param = idBParamMap.get(paraId);
            headerRow.add(String.format("%s_%s(源码值)", param.getParaCode(), param.getParaName()));
            headerRow.add(String.format("%s_%s(工程值)", param.getParaCode(), param.getParaName()));
            headerRow.add(String.format("%s_%s(工程值详情)", param.getParaCode(), param.getParaName()));
            headerRow.add(String.format("%s_%s", param.getParaCode(), timeType == 1 ? "插入时间" : "星上时间"));
        }
        if (isShowInstructionInfo) {
            headerRow.add("指令发送日志");
            paramIdList.add(-1L); // 指令发送日志的Id为-1
        }

        /* 设置Excel输出配置 */
        String sysTempDir = System.getProperty("java.io.tmpdir") + File.separator;
        String tempFilePath = sysTempDir + IdUtil.fastSimpleUUID() + ".xlsx";
        // 通过工具类创建writer，默认创建xls格式
        File tempFile = new File(tempFilePath);// 创建这个file只是为了创建BigExcelWriter
        BigExcelWriter bigWriter = ExcelUtil.getBigWriter(tempFile);
        // 设置输出文件文件名
        String fileName = String.format("遥测参数数据%s_%s-%s.xlsx", paramTypeDescMap.get(paramType)
                , DateUtil.format(searchTimeRange[0], "yyyyMMddHHmmss")
                , DateUtil.format(searchTimeRange[1], "yyyyMMddHHmmss"));
        // 将中文字符转码，否则在response中会变成????
        try {
            fileName = new String(fileName.getBytes(StandardCharsets.UTF_8), "ISO8859-1");
        } catch (UnsupportedEncodingException e) {
            e.printStackTrace();
        }

        AtomicInteger excelDataIndex = new AtomicInteger(1);
        int count = 0;
        for (LocalDateTime[] searchTimes : searchTimeSplits) {
            log.info("正在处理{}到{}之间的数据", searchTimes[0], searchTimes[1]);
            /* 历史数据查询 */
            List<Map<String, Object>> result = new ArrayList<>();
            LambdaQueryWrapper<BParamData> lambdaQuery = Wrappers.lambdaQuery();
            lambdaQuery.select(BParamData::getRawValue, BParamData::getParamValue
                            , BParamData::getParamValueDetail, BParamData::getErrorFlag, BParamData::getSatelliteTime
                            , BParamData::getInsertTime, BParamData::getParamId, BParamData::getSatelliteId)
                    .eq(BParamData::getSatelliteId, satelliteId)
                    .in(BParamData::getParamId, paramIds)
                    .eq(paramType != 1, BParamData::getDelayFlag, paramType == 3)
                    .orderByAsc(BParamData::getSatelliteTime);

            if (timeType == 1) {
                lambdaQuery.between(BParamData::getSatelliteTime, searchTimes[0], searchTimes[1]);
                List<BParamData> paramDataList = paramDataService.list(lambdaQuery);

                /* 根据星时与参数名去重 */
                paramDataList = paramDataList.stream().collect(
                        Collectors.collectingAndThen(
                                Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(o -> o.getParamId() + "_" + o.getSatelliteTime()))), ArrayList::new)
                );

                /* 获取指令日志信息 */
                if (isShowInstructionInfo && CollectionUtil.isNotEmpty(paramDataList)) {
                    LocalDateTime insLogStartTime = paramDataList.get(0).getInsertTime();
                    LocalDateTime insLogEndTime = paramDataList.get(paramDataList.size() - 1).getInsertTime();
                    List<STelemetryPlanInstructionLog> instructionLogs = instructionFeignService.queryInstructionLogs(satelliteId, insLogStartTime, insLogEndTime).getInfo();

                    /* 将指令日志封装为BParamData对象 */
                    /* 根据星上时间分组 */
                    Map<String, List<STelemetryPlanInstructionLog>> satelliteTimeInstructionsMap = new LinkedHashMap<>();
                    instructionLogs.stream().collect(Collectors.groupingBy(item -> DateUtil.formatByDefault(item.getSatelliteTime())))
                            .entrySet().stream().sorted(Map.Entry.comparingByKey())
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
                        paramDataList.add(bParamData);
                    }
                }

                /* 指令根据星时分组 */
                Map<String, List<BParamData>> satTimeBParamDataListMap = new LinkedHashMap<>();
                paramDataList.stream().collect(Collectors.groupingBy(item -> DateUtil.formatByDefault(item.getSatelliteTime())))
                        .entrySet().stream().sorted(Map.Entry.comparingByKey())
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
                lambdaQuery.between(BParamData::getInsertTime, searchTimes[0], searchTimes[1]);
                List<BParamData> paramDataList = paramDataService.list(lambdaQuery);

                /* 根据星时与参数名去重 */
                paramDataList = paramDataList.stream().collect(
                        Collectors.collectingAndThen(
                                Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(o -> o.getParamId() + "_" + o.getInsertTime()))), ArrayList::new)
                );

                /* 获取指令日志信息 */
                if (isShowInstructionInfo && CollectionUtil.isNotEmpty(paramDataList)) {
                    LocalDateTime insLogStartTime = paramDataList.get(0).getInsertTime();
                    LocalDateTime insLogEndTime = paramDataList.get(paramDataList.size() - 1).getInsertTime();
                    List<STelemetryPlanInstructionLog> instructionLogs = instructionFeignService.queryInstructionLogs(satelliteId, insLogStartTime, insLogEndTime).getInfo();

                    /* 将指令日志封装为BParamData对象 */
                    /* 根据插入时间分组 */
                    Map<String, List<STelemetryPlanInstructionLog>> insertTimeInstructionsMap = new LinkedHashMap<>();
                    instructionLogs.stream().collect(Collectors.groupingBy(item -> DateUtil.formatByDefault(item.getInsertTime())))
                            .entrySet().stream().sorted(Map.Entry.comparingByKey())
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
                        paramDataList.add(bParamData);
                    }
                }

                /* 指令根据插入时间分组 */
                Map<String, List<BParamData>> insertTimeBParamDataListMap = new LinkedHashMap<>();
                paramDataList.stream().collect(Collectors.groupingBy(item -> DateUtil.formatByDefault(item.getInsertTime())))
                        .entrySet().stream().sorted(Map.Entry.comparingByKey())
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
                            row.add("");
                            row.add("");
                            row.add("");
                            row.add("");
                            continue;
                        }
                        row.add(paramData.getRawValue());
                        /* 若值中有科学计数e */
                        Double paramValue = paramData.getParamValue();
                        BigDecimal bigDecimal = new BigDecimal(paramValue);
                        String paramValueStr = bigDecimal.setScale(4, BigDecimal.ROUND_HALF_DOWN).toString(); // 保留到4位小数点

                        /* 若值无小数，则去掉.0  */
                        if (paramValueStr.endsWith(".0000")) {
                            paramValueStr = paramValueStr.substring(0, paramValueStr.length() - 5);
                        }
                        row.add(paramValueStr);
                        row.add(paramData.getParamValueDetail());
                        row.add(timeType == 1 ? DateUtil.formatByDefault(paramData.getInsertTime()) : DateUtil.formatByDefault(paramData.getSatelliteTime()));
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
        response.setHeader("Content-Disposition", "attachment;filename=" + fileName);
        response.setHeader("File-Name", fileName);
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
        LambdaQueryWrapper<BParamData> lambdaQuery = Wrappers.lambdaQuery();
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
        List<BParamData> paramDataList = paramDataService.list(lambdaQuery);

        /* 根据星时与参数名去重 */
        paramDataList = paramDataList.stream().collect(
                Collectors.collectingAndThen(
                        Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(o -> o.getParamId() + "_" + o.getSatelliteTime()))), ArrayList::new)
        );

        /* 指令根据星时分组 */
        Map<String, List<BParamData>> satTimeBParamDataListMap = new LinkedHashMap<>();
        paramDataList.stream().collect(Collectors.groupingBy(item -> {
                    LocalDateTime satelliteTime = item.getSatelliteTime();
                    return DateUtil.formatByDefault(satelliteTime);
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