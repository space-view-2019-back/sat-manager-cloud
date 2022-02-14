package com.ht.cloud.utils;

import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.vo.LogParam;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

public class ReceiveMessageUtil {

    /**
     * 发送鸿雁观测日志到钉钉群
     */
    public static DingTalkMessage sendDes1Record(Long satelliteId, String satelliteName, LocalDateTime startTime, LocalDateTime endTime) {
        List<LogParam> watchedParamList = new ArrayList<>();

        LogParam logParam = new LogParam();
        logParam.setParamCode("NS012");
        logParam.setDelayFlag(0);
        logParam.setSatelliteId(satelliteId);
        logParam.setMinThreshold(0.005);
        logParam.setNeedRange(true);
        logParam.setNeedAverage(true);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        logParam = new LogParam();
        logParam.setParamCode("NS012");
        logParam.setDelayFlag(1);
        logParam.setSatelliteId(satelliteId);
        logParam.setMinThreshold(0.005);
        logParam.setNeedRange(true);
        logParam.setNeedAverage(true);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        logParam = new LogParam();
        logParam.setParamCode("NS010");
        logParam.setDelayFlag(0);
        logParam.setSatelliteId(satelliteId);
        logParam.setNeedRange(true);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        logParam = new LogParam();
        logParam.setParamCode("NS010");
        logParam.setDelayFlag(1);
        logParam.setSatelliteId(satelliteId);
        logParam.setNeedRange(true);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        logParam = new LogParam();
        logParam.setParamCode("NS011");
        logParam.setDelayFlag(0);
        logParam.setSatelliteId(satelliteId);
        logParam.setNeedRange(true);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        logParam = new LogParam();
        logParam.setParamCode("NS011");
        logParam.setDelayFlag(1);
        logParam.setSatelliteId(satelliteId);
        logParam.setNeedRange(true);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        logParam = new LogParam();
        logParam.setParamCode("NS013");
        logParam.setDelayFlag(0);
        logParam.setSatelliteId(satelliteId);
        logParam.setNeedRange(true);
        logParam.setNeedAverage(true);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        logParam = new LogParam();
        logParam.setParamCode("NS013");
        logParam.setDelayFlag(1);
        logParam.setSatelliteId(satelliteId);
        logParam.setNeedRange(true);
        logParam.setNeedAverage(true);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        logParam = new LogParam();
        logParam.setParamCode("ZA012");
        logParam.setDelayFlag(0);
        logParam.setSatelliteId(satelliteId);
        logParam.setNeedRange(true);
        logParam.setNeedAverage(false);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        logParam = new LogParam();
        logParam.setParamCode("ZA012");
        logParam.setDelayFlag(1);
        logParam.setSatelliteId(satelliteId);
        logParam.setNeedRange(true);
        logParam.setNeedAverage(false);
        logParam.setNeedTimeSeriesChart(true);
        watchedParamList.add(logParam);

        String msgInfo = autoGenerateMessage(startTime, endTime, satelliteId, watchedParamList);

        DingTalkMessage msg = new DingTalkMessage();
        msg.setContent(msgInfo);
        msg.setIsAddTitleAndTime(false);
        msg.setSatelliteId(satelliteId);
        msg.setLevel(0);
        msg.setType(DingTalkLogEnum.PARAM_LOG.getValue());
        msg.setTitle(satelliteName);
        return msg;
    }

    /**
     * 根据监视参数自动生成推送信息
     */
    private static String autoGenerateMessage(LocalDateTime startTime, LocalDateTime endTime, Long satelliteId,
                                              List<LogParam> watchedParamList) {
        StringBuilder msgSB = new StringBuilder();
        StringBuilder realTimeSB = new StringBuilder();
        StringBuilder delaySB = new StringBuilder();
        StringBuilder thisSB;
        /* （1）日期为开始时间日期 */
        String currentDate = DateUtil.format(endTime, "yyyy年MM月dd日");
        msgSB.append("## ").append(MarkdownUtil.boldContent(currentDate + "报:")).append(" \n\n");
        /* （2）获取过境时间 */
        msgSB.append("过境时间:").append(DateUtil.formatByDefault(startTime)).append("~")
                .append(DateUtil.formatByDefault(endTime)).append(MarkdownUtil.LINE_BREAK);
        /* （3）、(4)实时遥测参数监视信息 和 延遥参数监视信息 */
        for (LogParam realTimeParam : watchedParamList) {
            /* 获取参数详情 */
            BParam bParam = ServiceUtil.util.paramService.lambdaQuery()
                    .likeRight(BParam::getParaCode, realTimeParam.getParamCode())
                    .eq(BParam::getSatelliteId, satelliteId).one();

            Integer delayFlag = realTimeParam.getDelayFlag();
            String delayFlagStr = delayFlag == 1 ? "(延遥)" : "(实遥)";
            thisSB = delayFlag == 1 ? delaySB : realTimeSB;

            /* 历史遥测表中寻找对应数据 */
            LambdaQueryChainWrapper<BParamData> paramDataLambdaQuery = ServiceUtil.util.paramDataService.lambdaQuery();
            List<BParamData> paramDataList = paramDataLambdaQuery.eq(BParamData::getParamId, bParam.getId())
                    .eq(BParamData::getDelayFlag, delayFlag).between(BParamData::getInsertTime, startTime, endTime)
                    .orderByAsc(BParamData::getSatelliteTime).list();

            String paraName = bParam.getParaName();
            int paramDataListSize = paramDataList.size();
            if (paramDataListSize == 0) {
                /* 参数名和参数code */
                thisSB.append(MarkdownUtil.boldContent(paraName + "(" + bParam.getParaCode() + ")"))
                        .append(MarkdownUtil.LINE_BREAK);
                thisSB.append("> ").append("对应参数本次遥测无数据:").append(MarkdownUtil.LINE_BREAK);
                continue;
            }
            /* 绘制时序曲线图 */
            if (realTimeParam.isNeedTimeSeriesChart()) {
                String linkDescription = paraName + "(" + bParam.getParaCode() + ")";
                //待完成。。。。。
                thisSB.append(MarkdownUtil.getLink(linkDescription, "222222")).append(MarkdownUtil.LINE_BREAK);
            } else {
                thisSB.append(MarkdownUtil.boldContent(paraName + "(" + bParam.getParaCode() + ")"))
                        .append(MarkdownUtil.LINE_BREAK);
            }

            if (delayFlag == 1) {
                Date startSatelliteTime = DateUtil.toDate(paramDataList.get(0).getSatelliteTime());
                String startTimeStr = DateUtil.format(startSatelliteTime, "yy-MM-dd HH:mm:ss");
                Date endSatelliteTime = DateUtil.toDate(paramDataList.get(paramDataListSize - 1).getSatelliteTime());
                String endTimeStr = DateUtil.format(endSatelliteTime, "yy-MM-dd HH:mm:ss");
                thisSB.append("> ").append("对应星时:").append(startTimeStr).append("~").append(endTimeStr).append(MarkdownUtil.LINE_BREAK);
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
                thisSB.append("> ").append("对应参数本次遥测无数据:").append(MarkdownUtil.LINE_BREAK);
                continue;
            }

            /* 若需要范围值则添加范围值信息 */
            if (realTimeParam.isNeedRange()) {
                double max = paramDataList.stream().mapToDouble(item -> item.getParamValue()).max().getAsDouble();
                double min = paramDataList.stream().mapToDouble(item -> item.getParamValue()).min().getAsDouble();
                thisSB.append("> ").append("范围:").append(min).append(bParam.getParaUnit()).append("~").append(max)
                        .append(bParam.getParaUnit()).append(MarkdownUtil.LINE_BREAK);
            }

            /* 若需要平均值则添加平均值信息 */
            if (realTimeParam.isNeedAverage()) {
                double average = paramDataList.stream()
                        .mapToDouble(BParamData::getParamValue)
                        .average()
                        .getAsDouble();
                String formattedAverage = String.format("%.4f", average);
                thisSB.append("> ").append("平均值:").append(formattedAverage).append(bParam.getParaUnit()).append(MarkdownUtil.LINE_BREAK);
            }
        }

        msgSB.append("### ").append(MarkdownUtil.boldContent("实时遥测参数监视情况")).append(MarkdownUtil.LINE_BREAK);
        msgSB.append(MarkdownUtil.boldContent("卫星工作模式")).append(MarkdownUtil.LINE_BREAK);
        LambdaQueryChainWrapper<BParamData> paramDataLambdaQuery = ServiceUtil.util.paramDataService.lambdaQuery();
        BParam paramInfo = ServiceUtil.util.paramService.lambdaQuery().eq(BParam::getSatelliteId, satelliteId).eq(BParam::getParaCode, "ZA005").one();
        List<BParamData> paramDataList = paramDataLambdaQuery.eq(BParamData::getParamId, paramInfo.getId())
                .eq(BParamData::getDelayFlag, 0).between(BParamData::getInsertTime, startTime, endTime)
                .orderByAsc(BParamData::getSatelliteTime).list();
        if (paramDataList.size() == 0) {
            msgSB.append("> ").append("对应参数本次遥测无数据:").append(MarkdownUtil.LINE_BREAK);
        } else {
            Set<String> result = paramDataList.stream().map(param -> param.getParamValueDetail())
                    .collect(Collectors.toSet());
            msgSB.append("> ").append(result).append(MarkdownUtil.LINE_BREAK);
        }
        msgSB.append(realTimeSB);

        msgSB.append("### ").append(MarkdownUtil.boldContent("延时遥测参数监视情况")).append(MarkdownUtil.LINE_BREAK);
        msgSB.append(delaySB);
        return msgSB.toString();
    }
}
