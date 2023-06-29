package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.github.liaochong.myexcel.core.DefaultStreamExcelBuilder;
import com.github.liaochong.myexcel.core.FreezePane;
import com.github.liaochong.myexcel.core.templatehandler.FreemarkerTemplateHandler;
import com.github.liaochong.myexcel.utils.AttachmentExportUtil;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.HealthCheckMessageBO;
import com.ht.cloud.bo.param.ProtocolParam;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.dto.ParamReportQueryDTO;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.*;
import com.ht.cloud.service.*;
import com.ht.cloud.service.impl.CacheService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.vo.ParamReportVO;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Workbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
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
    private IBSatelliteService satelliteService;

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
     * 获得历史遥测遥测参数数据(按照星时分组)
     * 用于实时遥测页面曲线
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
        DelayFlagEnum paramType = queryCondition.getParamType();
        TimeTypeEnum timeType = queryCondition.getTimeType();
        List<BParamData> paramDatas = this.tdParamDataService.queryFromPackage(satelliteId, paramIds, timeType, paramType, searchTimeRange[0], searchTimeRange[1], 1);

        /* 指令根据星时分组 */
        Map<String, Object> result = new LinkedHashMap<>();
        paramDatas.stream()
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
    public CommonResponse<List<Map<String, Object>>> queryForTable(@RequestBody QueryCondition queryCondition) {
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
        DelayFlagEnum delayFlag = queryCondition.getParamType();
        TimeTypeEnum timeType = queryCondition.getTimeType();
        Boolean showInstructionInfo = queryCondition.getShowInstructionInfo();
        Boolean accurateSatelliteTime = queryCondition.getAccurateSatelliteTime();
        boolean isSatelliteTime = timeType.equals(TimeTypeEnum.SATELLITE_TIME);

        /* 遥测参数查询 */
        List<BParamData> paramDatas = tdParamDataService.queryFromPackage(
                satelliteId, paramIds,
                timeType, delayFlag,
                searchTimeRange[0], searchTimeRange[1],
                24);

        /* 查询指令发送日志 */
        if (showInstructionInfo) {
            // 查询对应时间段指令发送日志
            LocalDateTime insLogStartTime = paramDatas.get(0).getSatelliteTime().minusMinutes(1);
            LocalDateTime insLogEndTime = paramDatas.get(paramDatas.size() - 1).getSatelliteTime().plusMinutes(1);
            List<STelemetryPlanInstructionLog> instructionLogs = instructionFeignService.queryInstructionLogs(satelliteId, insLogStartTime, insLogEndTime).getInfo();

            // 根据查询时间类型决定groupingBy时的function
            Function<STelemetryPlanInstructionLog, String> insLogGroupingFun;
            if (isSatelliteTime) {
                insLogGroupingFun = accurateSatelliteTime ?
                        e -> DateUtil.formatAccurately(e.getSatelliteTime())
                        : e -> DateUtil.formatByDefault(e.getSatelliteTime());
            } else {
                insLogGroupingFun = e -> DateUtil.formatByDefault(e.getInsertTime());
            }

            // 指令发送日志根据时间分组
            Map<String, List<STelemetryPlanInstructionLog>> timeInsLogsMap = instructionLogs
                    .stream()
                    .collect(Collectors.groupingBy(
                            insLogGroupingFun,
                            TreeMap::new, // 创建 TreeMap 以保证 key 的排序
                            Collectors.collectingAndThen(
                                    Collectors.toList(),
                                    list -> {
                                        list.sort(Comparator.comparing(STelemetryPlanInstructionLog::getInsertTime));
                                        return list;
                                    }
                            )
                    ));

            // 将指令日志封装为BParamData对象
            for (Map.Entry<String, List<STelemetryPlanInstructionLog>> entry : timeInsLogsMap.entrySet()) {
                List<STelemetryPlanInstructionLog> insLogList = entry.getValue();
                BParamData bParamData = new BParamData();
                // 将分组后日志组装成paramValueDetail字段中内容
                StringBuilder paramValueDetail = new StringBuilder("");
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
                    paramValueDetail.append(planInstruction.getDescription()).append(",").append(insLog.getNewDesc()).append("<br/>");
                }
                bParamData.setParamValueDetail(paramValueDetail.toString());
                paramDatas.add(bParamData);
            }
        }

        /* 数据处理成指定格式发送给前端 */
        // 根据查询时间类型决定timeLabel
        final String timeLabel = isSatelliteTime ? "satelliteTime" : "insertTime";
        // 根据查询时间类型决定groupingBy时的function
        Function<BParamData, String> paramDataGroupingFun;
        if (isSatelliteTime) {
            paramDataGroupingFun = accurateSatelliteTime ?
                    e -> DateUtil.formatAccurately(e.getSatelliteTime())
                    : e -> DateUtil.formatByDefault(e.getSatelliteTime());
        } else {
            paramDataGroupingFun = e -> DateUtil.formatByDefault(e.getInsertTime());
        }
        // 根据星时分组、排序
        Map<String, List<BParamData>> timeBParamDataListMap = paramDatas
                .parallelStream()
                .collect(Collectors.groupingBy(paramDataGroupingFun, TreeMap::new, Collectors.toList()));

        /* 处理为前端Table显示专用格式
         *   [{
         *      satelliteTime/insertTime:'2021-06-03 00:00:00',
         *      paramId1:BParamData1,
         *      paramId2:BParamData2,
         *      ...
         *  }]
         *  */
        final int INITIAL_CAPACITY = (paramIds.length + 2);
        Boolean showParamValue = queryCondition.getShowParamValue();
        List<Map<String, Object>> result = timeBParamDataListMap
                .entrySet()
                .parallelStream()
                .map(e -> {
                    Map<String, Object> tempMap = new HashMap<>(INITIAL_CAPACITY, 1);
                    tempMap.put(timeLabel, e.getKey());
                    e.getValue().forEach(paraData -> {
                        Long paramId = paraData.getParamId();
                        if (showParamValue == null || !showParamValue) {
                            /* 兼容exportToExcel接口调用情况 */
                            paraData.setParamValue(null);
                        }
                        paraData.setSatelliteId(null);
                        paraData.setDelayFlag(null);
                        paraData.setParamId(null);
                        paraData.setPackageId(null);
                        paraData.setTaskId(null);
                        paraData.setParaCode(null);
                        if (isSatelliteTime) {
                            paraData.setSatelliteTime(null);
                        } else {
                            paraData.setInsertTime(null);
                        }
                        tempMap.put(paramId.toString(), paraData);
                    });
                    return tempMap;
                })
                .collect(Collectors.toList());
        return CommonResponse.success(result);
    }

    /**
     * 获得历史遥测遥测参数数据(为Echarts显示特殊优化，遥测参数曲线页面专用)
     *
     * @param queryCondition 查询条件
     */
    @RequestMapping("/queryForEcharts")
    public CommonResponse<?> queryForEcharts(@RequestBody QueryCondition queryCondition) {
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
        List<BParamData> paramDatas = this.tdParamDataService.
                queryFromPackage(queryCondition.getSatelliteId(), paramIds,
                        queryCondition.getTimeType(), queryCondition.getParamType(),
                        searchTimeRange[0], searchTimeRange[1], 24);

        /* 处理为前端Table显示专用格式
         *  {
         *      paramId1: [[satelliteTime1,paramValue1,paramValueDetail1],[satelliteTime2,paramValue2,paramValueDetail2],....]
         *      paramId2: [[satelliteTime1,paramValue1,paramValueDetail1],[satelliteTime2,paramValue2,paramValueDetail2],....]
         *  }
         *  */
        Map<String, ConcurrentSkipListSet<Object[]>> paramIdDataMap = new ConcurrentHashMap<>();
        paramDatas.parallelStream()
                .forEach(paramData -> {
                    ConcurrentSkipListSet<Object[]> set = paramIdDataMap.computeIfAbsent(
                            paramData.getParamId().toString(),
                            k -> new ConcurrentSkipListSet<Object[]>(
                                    Comparator.comparing(a -> (LocalDateTime) a[0]))
                    );
                    set.add(new Object[]{paramData.getSatelliteTime(), paramData.getParamValue(), paramData.getParamValueDetail()});
                });
        return CommonResponse.success(paramIdDataMap);
    }

    /**
     * 导出参数数据到Excel
     *
     * @param queryCondition 查询条件
     */
    @RequestMapping("/exportToExcel")
    public void exportToExcel(@RequestBody QueryCondition queryCondition, HttpServletResponse response) throws Exception {
        /* 获取导出配置 */
        DelayFlagEnum paramType = queryCondition.getParamType();
        TimeTypeEnum timeType = queryCondition.getTimeType();
        Boolean showInstructionInfo = queryCondition.getShowInstructionInfo();
        Boolean showSatelliteTime = queryCondition.getShowSatelliteTime();
        Boolean showInsertTime = queryCondition.getShowInsertTime();
        Boolean showRawValue = queryCondition.getShowRawValue();
        Boolean showParamValue = queryCondition.getShowParamValue();
        Boolean showParamValueDetail = queryCondition.getShowParamValueDetail();

        /* 参数校验 */
        List<Long> paramIds = Arrays.asList(queryCondition.getParamIds());
        if (showInstructionInfo) {
            paramIds.add(-1L);
        }
        LocalDateTime[] searchTimeRange = queryCondition.getSearchTimeRange();
        if (CollectionUtil.isEmpty(paramIds) || ArrayUtil.isEmpty(searchTimeRange)) {
            return;
        }

        /* =========================Excel生成========================= */
        /* 初始化表头 */
        List<String> titles = new ArrayList<>();
        titles.add("序号");
        titles.add(timeType == TimeTypeEnum.SATELLITE_TIME ? "星上时间" : "插入时间");
        paramIds.forEach(paramId -> {
            BParam param = CacheService.getBParam(paramId);
            String paramLabel = param.getParaCode() + "_" + param.getParaName();
            if (showRawValue) {
                titles.add(paramLabel + "(源码值)");
            }
            if (showParamValue) {
                titles.add(paramLabel + "(工程值)");
            }
            if (showParamValueDetail) {
                titles.add(paramLabel + "(工程值详情)");
            }
            if ((timeType == TimeTypeEnum.SATELLITE_TIME && showInsertTime) || (timeType == TimeTypeEnum.INSERT_TIME && showSatelliteTime)) {
                titles.add(paramLabel + (timeType == TimeTypeEnum.SATELLITE_TIME ? "_插入时间" : "_星上时间"));
            }
        });
        if (showInstructionInfo) {
            titles.add("指令发送日志");
        }
        /* 初始化列宽 */
        List<Integer> widths = new ArrayList<>();
        titles.forEach(title -> {
            if ("序号".equals(title)) {
                widths.add(4);
            } else if ("星上时间".equals(title) || "插入时间".equals(title)) {
                widths.add(12);
            } else {
                widths.add((int) (Math.floor(title.length() * 0.8)));
            }
        });

        /* 构建输出流 */
        DefaultStreamExcelBuilder<Map> excelBuilder = DefaultStreamExcelBuilder
                .of(Map.class)
                .sheetName("历史遥测数据")
                .titles(titles)
                .fixedTitles() // 冻结标题
                .style("title->text-align:center")
                .widths(widths.stream().mapToInt(Integer::intValue).toArray())
                .freezePane(new FreezePane(1, 2)) // 冻结序号与时间列
                .templateHandler(FreemarkerTemplateHandler.class)
                .start();

        List<LocalDateTime[]> searchTimeSplits = DateUtil.splitByDay(searchTimeRange[0], searchTimeRange[1], 1);
        AtomicInteger rowCounter = new AtomicInteger(1);
        for (LocalDateTime[] handleTimeRange : searchTimeSplits) {
            // log.info("正在处理{}到{}之间的数据", handleTimeRange[0], handleTimeRange[1]);
            List<List<String>> data = new ArrayList<>();
            Map<String, Object> dataMap = new HashMap<String, Object>() {{
                put("data", data);
            }};

            /* 生成每行数据 */
            queryCondition.setSearchTimeRange(handleTimeRange);
            this.queryForTable(queryCondition)
                    .getInfo()
                    .forEach(item -> {
                        List<String> rowData = new ArrayList<>();
                        /* 生成序号 */
                        rowData.add(String.valueOf(rowCounter.getAndIncrement()));
                        /* 生成星上时间/插入时间 */
                        rowData.add(timeType == TimeTypeEnum.SATELLITE_TIME ? String.valueOf(item.get("satelliteTime")) : String.valueOf(item.get("insertTime")));
                        /* 生成参数信息 */
                        paramIds.forEach(paramId -> {
                            BParamData paramData = (BParamData) item.get(paramId.toString());
                            /* 指令日志 */
                            if (paramId == -1L) {
                                if (paramData == null) {
                                    rowData.add("");
                                    return;
                                }
                                String paramValueDetail = paramData.getParamValueDetail();
                                paramValueDetail = paramValueDetail.replaceAll("<br/>", String.valueOf((char) 10));
                                paramData.setParamValueDetail(paramValueDetail);
                                rowData.add(paramData.getParamValueDetail());
                                return;
                            }
                            /* 参数数据为空情况 */
                            if (paramData == null) {
                                if (showRawValue) {
                                    rowData.add("");
                                }
                                if (showParamValue) {
                                    rowData.add("");
                                }
                                if (showParamValueDetail) {
                                    rowData.add("");
                                }
                                if ((timeType == TimeTypeEnum.SATELLITE_TIME && showInsertTime)
                                        || (timeType == TimeTypeEnum.INSERT_TIME && showSatelliteTime)) {
                                    rowData.add("");
                                }
                                return;
                            }
                            /* 参数数据不为空 */
                            if (showRawValue) {
                                rowData.add("0x" + paramData.getRawValue());
                            }
                            if (showParamValue) {
                                /* 若值中有科学计数e */
                                Double paramValue = paramData.getParamValue();
                                BigDecimal bigDecimal = new BigDecimal(paramValue);
                                String paramValueStr = bigDecimal.setScale(4, RoundingMode.HALF_DOWN).toString(); // 保留到4位小数点
                                /* 若值无小数，则去掉.0  */
                                if (paramValueStr.endsWith(".0000")) {
                                    paramValueStr = paramValueStr.substring(0, paramValueStr.length() - 5);
                                }
                                rowData.add(paramValueStr);
                            }
                            if (showParamValueDetail) {
                                rowData.add(paramData.getParamValueDetail());
                            }
                            if ((timeType == TimeTypeEnum.SATELLITE_TIME && showInsertTime)
                                    || (timeType == TimeTypeEnum.INSERT_TIME && showSatelliteTime)) {
                                rowData.add(timeType == TimeTypeEnum.SATELLITE_TIME ? DateUtil.format(paramData.getInsertTime(), "yyyy-MM-dd HH:mm:ss.SSS") : DateUtil.format(paramData.getSatelliteTime(), "yyyy-MM-dd HH:mm:ss.SSS"));
                            }
                        });
                        data.add(rowData);
                    });
            excelBuilder.append("/templates/ParamDataExport.ftl", dataMap);
        }

        /* 设置输出文件文件名 */
        String paramTypeDesc = "";
        if (paramType == DelayFlagEnum.REALTIME) {
            paramTypeDesc = "(实时)";
        } else if (paramType == DelayFlagEnum.DELAYED) {
            paramTypeDesc = "(延时)";
        }
        String fileName = String.format(
                "历史遥测数据%s[%s至%s].xlsx",
                paramTypeDesc,
                DateUtil.format(searchTimeRange[0], "yyyyMMddHHmmss"),
                DateUtil.format(searchTimeRange[1], "yyyyMMddHHmmss"));

        /* 文件输出 */
        response.setContentType("application/vnd.ms-excel;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment;filename=" + URLEncoder.encode(fileName, "UTF-8"));
        response.setHeader("File-Name", URLEncoder.encode(fileName, "UTF-8"));
        response.setHeader("Access-Control-Expose-Headers", "Content-Disposition,File-Name");
        Workbook workbook = excelBuilder.build();
        AttachmentExportUtil.export(workbook, fileName, response);
    }

    @RequestMapping("/queryReportDetail")
    public CommonResponse<List<ParamReportVO>> queryReportDetail(@Valid @RequestBody ParamReportQueryDTO queryDTO) {
        String redisKey = String.format(RedisGlobalConstant.STRING_SMC_BASIC_PARAM_REPORT, queryDTO.getReportId());
        if (redisService.hasKey(redisKey)) {
            try {
                return CommonResponse.success(tdParamDataService.runSql(queryDTO.getSql()));
            } catch (Exception e) {
                log.error("查询错误==》》{}", queryDTO.getSql());
            } finally {
                redisService.del(redisKey);
            }
        }
        return CommonResponse.error("请求参数错误");
    }

    /**
     * 解析协议类型自定义包
     * TODO:此方法改造后待测试
     *
     * @param satelliteId 卫星id
     * @param packageName 自定义包名称
     * @param packageData 自定义包数据（hex）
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
                String packageDataBin = HexUtil.hex2Bin(packageData);
                String second = ProtocolParam.extractMaskedRawValueBin(packageDataBin, timeConfigObj.getSecondBitEnd(), timeConfigObj.getSecondBitStart(), timeConfigObj.getSecondHexLen());
                String millisecond = ProtocolParam.extractMaskedRawValueBin(packageDataBin, timeConfigObj.getMillisecondBitEnd(), timeConfigObj.getMillisecondBitStart(), timeConfigObj.getMillisecondHexLen());
                /* 获取当前星时 */
                LocalDateTime satelliteTime = timeConfigObj.getBaseTime()
                        .plusSeconds(Long.parseLong(second, 16))
                        .plusNanos(HexUtil.toLongDec(millisecond, RadixEnum.HEX) * 1000000);

                /* 解析协议类型自定义参数 */
                ProtocolParam protocolParam = ProtocolParam.make(satellite, customizedParam);
                String unmaskedRawValueHex = ProtocolParam.extractUnmaskedRawValueHex(protocolParam.getParam(), packageData);
                BParamData paramData = protocolParam.unpack(planId, DelayFlagEnum.REALTIME, unmaskedRawValueHex,
                        satelliteTime, now, ObjectUtil.isNull(customizedParam.getUserId()) ? SaveDataSource.TD_ENGINE : SaveDataSource.POSTGRE_SQL);
                paramDatas.add(paramData);

                /* 缓存数据 */
                CacheService.cacheParamData(customizedParam.getId(), paramData);

            } catch (Exception e) {
                e.printStackTrace();
            }
        });

        BParamData firstParamData = paramDatas.get(0);
        BPackageData pkgData = new BPackageData(
                packageData, firstParamData.getDelayFlag(), Boolean.TRUE,
                firstParamData.getSatelliteTime(), firstParamData.getInsertTime(),
                firstParamData.getSatelliteId(), customizedPackage.getId(), planId);
        pkgData.setBPackage(BPackage.convertBCustomizedPackage(customizedPackage));
        pkgData.setParamDataList(paramDatas);

        /* 发送数据到MQ */
        HealthCheckMessageBO healthCheckMessage = new HealthCheckMessageBO();
        healthCheckMessage.setSatelliteId(satelliteId);
        healthCheckMessage.setPackageDataList(Collections.singletonList(pkgData));
        healthCheckMessage.setSatelliteTime(firstParamData.getSatelliteTime());
        healthCheckMessage.setFrameInsertTime(now);
        ServiceUtil.util.rocketMQService.syncSendOrderly(RocketMQGlobalConstant.TOPIC_PARAM_DATA_HEALTH_MSG.concat(satelliteId.toString()), healthCheckMessage);
    }

    /**
     * 遥测参数查询条件类
     */
    @Data
    public static class QueryCondition {
        /**
         * 卫星ID
         */
        private Long satelliteId;

        /**
         * 参数ID数组
         */
        private Long[] paramIds;

        /**
         * 参数类型 1-全部类型 2-实时遥测参数 3-延时遥测参数
         */
        private DelayFlagEnum paramType;

        /**
         * 查询时间类型 1-星上时间 2-插入时间
         */
        private TimeTypeEnum timeType;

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