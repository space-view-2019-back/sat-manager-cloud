package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.param.ReportParamQueryBO;
import com.ht.cloud.bo.param.ReportQueryBO;
import com.ht.cloud.bo.param.ReportTotalDetailBO;
import com.ht.cloud.dao.mapper.BParamReportMapper;
import com.ht.cloud.dto.param.AnalyzeDTO;
import com.ht.cloud.dto.param.AnalyzeTimeDTO;
import com.ht.cloud.entity.BParamReport;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.AnalyzeTypeEnum;
import com.ht.cloud.enums.ReportCycleTypeEnum;
import com.ht.cloud.enums.ReportTotalTypeEnum;
import com.ht.cloud.exception.ParamDataNullException;
import com.ht.cloud.factory.IOBoundThreadPoolSingleton;
import com.ht.cloud.service.IBParamReportService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.feign.SatTelemetryFeignService;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.vo.ParamReportVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author wang
 * @since 2023-03-22
 */
@Slf4j
@Service
public class BParamReportServiceImpl extends ServiceImpl<BParamReportMapper, BParamReport> implements IBParamReportService {

    @Autowired
    private BParamReportMapper paramReportMapper;

    @Autowired
    private SatTelemetryFeignService satTelemetryFeignService;

    @Autowired
    private IRedisService redisService;

    @Override
    public List<BParamReport> getParamReportList(Long reportId, SUser loginUser) {
        return getParamReportList(reportId, null, loginUser);
    }

    @Override
    public List<BParamReport> getParamReportList(Long reportId, Long satelliteId, SUser loginUser) {
        Set<Long> assignIdSet = loginUser.getRoleIds();
        assignIdSet.add(loginUser.getId());
        return paramReportMapper.getParamReportList(reportId, satelliteId, assignIdSet);
    }

    private String getTag(Long satelliteId, Long paramId, int count) {
        return String.format("B_PARAM_DATA_%s_%s t%s", satelliteId, paramId, count);
    }

    @Override
    public List<List<ReportTotalDetailBO>> calcReport(ReportQueryBO queryBO) throws ParamDataNullException {
        //先按日期分组
        List<AnalyzeTimeDTO> timeQueryList = splitQueryTime(queryBO);
        List<String> titleList = timeQueryList.stream().map(item -> LocalDateTimeUtil.format(item.getStartTime(), queryBO.getCycleType().getTimeFmt())).collect(Collectors.toList());
        //先赋值，后做行列计算
        ConcurrentHashMap<Integer, List<List<ReportTotalDetailBO>>> reportTotalMap = new ConcurrentHashMap<>();
        int paramSize = queryBO.getParamList().size();
        long satelliteId = queryBO.getSatelliteId();
        CountDownLatch countDownLatch = new CountDownLatch(paramSize);
        for (int index = 0; index < paramSize; index++) {
            int reportIndex = index;
            ReportParamQueryBO reportQuery = queryBO.getParamList().get(index);
            IOBoundThreadPoolSingleton.getInstance().execute(() -> {
                AnalyzeDTO analyzeDTO = new AnalyzeDTO(queryBO.getSatelliteId(), timeQueryList, AnalyzeTypeEnum.getEnumByType(reportQuery.getTotalType().getType()), queryBO.getCycleType().getTimeFmt());
                try {
                    analyzeDTO.setMainParam(reportQuery.transConditionalParam());
                    analyzeDTO.setRelatedParams(reportQuery.getJoinParamList().stream().map(item -> item.transConditionalParam()).collect(Collectors.toList()));
                    Map<String, List<ParamReportVO>> reportGroup = analyze(analyzeDTO);
                    List<List<ReportTotalDetailBO>> appendData = appendLineData(reportQuery, titleList, reportGroup, false);
                    reportTotalMap.put(reportIndex, appendData);
                } catch (Exception e) {
                    log.error("查询错误..", e);
                } finally {
                    countDownLatch.countDown();
                }
            });
        }
        try {
            countDownLatch.await();
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
        List<List<ReportTotalDetailBO>> reportList = new ArrayList<>();
        //追加标题
        reportList.add(getDefaultTitle(titleList));
        //数据区域排序
        reportTotalMap.keySet().stream().sorted().forEach(dataIdx -> {
            reportList.addAll(reportTotalMap.get(dataIdx));
        });
        Map<String, List<ParamReportVO>> emptyMap = new HashMap<>();
        //追加结论区域
        ReportParamQueryBO exceptionParam = new ReportParamQueryBO();
        exceptionParam.setTotalType(ReportTotalTypeEnum.EXCEPTION_PARAM);
        reportList.addAll(appendLineData(exceptionParam, titleList, emptyMap, true));

        ReportParamQueryBO result = new ReportParamQueryBO();
        result.setTotalType(ReportTotalTypeEnum.RESULT);
        reportList.addAll(appendLineData(result, titleList, emptyMap, true));

        ReportParamQueryBO exceptionResult = new ReportParamQueryBO();
        exceptionResult.setTotalType(ReportTotalTypeEnum.EXCEPTION_RESULT);
        reportList.addAll(appendLineData(exceptionResult, titleList, emptyMap, true));
        List<ReportTotalDetailBO> lastList = reportList.get(reportList.size() - 1);
        int colSpan = lastList.size() - 1, maxIndex = 1;
        IntStream.range(0, lastList.size()).forEach(index -> {
            if (index > maxIndex) {
                lastList.remove(lastList.size() - 1);
            }
        });
        lastList.get(maxIndex).setColSpan(colSpan);
        return reportList;
    }

    private List<AnalyzeTimeDTO> splitQueryTime(ReportQueryBO queryBO) {
        List<AnalyzeTimeDTO> retList = new ArrayList<>();
        int splitIdx = queryBO.getOrbitCycle();
        if (ReportCycleTypeEnum.ORBIT.equals(queryBO.getCycleType())) {
            Long betweenSize = LocalDateTimeUtil.between(queryBO.getStartTime(), queryBO.getEndTime(), ChronoUnit.MINUTES) / splitIdx;
            for (int index = 0; index <= betweenSize; index++) {
                retList.add(new AnalyzeTimeDTO(queryBO.getStartTime().plusMinutes(index * splitIdx), queryBO.getStartTime().plusMinutes((index + 1) * splitIdx)));
            }
        } else if (ReportCycleTypeEnum.DAY.equals(queryBO.getCycleType())) {
            Long betweenSize = LocalDateTimeUtil.between(queryBO.getStartTime(), queryBO.getEndTime(), ChronoUnit.DAYS) / splitIdx;
            LocalDateTime startTime = LocalDateTimeUtil.beginOfDay(queryBO.getStartTime());
            for (int index = 0; index <= betweenSize; index++) {
                retList.add(new AnalyzeTimeDTO(startTime.plusDays(index * splitIdx), startTime.plusDays((index + 1 * splitIdx))));
            }
        } else if (ReportCycleTypeEnum.MONTH.equals(queryBO.getCycleType())) {
            Long betweenSize = (Long.parseLong(LocalDateTimeUtil.format(queryBO.getEndTime(), DatePattern.SIMPLE_MONTH_PATTERN)) - Long.parseLong(LocalDateTimeUtil.format(queryBO.getStartTime(), DatePattern.SIMPLE_MONTH_PATTERN))) / splitIdx;
            LocalDateTime startTime = LocalDateTimeUtil.parse(LocalDateTimeUtil.format(queryBO.getStartTime(), DatePattern.NORM_MONTH_PATTERN), DatePattern.NORM_MONTH_PATTERN);
            for (int index = 0; index <= betweenSize; index++) {
                LocalDateTime checkEndTime = startTime.plusMonths((index + 1 * splitIdx));
                LocalDateTime endTime = queryBO.getEndTime().isBefore(checkEndTime) ? queryBO.getEndTime() : checkEndTime;
                if (index == 0) {
                    retList.add(new AnalyzeTimeDTO(queryBO.getStartTime(), endTime));
                } else {
                    retList.add(new AnalyzeTimeDTO(startTime.plusMonths(index * splitIdx), endTime));
                }

            }
        }
        return retList;
    }

    private List<List<ReportTotalDetailBO>> appendLineData(ReportParamQueryBO paramBo, List<String> titleList, Map<String, List<ParamReportVO>> reportGroup, boolean isFoot) {
        List<List<ReportTotalDetailBO>> retList = new ArrayList<>();
        ReportTotalDetailBO paramDetailBo = new ReportTotalDetailBO();
        if (isFoot) {
            paramDetailBo.calcFootInfo(paramBo.getTotalType());
        } else {
            paramDetailBo.calcRowInfo(paramBo);
        }
        paramDetailBo.calcRowInfo(paramBo);
        paramDetailBo.setFoot(isFoot);
        ReportTotalTypeEnum totalType = paramDetailBo.getTotalType();
        Map<String, List<String>> testData = getLineData(paramBo, totalType, titleList, reportGroup);
        for (int index = 0; index < totalType.getRowSpan(); index++) {
            List<ReportTotalDetailBO> dataList = new ArrayList<>();
            if (index == 0) {
                dataList.add(paramDetailBo);
            }
            String typeInfo = totalType.getValueList().get(index);
            if (!isFoot) {
                ReportTotalDetailBO footInfo = new ReportTotalDetailBO();
                footInfo.putData(totalType, Arrays.asList(typeInfo));
                dataList.add(footInfo);
            }
            titleList.forEach(title -> {
                ReportTotalDetailBO dataTypeInfo = new ReportTotalDetailBO();
                dataTypeInfo.putData(totalType, testData.get(typeInfo + title));
                dataTypeInfo.setFoot(isFoot);
                dataList.add(dataTypeInfo);
            });
            retList.add(dataList);
        }
        return retList;
    }

    private Map<Integer, String> EMPTY_MAP = new HashMap<>();


    private Map<String, List<String>> getLineData(ReportParamQueryBO paramBo, ReportTotalTypeEnum totalType, List<String> titleList, Map<String, List<ParamReportVO>> reportGroup) {
        Map<String, List<String>> retData = new HashMap<>();
        for (int index = 0; index < totalType.getRowSpan(); index++) {
            int fIndex = index;
            retData.put(totalType.getValueList().get(index), Arrays.asList(totalType.getValueList().get(index)));
            titleList.forEach(title -> {
                List<ParamReportVO> timeReport = reportGroup.get(title);
                List<String> valueList = new ArrayList<>();
                switch (totalType) {
                    case EXCEPTION_PARAM:
                        valueList.add("0");
                        break;
                    case EXCEPTION_RESULT:
                        valueList.add(StrUtil.EMPTY);
                        break;
                    case RESULT:
                        valueList.add("正常");
                        break;
                    case RANG:
                        if (CollectionUtil.isNotEmpty(timeReport)) {
                            valueList.add(String.format("%.4f", timeReport.get(0).rangValues().get(fIndex)));
                        } else {
                            valueList.add("--");
                        }
                        break;
                    case COUNT:
                        if (CollectionUtil.isNotEmpty(timeReport)) {
                            valueList.add(timeReport.get(0).getLastCount().toString());
                        } else {
                            valueList.add("--");
                        }
                        break;
                    case STATUS:
                        if (CollectionUtil.isNotEmpty(timeReport)) {
                            valueList.addAll(timeReport.stream().map(item -> item.getCountInfo()).collect(Collectors.toList()));
                        } else {
                            valueList.add("--");
                        }
                        break;
                    default:
                        valueList.add("--");
                        break;
                }
                retData.put(totalType.getValueList().get(fIndex) + title, valueList);
            });
        }
        return retData;
    }

    private Map<String, List<ParamReportVO>> analyze(AnalyzeDTO analyzeDTO) {
        CommonResponse<List<ParamReportVO>> response = satTelemetryFeignService.analyze(analyzeDTO);
        if (response.isStatus()) {
            return response.getInfo().stream().collect(Collectors.groupingBy(ParamReportVO::getTime));
        } else {
            log.error("查询错误,请检查");
        }
        return new HashMap<>();
    }

    private static List<ReportTotalDetailBO> getDefaultTitle(List<String> titleList) {
        List<ReportTotalDetailBO> dataList = new ArrayList<>();
        ReportTotalDetailBO paramInfo = new ReportTotalDetailBO();
        paramInfo.calcRowInfo(ReportTotalTypeEnum.PARAM_INFO, ReportTotalTypeEnum.PARAM_INFO.getValueList());
        dataList.add(paramInfo);
        ReportTotalDetailBO totalTypeInfo = new ReportTotalDetailBO();
        totalTypeInfo.calcRowInfo(ReportTotalTypeEnum.PARAM_INFO, Arrays.asList("TOTAL_TYPE"));
        dataList.add(totalTypeInfo);
        titleList.forEach(time -> {
            ReportTotalDetailBO timeInfo = new ReportTotalDetailBO();
            timeInfo.putData(ReportTotalTypeEnum.OTHER, Arrays.asList(time));
            dataList.add(timeInfo);
        });
        return dataList;
    }

}
