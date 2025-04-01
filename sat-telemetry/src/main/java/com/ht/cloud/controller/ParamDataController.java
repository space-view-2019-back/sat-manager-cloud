package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ObjectUtil;
import com.github.liaochong.myexcel.core.DefaultStreamExcelBuilder;
import com.github.liaochong.myexcel.core.FreezePane;
import com.ht.cloud.cache.CacheManager;
import com.ht.cloud.factory.VirtualThreadExecutorSingleton;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.ParseDatConfig;
import com.ht.cloud.model.bo.sbt.SbtDcsAssignPermission;
import com.ht.cloud.model.bo.sbt.SbtDcsAssignPermissionDetail;
import com.ht.cloud.model.dto.ParamDataQueryConditionDTO;
import com.ht.cloud.model.dto.QueryParamDataDTO;
import com.ht.cloud.model.dto.QuerySbtParamDataDTO;
import com.ht.cloud.model.dto.report.BatchParamAnalyzeDTO;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import com.ht.cloud.model.enums.TimeTypeEnum;
import com.ht.cloud.model.vo.report.ParamReportVO;
import com.ht.cloud.service.*;
import com.ht.cloud.thread.AlnesImageGenerateThread;
import com.ht.cloud.thread.DataTransPackageThread;
import com.ht.cloud.utils.AttachmentExportUtil;
import com.ht.cloud.utils.BatchParamStatistics;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Workbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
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
    private InstructionFeignService instructionFeignService;

    @Autowired
    private IBParamDataService paramDataService;

    @Autowired
    private IBParamService paramService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IBPackageService packageService;

    @Autowired
    private IDEnumerateService enumerateService;

    /**
     * 获得历史遥测遥测参数数据(按照星时分组)
     * 用于实时遥测页面曲线
     *
     * @param queryCondition 查询条件
     */
    @RequestMapping("/query")
    @SaCheckPermission(value = "paramQuery:display")
    public CommonResponse<?> query(@RequestBody ParamDataQueryConditionDTO queryCondition) {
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
        List<BParamData> paramDatas = this.paramDataService.queryFromPackage(paramIds,
                queryCondition.getTimeType(), queryCondition.getParamTypes(),
                true, searchTimeRange[0], searchTimeRange[1]);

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
    @SaCheckPermission(value = "paramQuery:display")
    public CommonResponse<List<Map<String, Object>>> queryForTable(@RequestBody ParamDataQueryConditionDTO queryCondition) {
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
        TelemetryTypeEnum[] paramTypes = queryCondition.getParamTypes();
        TimeTypeEnum timeType = queryCondition.getTimeType();
        boolean showInstructionInfo = queryCondition.isShowInstructionInfo();
        boolean accurateSatelliteTime = queryCondition.isAccurateSatelliteTime();
        boolean isSatelliteTime = timeType.equals(TimeTypeEnum.SATELLITE_TIME);
        boolean showErrorSatelliteTimeData = queryCondition.isShowErrorSatelliteTimeData();
        /* 遥测参数查询 */
        List<BParamData> paramDatas = paramDataService.queryFromPackage(
                paramIds, timeType, paramTypes, showErrorSatelliteTimeData,
                searchTimeRange[0], searchTimeRange[1]);
        /* 查询指令发送日志 */
        if (showInstructionInfo) {
            Long satelliteId = paramService.getById(paramIds[0]).getSatelliteId();
            // 查询对应时间段指令发送日志
            LocalDateTime insLogStartTime = DateUtil.toLocalDateTime(paramDatas.get(0).getSatelliteTime()).minusMinutes(1);
            LocalDateTime insLogEndTime = DateUtil.toLocalDateTime(paramDatas.get(paramDatas.size() - 1).getSatelliteTime()).plusMinutes(1);
            List<STelemetryPlanInstructionLog> instructionLogs = instructionFeignService.queryInstructionLogs(satelliteId, insLogStartTime, insLogEndTime).getInfo();

            // 根据查询时间类型决定groupingBy时的function
            Function<STelemetryPlanInstructionLog, String> insLogGroupingFun;
            if (isSatelliteTime) {
                insLogGroupingFun = accurateSatelliteTime ?
                        e -> DateUtil.formatAccurately(e.getSatelliteTime())
                        : e -> DateUtil.formatByDefault(e.getSatelliteTime());
            } else {
                insLogGroupingFun = e -> DateUtil.formatAccurately(e.getInsertTime());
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
                StringBuilder paramValueDetail = new StringBuilder();
                for (STelemetryPlanInstructionLog insLog : insLogList) {
                    RTelemetryPlanInstruction planInstruction = insLog.getPlanInstruction();
                    bParamData.setParamId(-1L);
                    bParamData.setRawValue(insLog.getInstructionId().toString());
                    bParamData.setDelayFlag(false);
                    bParamData.setSatelliteTime(DateUtil.toTimestamp(insLog.getSatelliteTime()));
                    bParamData.setInsertTime(DateUtil.toTimestamp(insLog.getInsertTime()));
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

        // 根据不同类型时间分组、排序
        Map<String, List<BParamData>> timeBParamDataListMap;
        if (isSatelliteTime) {
            timeBParamDataListMap = paramDatas
                    .parallelStream()
                    .collect(Collectors.groupingBy(
                            accurateSatelliteTime ? e -> DateUtil.formatAccurately(e.getSatelliteTime()) : e -> DateUtil.formatByDefault(e.getSatelliteTime()),
                            TreeMap::new, Collectors.toList()));
        } else {
            Map<Long, Map<Timestamp, AtomicInteger>> paramIdInsertTimeCounterMap = new HashMap<>();
            paramDatas.stream()
                    .sorted(Comparator.comparing(BParamData::getSatelliteTime))
                    .forEach(e -> {
                        // 获取当前元素的insertTime
                        Timestamp insertTime = e.getInsertTime();
                        // 计算或获取当前paramId对应的insertTime计数器映射
                        Map<Timestamp, AtomicInteger> insertTimeCounter = paramIdInsertTimeCounterMap.computeIfAbsent(e.getParamId(), k -> new HashMap<>());
                        // 获取或创建当前insertTime的计数器，并递增
                        AtomicInteger counter = insertTimeCounter.computeIfAbsent(insertTime, k -> new AtomicInteger(0));
                        int increment = counter.getAndIncrement();
                        // 如果计数器大于0，说明有重复的insertTime，需要增加毫秒数
                        if (increment > 0) {
                            // 为insertTime增加计数器值对应的毫秒数
                            e.setInsertTime(DateUtil.plusMilliseconds(insertTime, increment));
                        }
                    });
            timeBParamDataListMap = paramDatas
                    .parallelStream()
                    .collect(Collectors.groupingBy(e -> DateUtil.formatAccurately(e.getInsertTime()),
                            TreeMap::new, Collectors.toList()));
        }


        /* 处理为前端Table显示专用格式
         *   [{
         *      satelliteTime/insertTime:'2021-06-03 00:00:00',
         *      paramId1:BParamData1,
         *      paramId2:BParamData2,
         *      ...
         *  }]
         *  */
        final int INITIAL_CAPACITY = (paramIds.length + 2);
        boolean showParamValue = queryCondition.isShowParamValue();
        List<Map<String, Object>> result = timeBParamDataListMap
                .entrySet()
                .parallelStream()
                .map(e -> {
                    Map<String, Object> tempMap = new HashMap<>(INITIAL_CAPACITY, 1);
                    tempMap.put(timeLabel, e.getKey());
                    e.getValue().forEach(paraData -> {
                        Long paramId = paraData.getParamId();
                        if (!showParamValue) {
                            /* 兼容exportToExcel接口调用情况 */
                            paraData.setParamValue(null);
                        }
                        paraData.setSatelliteId(null);
                        paraData.setDelayFlag(null);
                        paraData.setParamId(null);
                        paraData.setPackageId(null);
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
    @SaCheckPermission(value = "paramQuery:display")
    public CommonResponse<?> queryForEcharts(@RequestBody ParamDataQueryConditionDTO queryCondition) {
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
        List<BParamData> paramDatas = this.paramDataService.queryFromPackage(paramIds,
                queryCondition.getTimeType(), queryCondition.getParamTypes(), queryCondition.isShowErrorSatelliteTimeData(),
                searchTimeRange[0], searchTimeRange[1]);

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
                                    Comparator.comparing(a -> (Timestamp) a[0]))
                    );
                    set.add(new Object[]{paramData.getSatelliteTime(), paramData.getParamValue(), paramData.getParamValueDetail()});
                });
        return CommonResponse.success(paramIdDataMap);
    }

    @RequestMapping("/exportToExcel")
    @SaCheckPermission(value = "paramQuery:display")
    public void exportToExcel(@RequestBody ParamDataQueryConditionDTO queryCondition, HttpServletResponse response) throws Exception {
        TimeInterval timer = DateUtil.timer();
        /* 获取导出配置 */
        TimeTypeEnum timeType = queryCondition.getTimeType();
        boolean showInstructionInfo = queryCondition.isShowInstructionInfo();
        boolean showSatelliteTime = queryCondition.isShowSatelliteTime();
        boolean showInsertTime = queryCondition.isShowInsertTime();
        boolean showRawValue = queryCondition.isShowRawValue();
        boolean showParamValue = queryCondition.isShowParamValue();
        boolean showParamValueDetail = queryCondition.isShowParamValueDetail();

        /* 参数校验 */
        List<Long> paramIds = new ArrayList<>(Arrays.asList(queryCondition.getParamIds()));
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
        titles.add(timeType == TimeTypeEnum.SATELLITE_TIME ? "星上时间" : "插入时间");
        paramIds.forEach(paramId -> {
            BParam param = CacheManager.getBParam(paramId);
            if (param == null) {
                return;
            }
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
            if (timeType == TimeTypeEnum.SATELLITE_TIME ? showInsertTime : showSatelliteTime) {
                titles.add(paramLabel + (timeType == TimeTypeEnum.SATELLITE_TIME ? "_插入时间" : "_星上时间"));
            }
        });
        if (showInstructionInfo) {
            titles.add("指令发送日志");
        }
        /* 初始化列宽 */
        List<Integer> widths = new ArrayList<>();
        titles.forEach(title -> {
            if ("星上时间".equals(title) || "插入时间".equals(title)) {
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
                .fieldDisplayOrder(titles)
                .widths(widths.stream().mapToInt(Integer::intValue).toArray())
                .freezePane(new FreezePane(1, 1)) // 冻结标题与时间列
                .noStyle()
                .start();

        List<LocalDateTime[]> searchTimeSplits = DateUtil.splitByDay(searchTimeRange[0], searchTimeRange[1], 1);
        for (LocalDateTime[] handleTimeRange : searchTimeSplits) {
            // log.info("正在处理{}到{}之间的数据", handleTimeRange[0], handleTimeRange[1]);

            /* 生成每行数据 */
            String[] titleArr = titles.toArray(new String[0]);
            final int titlesNum = titleArr.length;
            queryCondition.setSearchTimeRange(handleTimeRange);
            List<Map> dataList = this.queryForTable(queryCondition)
                    .getInfo()
                    .stream()
                    .parallel()
                    .map(item -> {
                        int count = 0;
                        Map<String, Object> dataMap = new HashMap<>(titlesNum, 1); // 设置初始容量防止频繁扩容
                        /* 生成星上时间/插入时间 */
                        dataMap.put(titleArr[count++], timeType == TimeTypeEnum.SATELLITE_TIME ? String.valueOf(item.get("satelliteTime")) : String.valueOf(item.get("insertTime")));
                        /* 生成参数信息 */
                        for (Long paramId : paramIds) {
                            BParamData paramData = (BParamData) item.get(paramId.toString());
                            /* 指令日志 */
                            if (paramId == -1L) {
                                if (paramData == null) {
                                    dataMap.put(titleArr[count++], "");
                                    continue;
                                }
                                dataMap.put(titleArr[count++], paramData.getParamValueDetail().replaceAll("<br/>", String.valueOf((char) 10)));
                                continue;
                            }
                            /* 参数数据为空情况 */
                            if (paramData == null) {
                                if (showRawValue) {
                                    dataMap.put(titleArr[count++], "");
                                }
                                if (showParamValue) {
                                    dataMap.put(titleArr[count++], "");
                                }
                                if (showParamValueDetail) {
                                    dataMap.put(titleArr[count++], "");
                                }
                                if (timeType == TimeTypeEnum.SATELLITE_TIME ? showInsertTime : showSatelliteTime) {
                                    dataMap.put(titleArr[count++], "");
                                }
                                continue;
                            }
                            /* 参数数据不为空 */
                            if (showRawValue) {
                                dataMap.put(titleArr[count++], paramData.getRawValue());
                            }
                            if (showParamValue) {
                                dataMap.put(titleArr[count++], paramData.getParamValue());
                            }
                            if (showParamValueDetail) {
                                dataMap.put(titleArr[count++], paramData.getParamValueDetail());
                            }
                            if (timeType == TimeTypeEnum.SATELLITE_TIME ? showInsertTime : showSatelliteTime) {
                                dataMap.put(titleArr[count++], timeType == TimeTypeEnum.SATELLITE_TIME ? paramData.getInsertTime() : paramData.getSatelliteTime());
                            }
                        }
                        return dataMap;
                    })
                    .collect(Collectors.toList());
            excelBuilder.append(dataList);
        }

        /* 设置输出文件文件名 */
        StringBuilder paramTypeDesc = new StringBuilder("(");
        for (TelemetryTypeEnum paramType : queryCondition.getParamTypes()) {
            paramTypeDesc.append(paramType.getDesc()).append("＋");
        }
        paramTypeDesc.deleteCharAt(paramTypeDesc.length() - 1);
        paramTypeDesc.append(")");

        String fileName = String.format(
                "历史遥测数据%s[%s至%s].xlsx",
                paramTypeDesc,
                DateUtil.format(searchTimeRange[0], "yyyyMMddHHmmss"),
                DateUtil.format(searchTimeRange[1], "yyyyMMddHHmmss"));

        /* 文件输出 */
        response.setHeader("File-Name", URLEncoder.encode(fileName, StandardCharsets.UTF_8));
        response.setHeader("Access-Control-Expose-Headers", "Content-Disposition,File-Name");
        Workbook workbook = excelBuilder.build();
        log.info("数据导出耗时{}", timer.intervalMs());
        AttachmentExportUtil.export(workbook, fileName, response);
    }

    /**
     * 历史数据统计
     */
    @RequestMapping("/analyze")
    @SaCheckPermission(value = "内部使用")
    public CommonResponse<Map<Long, Map<String, List<ParamReportVO>>>> analyze(@RequestBody BatchParamAnalyzeDTO batchParamAnalyzeDTO) {
        try {
            String queryCondition = JacksonUtil.toJsonString(batchParamAnalyzeDTO);
            log.info("查询条件==》》{}", queryCondition);
            TimeInterval timer = DateUtil.timer();
            Map<Long, Map<String, List<ParamReportVO>>> result = new BatchParamStatistics(batchParamAnalyzeDTO).batchAnalyze();
            log.info("{}分析完毕，耗时：{}ms", queryCondition, timer.intervalMs());
            return CommonResponse.success(result);
        } catch (Exception e) {
            return CommonResponse.error("请求参数错误");
        }
    }

    @RequestMapping("/queryParam")
    @SaCheckPermission(value = "内部使用")
    public CommonResponse<Map<String, List<BParamData>>> queryParam(@RequestBody QueryParamDataDTO queryCondition) {
        /* 历史数据查询 */
        List<BParamData> paramDatas = this.paramDataService.queryFromPackage(queryCondition.getParamIdList().toArray(new Long[0]),
                TimeTypeEnum.SATELLITE_TIME, new TelemetryTypeEnum[]{TelemetryTypeEnum.REALTIME},
                Boolean.FALSE, queryCondition.getStartTime(), queryCondition.getEndTime());
        /* 指令根据星时分组 */
        Map<String, List<BParamData>> result = new LinkedHashMap<>();
        paramDatas.stream()
                .collect(Collectors.groupingBy(item -> DateUtil.formatAccurately(item.getSatelliteTime())))
                .entrySet()
                .stream()
                .sorted(Map.Entry.comparingByKey())
                .forEachOrdered(e -> result.put(e.getKey(), e.getValue()));
        return CommonResponse.success(result);
    }

    @RequestMapping("/imageGenerate")
    public CommonResponse<?> imageGenerate(@RequestBody BTelemetryPlan telemetryPlan) {
        if (ObjectUtil.isNull(telemetryPlan)) {
            log.info("图像生成未匹配到圈次");
            return CommonResponse.error("图像生成未匹配到圈次");
        }
        //确定卫星配置了图形参数
        BSatellite satellite = satelliteService.getById(telemetryPlan.getSatelliteId());
        BPackage bPackage = packageService.lambdaQuery().eq(BPackage::getPkgFlag, satellite.getAlnesFrameParseConfig().getImagePackageFlag()).one();
        VirtualThreadExecutorSingleton.getInstance().execute(new AlnesImageGenerateThread(telemetryPlan, satellite, bPackage));
        return CommonResponse.success();
    }


    /**
     *
     * 解析数传遥测包
     *
     * @param parseDatConfig
     * @return
     */
    @RequestMapping("/parseDatPackage")
    public CommonResponse<String> parseDatPackage(@RequestBody ParseDatConfig parseDatConfig) {
       CacheManager.newSingleThreadPool.execute(new DataTransPackageThread(parseDatConfig));
        return CommonResponse.success();
    }

    @PostMapping("/sbtQuery")
    public CommonResponse<?> sbtParamData(@RequestBody @Valid QuerySbtParamDataDTO querySbtParamDataDTO) {
        SbtDcsAssignPermission sbtDcsAssignPermission =
                JacksonUtil.parseObject(enumerateService.getByLabel("SBT_DCS_PARAM_PER").getValue(),SbtDcsAssignPermission.class);
        long  betMin =  LocalDateTimeUtil.between(querySbtParamDataDTO.getStartTime(),querySbtParamDataDTO.getEndTime() , ChronoUnit.MINUTES);
        if(betMin > sbtDcsAssignPermission.getMaxBetMin()){
            return CommonResponse.errorMsg("查询间隔不能超过 "+sbtDcsAssignPermission.getMaxBetMin()+" 分钟");
        }
        if(!sbtDcsAssignPermission.hasPermission(querySbtParamDataDTO.getSatelliteCode())){
            return CommonResponse.errorMsg("无该卫星权限 "+querySbtParamDataDTO.getSatelliteCode());
        }
        SbtDcsAssignPermissionDetail sbtDcsAssignPermissionDetail = sbtDcsAssignPermission.getPermissions()
                .get(querySbtParamDataDTO.getSatelliteCode());
        List<Long> paramIdList  =  new ArrayList<>();
        if(CollectionUtil.isNotEmpty(querySbtParamDataDTO.getParamNameList())){
            List<String> paramNameList  =  new ArrayList<>();
            paramNameList.addAll(querySbtParamDataDTO.getParamNameList());
            sbtDcsAssignPermissionDetail.getPermissionDetail().keySet().forEach(paramName->{
                        paramNameList.remove(paramName);
                    });
            if(CollectionUtil.isNotEmpty(paramNameList)){
                return CommonResponse.errorMsg("异常参数权限 "+CollectionUtil.join(paramNameList,","));
            }
            querySbtParamDataDTO.getParamNameList().forEach(paramName->{
                paramIdList.add(sbtDcsAssignPermissionDetail.getPermissionDetail().get(paramName));
            });
        }else {
            paramIdList.addAll(sbtDcsAssignPermissionDetail.getPermissionDetail().values().stream().collect(Collectors.toList()));
        }
        return CommonResponse.success(query(ParamDataQueryConditionDTO.makeSbtQuery(paramIdList,querySbtParamDataDTO.getStartTime(),querySbtParamDataDTO.getEndTime())));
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
        // BSatellite satellite = this.satelliteService.getById(satelliteId);
        //
        // /* 查询自定义包 */
        // BCustomizedPackage customizedPackage = this.customizedPackageService.lambdaQuery()
        //         .eq(BCustomizedPackage::getSatelliteId, satelliteId)
        //         .eq(BCustomizedPackage::getPkgDesc, packageName)
        //         .one();
        //
        // /* 校验自定义包timeConfig字段 */
        // if (ObjectUtil.isNull(customizedPackage.getTimeConfigObj())) {
        //     throw new RuntimeException("自定义包timeConfig字段为空或格式错误！");
        // }
        //
        // /* 根据自定义包查询包内自定义参 */
        // List<BCustomizedParam> customizedParams = this.customizedParamService.lambdaQuery()
        //         .eq(BCustomizedParam::getCustomizedPackageId, customizedPackage.getId())
        //         .eq(BCustomizedParam::getHandleType, CustomizedParamHandleTypeEnum.PROTOCOL)
        //         .orderByAsc(BCustomizedParam::getParaCode)
        //         .list();
        //
        // /* 解析自定义包 */
        // LocalDateTime now = LocalDateTime.now();
        // List<BParamData> paramDatas = new ArrayList<>();
        // customizedParams.forEach(customizedParam -> {
        //     BCustomizedPackage.TimeConfig timeConfigObj = customizedPackage.getTimeConfigObj();
        //     try {
        //         String packageDataBin = HexUtil.hex2Bin(packageData);
        //         String second = ProtocolParam.extractMaskedRawValueBin(packageDataBin, timeConfigObj.getSecondBitEnd(), timeConfigObj.getSecondBitStart(), timeConfigObj.getSecondHexLen());
        //         String millisecond = ProtocolParam.extractMaskedRawValueBin(packageDataBin, timeConfigObj.getMillisecondBitEnd(), timeConfigObj.getMillisecondBitStart(), timeConfigObj.getMillisecondHexLen());
        //         /* 获取当前星时 */
        //         LocalDateTime satelliteTime = timeConfigObj.getBaseTime()
        //                 .plusSeconds(Long.parseLong(second, 16))
        //                 .plusNanos(HexUtil.toLongDec(millisecond, RadixEnum.HEX) * 1000000);
        //
        //         /* 解析协议类型自定义参数 */
        //         ProtocolParam protocolParam = ProtocolParam.make(satellite, customizedParam);
        //         String unmaskedRawValueHex = ProtocolParam.extractUnmaskedRawValue(protocolParam.getParam(), packageData);
        //         BParamData paramData = protocolParam.unpack(planId, DelayFlagEnum.REALTIME, unmaskedRawValueHex, satelliteTime, now);
        //         paramDatas.add(paramData);
        //
        //         /* 缓存数据 */
        //         CacheService.cacheParamData(customizedParam.getId(), DelayFlagEnum.REALTIME, paramData);
        //     } catch (Exception e) {
        //         e.printStackTrace();
        //     }
        // });
        //
        // BParamData firstParamData = paramDatas.get(0);
        // BPackageData pkgData = new BPackageData(
        //         packageData, firstParamData.getDelayFlag(), Boolean.TRUE,
        //         firstParamData.getSatelliteTime(), firstParamData.getInsertTime(),
        //         firstParamData.getSatelliteId(), customizedPackage.getId(), planId);
        // pkgData.setBPackage(BPackage.convertBCustomizedPackage(customizedPackage));
        // pkgData.setParamDataList(paramDatas);
        //
        // /* 发送数据到MQ */
        // HealthCheckMessageBO healthCheckMessage = new HealthCheckMessageBO();
        // healthCheckMessage.setSatelliteId(satelliteId);
        // healthCheckMessage.setPackageDataList(Collections.singletonList(pkgData));
        // healthCheckMessage.setSatelliteTime(firstParamData.getSatelliteTime());
        // healthCheckMessage.setFrameInsertTime(now);
        // HealthCheckConsumer.consume(healthCheckMessage);
    }
}