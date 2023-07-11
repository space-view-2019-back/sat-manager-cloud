package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.param.ReportParamQueryBO;
import com.ht.cloud.bo.param.ReportQueryBO;
import com.ht.cloud.bo.param.ReportTotalDetailBO;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dao.mapper.BParamReportMapper;
import com.ht.cloud.dto.ParamReportQueryDTO;
import com.ht.cloud.entity.BParamReport;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.ReportCycleTypeEnum;
import com.ht.cloud.enums.ReportTotalTypeEnum;
import com.ht.cloud.exception.ParamDataNullException;
import com.ht.cloud.factory.IOBoundThreadPoolSingleton;
import com.ht.cloud.service.IBParamReportService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.feign.SatTelemetryFeignService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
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
import java.util.concurrent.atomic.AtomicInteger;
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
        List<ReportQueryBO> timeQueryList = splitQueryTime(queryBO);
        if (timeQueryList.size() > 31) {
            throw new ParamDataNullException("报表分割长度不能超过31，当前" + timeQueryList.size());
        }
        List<String> titleList = timeQueryList.stream().map(item -> LocalDateTimeUtil.format(item.getStartTime(), item.getCycleType().getTimeFmt())).collect(Collectors.toList());
        //先赋值，后做行列计算
        ConcurrentHashMap<Integer, List<List<ReportTotalDetailBO>>> reportTotalMap = new ConcurrentHashMap<>();
        int paramSize = queryBO.getParamList().size();
        long satelliteId = queryBO.getSatelliteId();
        CountDownLatch countDownLatch = new CountDownLatch(paramSize);
        for (int index = 0; index < paramSize; index++) {
            int reportIndex = index;
            ReportParamQueryBO reportQuery = queryBO.getParamList().get(index);
            IOBoundThreadPoolSingleton.getInstance().execute(() -> {
                try {
                    String mainTable = getTag(satelliteId, reportQuery.getParamId(), 1);
                    //根据查询条件生成查询SQL
                    StringBuffer fromBuff = new StringBuffer(" FROM ").append(mainTable);
                    StringBuffer joinBuff = new StringBuffer();
                    StringBuffer joinWhereBuff = new StringBuffer();
                    AtomicInteger joinCount = new AtomicInteger(2);
                    if (ObjectUtil.isNotEmpty(queryBO.getDelayFlag())) {
                        joinWhereBuff.append(" and t1.delay_flag = ").append(queryBO.getDelayFlag());
                    }
                    if (CollectionUtil.isNotEmpty(reportQuery.getJoinParamList())) {
                        //过滤掉查询数值为空的配置
                        reportQuery.getJoinParamList().stream().filter(item -> StrUtil.isNotEmpty(item.getValidInfo())).forEach(joinParam -> {
                            int count = joinCount.getAndIncrement();
                            fromBuff.append(",").append(getTag(satelliteId, joinParam.getParamId(), count));
                            joinBuff.append(" and ").append("t1.satellite_time=t").append(count).append(".satellite_time");
                            switch (joinParam.getTotalType()) {
                                case RANG:
                                    if (StrUtil.isNotEmpty(joinParam.getValidInfo())) {
                                        String[] rangInfo = joinParam.getValidInfo().split(",");
                                        if (StrUtil.isNotEmpty(rangInfo[0])) {
                                            joinWhereBuff.append(" and t").append(count).append(".param_value >= ").append(rangInfo[0]);
                                        }
                                        if (rangInfo.length > 1 && StrUtil.isNotEmpty(rangInfo[1])) {
                                            joinWhereBuff.append(" and t").append(count).append(".param_value <= ").append(rangInfo[1]);
                                        }
                                    }
                                    break;
                                case STATUS:
                                    joinWhereBuff.append(" and t").append(count).append(".param_value in(").append(joinParam.getValidInfo()).append(")");
                                    break;
                                default:
                                    log.error("暂不支持次查询");
                                    break;
                            }
                        });
                    }
                    switch (reportQuery.getTotalType()) {
                        case COUNT:
                            reportTotalMap.put(reportIndex, getCountTotal(reportQuery, titleList, timeQueryList, joinBuff, fromBuff, joinWhereBuff));
                            break;
                        case RANG:
                            reportTotalMap.put(reportIndex, getRangTotal(reportQuery, titleList, timeQueryList, joinBuff, fromBuff, joinWhereBuff, reportQuery.getValidInfo()));
                            break;
                        case STATUS:
                            reportTotalMap.put(reportIndex, getStatusTotal(reportQuery, titleList, timeQueryList, joinBuff, fromBuff, joinWhereBuff, reportQuery.getValidInfo()));
                            break;
                        default:
                            log.error("暂不支持次查询");
                            break;
                    }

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

    private List<ReportQueryBO> splitQueryTime(ReportQueryBO queryBO) {
        List<ReportQueryBO> retList = new ArrayList<>();
        int splitIdx = queryBO.getOrbitCycle();
        if (ReportCycleTypeEnum.ORBIT.equals(queryBO.getCycleType())) {
            Long betweenSize = LocalDateTimeUtil.between(queryBO.getStartTime(), queryBO.getEndTime(), ChronoUnit.MINUTES) / splitIdx;
            for (int index = 0; index <= betweenSize; index++) {
                retList.add(new ReportQueryBO(queryBO.getStartTime().plusMinutes(index * splitIdx), queryBO.getStartTime().plusMinutes((index + 1) * splitIdx), queryBO.getCycleType()));
            }
        } else if (ReportCycleTypeEnum.DAY.equals(queryBO.getCycleType())) {
            Long betweenSize = LocalDateTimeUtil.between(queryBO.getStartTime(), queryBO.getEndTime(), ChronoUnit.DAYS) / splitIdx;
            LocalDateTime startTime = LocalDateTimeUtil.beginOfDay(queryBO.getStartTime());
            for (int index = 0; index <= betweenSize; index++) {
                retList.add(new ReportQueryBO(startTime.plusDays(index * splitIdx), startTime.plusDays((index + 1 * splitIdx)), queryBO.getCycleType()));
            }
        } else if (ReportCycleTypeEnum.MONTH.equals(queryBO.getCycleType())) {
            Long betweenSize = LocalDateTimeUtil.between(queryBO.getStartTime(), queryBO.getEndTime(), ChronoUnit.MONTHS) / splitIdx;
            LocalDateTime startTime = LocalDateTimeUtil.parse(LocalDateTimeUtil.format(queryBO.getStartTime(), DatePattern.NORM_MONTH_PATTERN), DatePattern.NORM_MONTH_PATTERN);
            for (int index = 0; index <= betweenSize; index++) {
                retList.add(new ReportQueryBO(startTime.plusMonths(index * splitIdx), queryBO.getStartTime().plusMonths((index + 1 * splitIdx)), queryBO.getCycleType()));
            }
        }
        return retList;
    }

    private List<List<ReportTotalDetailBO>> getStatusTotal(ReportParamQueryBO paramBo, List<String> titleList,
                                                           List<ReportQueryBO> timeQueryList, StringBuffer joinBuff, StringBuffer fromBuff, StringBuffer joinWhereBuff, String validInfo) {
        // 2.4的 group 不支持double，float，也不支持和as的用法，所以改成自己换算时间！！！！,group 也不支持join
        String querySql = " COUNT(t1.param_value) as ct,t1.param_value",
//        String  querySql =" COUNT(t1.param_value_detail) as ct,t1.param_value_detail ,'%s' as time",
//                mainWhere = String.format(" and t1.param_value in (%s) ",validInfo);
                mainWhere = StrUtil.EMPTY,
                groupSql = " group by t1.param_value ";
        if (joinBuff.length() > 0) {
            querySql = " t1.param_value";
            groupSql = StrUtil.EMPTY;
        }
        Map<String, List<ParamReportVO>> reportGroup = createQuerySql(timeQueryList, joinBuff, fromBuff, joinWhereBuff, querySql, mainWhere, groupSql);
        if (joinBuff.length() > 0 && CollectionUtil.isNotEmpty(reportGroup)) {
            //手动统计
            Map<String, List<ParamReportVO>> calcMap = new HashMap<>();
            reportGroup.forEach((timeKey, valueList) -> {
                List<ParamReportVO> paramReportVOS = new ArrayList<>();
                Map<Double, List<ParamReportVO>> paramGroup = valueList.stream().collect(Collectors.groupingBy(ParamReportVO::getParamValue));
                paramGroup.forEach((paramKey, countList) -> {
                    paramReportVOS.add(new ParamReportVO(timeKey, Long.valueOf(countList.size()), paramKey));
                });
                calcMap.put(timeKey, paramReportVOS);
            });
            reportGroup = calcMap;
        }
        return appendLineData(paramBo, titleList, reportGroup, false);
    }

    private List<List<ReportTotalDetailBO>> getRangTotal(ReportParamQueryBO paramBo, List<String> titleList,
                                                         List<ReportQueryBO> timeQueryList, StringBuffer joinBuff, StringBuffer fromBuff, StringBuffer joinWhereBuff, String validInfo) {
//        String  querySql =" MAX(t1.param_value) as max,MIN(t1.param_value) as min,AVG(t1.param_value) as avg , '%s' as time",mainWhere = StrUtil.EMPTY;
        String querySql = " MAX(t1.param_value) as max,MIN(t1.param_value) as min,AVG(t1.param_value) as avg ", mainWhere = StrUtil.EMPTY;
        if (StrUtil.isNotEmpty(validInfo)) {
            String[] rangInfo = validInfo.split(",");
            if (StrUtil.isNotEmpty(rangInfo[0])) {
                mainWhere += String.format(" and  t1.param_value >= %s ", rangInfo[0]);
            }
            if (rangInfo.length > 1 && StrUtil.isNotEmpty(rangInfo[1])) {
                mainWhere += String.format(" and t1.param_value <= %s ", rangInfo[1]);
            }
        }
        Map<String, List<ParamReportVO>> reportGroup = createQuerySql(timeQueryList, joinBuff, fromBuff, joinWhereBuff, querySql, mainWhere, StrUtil.EMPTY);
        return appendLineData(paramBo, titleList, reportGroup, false);
    }

    public static void main(String[] args) {
        System.out.println(JacksonUtil.toJsonString(",5".split(",")));
    }

    private List<List<ReportTotalDetailBO>> getCountTotal(ReportParamQueryBO paramBo, List<String> titleList,
                                                          List<ReportQueryBO> timeQueryList, StringBuffer joinBuff, StringBuffer fromBuff, StringBuffer joinWhereBuff) {
//        String querySql =" LAST(t1.param_value) as lastCount, '%s' as time ",
        String querySql = " LAST(t1.param_value) as lastCount",
                mainWhere = StrUtil.EMPTY;
        Map<String, List<ParamReportVO>> reportGroup = createQuerySql(timeQueryList, joinBuff, fromBuff, joinWhereBuff, querySql, mainWhere, StrUtil.EMPTY);
        return appendLineData(paramBo, titleList, reportGroup, false);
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
                            Map<Integer, String> paramMap = ServiceUtil.serviceUtil.getParamDescMap().getOrDefault(paramBo.getParamId(), EMPTY_MAP);
                            Long sum = timeReport.stream().mapToLong(ParamReportVO::getCt).sum();
                            //待映射为具体的参数
                            valueList.addAll(timeReport.stream().map(item -> String.format("%s : %.2f",
                                    paramMap.getOrDefault(item.getParamValue().intValue(), String.valueOf(item.getParamValue())),
                                    NumberUtil.mul(100, NumberUtil.div(item.getCt(), sum))) + "%").collect(Collectors.toList()));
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


    private Map<String, List<ParamReportVO>> createQuerySql(List<ReportQueryBO> timeQueryList, StringBuffer joinBuff, StringBuffer fromBuff, StringBuffer joinWhereBuff
            , String querySql, String mainWhere, String groupSql) {
        // 查询条件+表+关联条件+时间条件+过滤条件+关联过滤条件
//        StringBuffer runSqlBuffer = new StringBuffer();
        Map<String, List<ParamReportVO>> retMap = new HashMap<>();
        timeQueryList.forEach(timeQuery -> {
            boolean isEmptyJoin = StrUtil.isEmpty(joinBuff);
//            runSqlBuffer.append(String.format("UNION ALL select %s %s where %s t1.satellite_time >= %s and t1.satellite_time <= %s %s %s %s",
//                    String.format(querySql,LocalDateTimeUtil.format(timeQuery.getStartTime(),timeQuery.getCycleType().getTimeFmt()))
//                    ,fromBuff.toString(),
//                    !isEmptyJoin ? joinBuff.substring(4) +" and ":joinBuff.toString(),
//                    CommonUtil.getUnixTime(timeQuery.getStartTime()),
//                    CommonUtil.getUnixTime(timeQuery.getEndTime()),
//                    mainWhere,joinWhereBuff.toString(),groupSql));
            StringBuffer runSqlBuffer = new StringBuffer().append(String.format("select %s %s where %s t1.satellite_time >= %s and t1.satellite_time <= %s %s %s %s",
                    querySql, fromBuff.toString(),
                    !isEmptyJoin ? joinBuff.substring(4) + " and " : joinBuff.toString(),
                    DateUtil.getUnixTime(timeQuery.getStartTime()),
                    DateUtil.getUnixTime(timeQuery.getEndTime()),
                    mainWhere, joinWhereBuff.toString(), groupSql));
            log.info("run sql ==>>> {}", runSqlBuffer);
            ParamReportQueryDTO queryDTO = new ParamReportQueryDTO(IdUtil.getSnowflakeNextId(), runSqlBuffer.toString());
            String redisKey = String.format(RedisGlobalConstant.STRING_SMC_BASIC_PARAM_REPORT, queryDTO.getReportId());
            redisService.set(redisKey, "1", 30);
            CommonResponse<List<ParamReportVO>> response = satTelemetryFeignService.paramReport(queryDTO);
            if (response.isStatus()) {
                retMap.put(LocalDateTimeUtil.format(timeQuery.getStartTime(), timeQuery.getCycleType().getTimeFmt()), response.getInfo());
            } else {
                log.error("查询错误,请检查");
            }
        });
//        String runSql =runSqlBuffer.substring(9);
//        log.info("run sql ==>>> {}",runSql);
//        ParamReportQueryDTO queryDTO = new ParamReportQueryDTO(IdUtil.getSnowflakeNextId(),runSql);
//        String redisKey = String.format(RedisGlobalConstant.STRING_SMC_BASIC_PARAM_REPORT,queryDTO.getReportId());
//        redisService.set(redisKey,"1",30);
//        CommonResponse<List<ParamReportVO>> response = satTelemetryFeignService.paramReport(queryDTO);
//        if(response.isStatus()){
//            return  response.getInfo().stream().collect(Collectors.groupingBy(ParamReportVO::getTime));
//        }
//        log.error("查询错误,请检查");
        return retMap;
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
