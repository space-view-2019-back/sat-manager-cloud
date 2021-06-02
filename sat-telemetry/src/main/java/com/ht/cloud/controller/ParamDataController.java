package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ZipUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.InstructionFeignService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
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
    InstructionFeignService instructionFeignService;

    /**
     * 获得历史遥测遥测参数数据(主要用于参数历史数据查询功能，按照星时分组)
     *
     * @param paramIds              参数id数组
     * @param paramType             参数类型 1-全部类型 2-实时遥测参数 3-延时遥测参数
     * @param timeType              查询时间类型 1-星上时间 2-插入时间
     * @param searchTimeRange       查询时间范围
     * @param isShowInstructionInfo 是否显示遥测指令
     * @return 遥测参数List
     */
    @ResponseBody
    @RequestMapping("/query")
    public CommonResponse<? extends Object> query(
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
        LambdaQueryWrapper<BParamData> lambdaQuery = Wrappers.lambdaQuery();
        lambdaQuery.select(BParamData::getParamId, BParamData::getSatelliteTime, BParamData::getParamValueDetail,
                BParamData::getRawValue);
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
        Map<String, Object> result = new LinkedHashMap<>();
        paramDataList.stream().collect(Collectors.groupingBy(item -> {
            LocalDateTime satelliteTime = item.getSatelliteTime();
            return DateUtil.formatByDefault(satelliteTime);
        })).entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEachOrdered(e -> result.put(e.getKey(), e.getValue()));


        return CommonResponse.success(ZipUtil.gzip(JacksonUtil.toJsonString(result), StandardCharsets.UTF_8.displayName()));
    }
}