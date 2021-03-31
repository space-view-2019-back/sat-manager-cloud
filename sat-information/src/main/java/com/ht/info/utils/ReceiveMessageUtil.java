package com.ht.info.utils;

import java.io.File;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.utils.DateUtil;
import com.ht.info.constant.SatInfoGlobalConstant;
import com.ht.info.vo.LogParam;
import com.ht.info.vo.TimeSeriesChartData;

public class ReceiveMessageUtil {
	
	 /**
     * 发送鸿雁观测日志到钉钉群
     */
    public static DingTalkMessage sendDes1Record(BSatellite satellite,LocalDateTime startTime, LocalDateTime endTime) {
        List<LogParam> watchedParamList = new ArrayList<>();
        
        LogParam logParam = new LogParam();
        logParam.setParamCode("NS012");
        logParam.setDelayFlag(0);
        logParam.setSatelliteId(satellite.getId());
        logParam.setMinThreshold(0.005);
        logParam.setNeedRange(true);
        logParam.setNeedAverage(true);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        logParam = new LogParam();
        logParam.setParamCode("NS012");
        logParam.setDelayFlag(1);
        logParam.setSatelliteId(satellite.getId());
        logParam.setMinThreshold(0.005);
        logParam.setNeedRange(true);
        logParam.setNeedAverage(true);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        logParam = new LogParam();
        logParam.setParamCode("NS010");
        logParam.setDelayFlag(0);
        logParam.setSatelliteId(satellite.getId());
        logParam.setNeedRange(true);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        logParam = new LogParam();
        logParam.setParamCode("NS010");
        logParam.setDelayFlag(1);
        logParam.setSatelliteId(satellite.getId());
        logParam.setNeedRange(true);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        logParam = new LogParam();
        logParam.setParamCode("NS011");
        logParam.setDelayFlag(0);
        logParam.setSatelliteId(satellite.getId());
        logParam.setNeedRange(true);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        logParam = new LogParam();
        logParam.setParamCode("NS011");
        logParam.setDelayFlag(1);
        logParam.setSatelliteId(satellite.getId());
        logParam.setNeedRange(true);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        logParam = new LogParam();
        logParam.setParamCode("NS013");
        logParam.setDelayFlag(0);
        logParam.setSatelliteId(satellite.getId());
        logParam.setNeedRange(true);
        logParam.setNeedAverage(true);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        logParam = new LogParam();
        logParam.setParamCode("NS013");
        logParam.setDelayFlag(1);
        logParam.setSatelliteId(satellite.getId());
        logParam.setNeedRange(true);
        logParam.setNeedAverage(true);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        logParam = new LogParam();
        logParam.setParamCode("ZA012");
        logParam.setDelayFlag(0);
        logParam.setSatelliteId(satellite.getId());
        logParam.setNeedRange(true);
        logParam.setNeedAverage(false);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        logParam = new LogParam();
        logParam.setParamCode("ZA012");
        logParam.setDelayFlag(1);
        logParam.setSatelliteId(satellite.getId());
        logParam.setNeedRange(true);
        logParam.setNeedAverage(false);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        String msgInfo = autoGenerateMessage(startTime, endTime, satellite.getId(), watchedParamList);
        
        DingTalkMessage msg = new DingTalkMessage();
        msg.setContent(msgInfo);
        msg.setIsAddTitleAndTime(false);
        msg.setSatelliteId(satellite.getId());
        msg.setLevel(0);
        msg.setType(DingTalkLogEnum.PARAM_LOG.getValue());
        msg.setTitle(satellite.getCnName());
        return msg;
    }
    
    /**
     * 根据监视参数自动生成推送信息
     */
    private static String autoGenerateMessage(LocalDateTime startTime, LocalDateTime endTime, Long satelliteId, List<LogParam> watchedParamList) {
        StringBuilder msgSB = new StringBuilder();
        StringBuilder realTimeSB = new StringBuilder();
        StringBuilder delaySB = new StringBuilder();
        StringBuilder thisSB;
        /* （1）日期为开始时间日期 */
        String currentDate = DateUtil.format(endTime, "yyyy年MM月dd日");
        msgSB.append("## ").append(MarkdownUtil.generateBoldContent(currentDate + "报:")).append(" \n\n");
        /* （2）获取过境时间 */
        msgSB.append("过境时间:").append(DateUtil.formatByDefault(startTime)).append("~").append(DateUtil.formatByDefault(endTime)).append("\n\n");
        /* （3）、(4)实时遥测参数监视信息 和 延遥参数监视信息 */
        for (LogParam realTimeParam : watchedParamList) {
            /* 获取参数详情 */
            BParam bParam =ServiceUtil.util.paramService.lambdaQuery()
                    .likeRight(BParam::getParaCode, realTimeParam.getParamCode())
                    .eq(BParam::getSatelliteId, satelliteId).one();

            Integer delayFlag = realTimeParam.getDelayFlag();
            String delayFlagStr = delayFlag == 1 ? "(延遥)" : "(实遥)";
            thisSB = delayFlag == 1 ? delaySB : realTimeSB;

            /* 历史遥测表中寻找对应数据 */
            LambdaQueryChainWrapper<BParamData> paramDataLambdaQuery = ServiceUtil.util.paramDataService.lambdaQuery();
            List<BParamData> paramDataList = paramDataLambdaQuery.eq(BParamData::getParamId, bParam.getId()).eq(BParamData::getDelayFlag, delayFlag)
                    .between(BParamData::getInsertTime, startTime, endTime).orderByAsc(BParamData::getSatelliteTime).list();

            String paraName = bParam.getParaName();
            int paramDataListSize = paramDataList.size();
            if (paramDataListSize == 0) {
                /* 参数名和参数code */
                thisSB.append(MarkdownUtil.generateBoldContent(paraName + "(" + bParam.getParaCode() + ")")).append("\n\n");
                thisSB.append("> ").append("对应参数本次遥测无数据:").append("\n\n");
                continue;
            }

            /* 绘制时序曲线图 */
            if (realTimeParam.isNeedTimeSeriesChart()) {
                List<TimeSeriesChartData> chartDataList = new ArrayList<>();
                for (BParamData paramData : paramDataList) {
                    TimeSeriesChartData timeSeriesChartData = new TimeSeriesChartData();
                    timeSeriesChartData.setTime(DateUtil.toDate(paramData.getSatelliteTime()));
                    timeSeriesChartData.setValue(paramData.getParamValue());
                    chartDataList.add(timeSeriesChartData);
                }
                String title = paraName + delayFlagStr + "参数监视情况表";
                String yLabel = paraName + "(" + bParam.getParaUnit() + ")";
                String xLabel = "星上时间";
                Date satelliteTime = DateUtil.toDate(paramDataList.get(0).getSatelliteTime());
                String yyyyMMdd = DateUtil.format(satelliteTime, "yyyyMMdd");
                String outputDirectory = SatInfoGlobalConstant.BASE_PATH + "/chart/" + yyyyMMdd + "/";
                String yyyyMMddHHmmss = DateUtil.format(satelliteTime, "yyyyMMddHHmmss");
                String fileName = paraName + "(" + bParam.getParaCode() + ")" + delayFlagStr + "_" + yyyyMMddHHmmss + ".png";
                String outputPath = outputDirectory + fileName;
                File directoryFile = new File(outputDirectory);
                if (!directoryFile.exists()) {
                    directoryFile.mkdirs();
                }
                JFreeChartUtil.createTimeSeriesChartAndExport(chartDataList, title, yLabel, xLabel, outputPath);

                String linkDescription = paraName + "(" + bParam.getParaCode() + ")";
                String linkUrl = SatInfoGlobalConstant.BASE_URL + "/OTA/" + yyyyMMdd + "/" + fileName;
                thisSB.append(MarkdownUtil.generateLink(linkDescription, linkUrl)).append("\n\n");
            } else {
                thisSB.append(MarkdownUtil.generateBoldContent(paraName + "(" + bParam.getParaCode() + ")")).append("\n\n");
            }

            if (delayFlag == 1) {
                Date startSatelliteTime = DateUtil.toDate(paramDataList.get(0).getSatelliteTime());
                String startTimeStr = DateUtil.format(startSatelliteTime, "yy-MM-dd HH:mm:ss");
                Date endSatelliteTime = DateUtil.toDate(paramDataList.get(paramDataListSize - 1).getSatelliteTime());
                String endTimeStr = DateUtil.format(endSatelliteTime, "yy-MM-dd HH:mm:ss");
                thisSB.append("> ").append("对应星时:").append(startTimeStr).append("~").append(endTimeStr).append("\n\n");
            }

            /* 去除小于最小门限 和 大于最大门限的数据值 */
            Double minThreshold = realTimeParam.getMinThreshold();
            Double maxThreshold = realTimeParam.getMaxThreshold();
            if (minThreshold != null || maxThreshold != null) {
                Iterator<BParamData> iterator = paramDataList.iterator();
                while (iterator.hasNext()) {
                    double value = iterator.next().getParamValue();
                    if (minThreshold != null) {
                        if (value < minThreshold) {
                            iterator.remove();
                        }
                    }
                    if (maxThreshold != null) {
                        if (value > maxThreshold) {
                            iterator.remove();
                        }
                    }
                }
            }

            paramDataListSize = paramDataList.size();
            if (paramDataListSize == 0) {
                thisSB.append("> ").append("对应参数本次遥测无数据:").append("\n\n");
                continue;
            }

            /* 若需要范围值则添加范围值信息 */
            if (realTimeParam.isNeedRange()) {
                double max = paramDataList.stream().mapToDouble(item -> item.getParamValue()).max().getAsDouble();
                double min = paramDataList.stream().mapToDouble(item -> item.getParamValue()).min().getAsDouble();
                thisSB.append("> ").append("范围:").append(min).append(bParam.getParaUnit()).append("~").append(max).append(bParam.getParaUnit()).append("\n\n");
            }

            /* 若需要平均值则添加平均值信息 */
            if (realTimeParam.isNeedAverage()) {
                double average = paramDataList.stream().mapToDouble(item -> item.getParamValue()).average().getAsDouble();
                String formattedAverage = String.format("%.4f", average);
                thisSB.append("> ").append("平均值:").append(formattedAverage).append(bParam.getParaUnit()).append("\n\n");
            }
        }

        msgSB.append("### ").append(MarkdownUtil.generateBoldContent("实时遥测参数监视情况")).append("\n\n");
        msgSB.append(MarkdownUtil.generateBoldContent("卫星工作模式")).append("\n\n");
        LambdaQueryChainWrapper<BParamData> paramDataLambdaQuery = ServiceUtil.util.paramDataService.lambdaQuery();
        BParam paramInfo = ServiceUtil.util.paramService.getEntityByCache(satelliteId, "ZA005");
        List<BParamData> paramDataList = paramDataLambdaQuery.eq(BParamData::getParamId,paramInfo.getId()).eq(BParamData::getDelayFlag, 0)
                .between(BParamData::getInsertTime, startTime, endTime).orderByAsc(BParamData::getSatelliteTime).list();
        if (paramDataList.size() == 0) {
            msgSB.append("> ").append("对应参数本次遥测无数据:").append("\n\n");
        } else {
            Set<String> result = paramDataList.stream().map(param -> param.getParamValueDetail()).collect(Collectors.toSet());
            msgSB.append("> ").append(result).append("\n\n");
        }
        msgSB.append(realTimeSB);

        msgSB.append("### ").append(MarkdownUtil.generateBoldContent("延时遥测参数监视情况")).append("\n\n");
        msgSB.append(delaySB);

        return msgSB.toString();
    }
}
