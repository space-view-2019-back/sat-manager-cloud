package com.ht.cloud.controller;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BDataTransmissionFrameLog;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.FileParseFlagEnum;
import com.ht.cloud.service.IBDataTransmissionFrameLogService;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.MarkdownUtil;
import com.ht.cloud.utils.NumberUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.vo.DataTransFrameLog;
import com.ht.cloud.vo.DataTransSummary;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import lombok.extern.slf4j.Slf4j;

@RestController
@Slf4j
@RequestMapping("/dataTransmission")
public class DataTransmissionController {

    @Autowired
    private IBStationService stationService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;

    @Autowired
    private IBDataTransmissionFrameLogService dataTransmissionFrameLogService;

    private String LINE_CHANGE = "\n\n";

    @RequestMapping(value = "/end/notify", method = RequestMethod.POST)
    public CommonResponse<Object> notifyDataTransmissionTaskEnd(Long dataTransmissionId) {
        BDataTransmissionTask dbData = dataTransmissionTaskService.getById(dataTransmissionId);
        if (null == dbData) {
            return CommonResponse.error("dataTransmissionId 错误");
        }
        log.info("接收通知，数传#{}结束，开始生成钉钉推送信息...", dataTransmissionId);
        String staName = "未知";
        BStation sta = stationService.getById(dbData.getStationId());
        if (null != sta) {
            staName = sta.getName();
        }
        BSatellite sat = satelliteService.getById(dbData.getSatelliteId());

        DataTransSummary summary = JacksonUtil.parseObject(dbData.getDatFileQualityDetail(), DataTransSummary.class);
        StringBuffer msgContent = new StringBuffer();
        msgContent.append("圈次：  ").append(dataTransmissionId).append(LINE_CHANGE)
                .append("开始时间:  ").append(DateUtil.formatByDefault(dbData.getActualStartTime())).append(LINE_CHANGE)
                .append("结束时间:  ").append(DateUtil.formatByDefault(dbData.getActualStartTime())).append(LINE_CHANGE)
                .append("接收地面站:  ").append(staName).append(LINE_CHANGE);
        if(ObjectUtil.isNotEmpty(dbData.getDatFileSize())) {
            msgContent.append("数据大小：  ").append(dbData.getDatFileSize() / 1024 / 1024).append("M").append(LINE_CHANGE);
        }
        msgContent.append("处理情况:  ").append(FileParseFlagEnum.getEnum(dbData.getDatFileParseFlag()).getDesc()).append(LINE_CHANGE);
        if (summary.getTotalCount() > 0) {
            msgContent.append("总帧数量:  ").append(summary.getTotalCount()).append(LINE_CHANGE)
                    .append("正确帧数量:  ").append(summary.getRightCount()).append(LINE_CHANGE)
                    .append("错误帧数量:  ").append(summary.getErrorCount()).append(LINE_CHANGE)
                    .append("正确占比:  ").append(NumberUtil.percentage(summary.getRightCount(), summary.getTotalCount())).append(LINE_CHANGE);


            List<DataTransFrameLog> frameSummaryFileList = dataTransmissionFrameLogService.queryFrameLogSummary(dataTransmissionId);

            Map<String, List<DataTransFrameLog>> frameSummaryFileGroup = frameSummaryFileList.stream().collect(Collectors.groupingBy(DataTransFrameLog::getFilePath));

            for (String filePath : frameSummaryFileGroup.keySet()) {
                int index = filePath.lastIndexOf("\\");
                if (index == -1) {
                    index = filePath.lastIndexOf("/");
                }
                String fileName = filePath.substring(index + 1);
                msgContent.append("_________________________").append(LINE_CHANGE).append("###### ").append(fileName).append("  ").append("连续性情况:").append(LINE_CHANGE);

                List<DataTransFrameLog> frameSummaryList = frameSummaryFileGroup.get(filePath);
                if (CollectionUtil.isEmpty(frameSummaryList)) {
                    msgContent.append("##### 定位包（POD）: 当圈未包含").append(LINE_CHANGE)
                            .append("##### 科学包（OCC）: 当圈未包含").append(LINE_CHANGE)
                            .append("##### 平台包（TM）: 当圈未包含").append(LINE_CHANGE);
                } else {
                    String podCode = "000010", occCode = "000100", tmCode = "001000";
                    int errorType = 2, limitSzie = 10;
                    Map<String, List<DataTransFrameLog>> frameSummaryGroup = frameSummaryList.stream().collect(Collectors.groupingBy(DataTransFrameLog::getCode));
                    List<DataTransFrameLog> podList = frameSummaryGroup.get(podCode);
                    if (CollectionUtil.isEmpty(podList)) {
                        msgContent.append("##### 定位包（POD）: 当圈未包含").append(LINE_CHANGE);
                    } else {
                        Map<Integer, Long> countMap = podList.stream().collect(Collectors.toMap(DataTransFrameLog::getType, DataTransFrameLog::getCount, (key1, key2) -> key2));
                        //有错误的情况
                        Long errorSize = countMap.get(errorType);
                        if (ObjectUtil.isNotEmpty(errorSize)) {
                            msgContent.append("##### 定位包（POD）:").append(LINE_CHANGE);
                            List<BDataTransmissionFrameLog> farmeLogList = dataTransmissionFrameLogService.queryErrorLogs(dataTransmissionId, podCode, filePath, limitSzie);
                            farmeLogList.forEach(farmeLog -> {
                                msgContent.append("> ###### ").append(farmeLog.getPreFrameCount())
                                        .append("[").append(farmeLog.getPreFrameAddress()).append("]")
                                        .append(" --> ").append(farmeLog.getNextFrameCount())
                                        .append("[").append(farmeLog.getNextFrameAddress()).append("]")
                                        .append(" 差：").append(farmeLog.getFrameCountDifferentValue()).append(LINE_CHANGE);
                            });
                            if (limitSzie == farmeLogList.size()) {
                                msgContent.append("[查看更多](https://satmanager.qxsjcloud.com/) ").append(LINE_CHANGE);

                            }
                        } else {
                            msgContent.append("##### 定位包（POD）: 帧连续正常").append(LINE_CHANGE);
                        }
                    }

                    List<DataTransFrameLog> occList = frameSummaryGroup.get(occCode);
                    if (CollectionUtil.isEmpty(occList)) {
                        msgContent.append("##### 科学包（OCC）: 当圈未包含").append(LINE_CHANGE);
                    } else {
                        Map<Integer, Long> countMap = occList.stream().collect(Collectors.toMap(DataTransFrameLog::getType, DataTransFrameLog::getCount, (key1, key2) -> key2));
                        //有错误的情况
                        Long errorSize = countMap.get(errorType);
                        if (ObjectUtil.isNotEmpty(errorSize)) {
                            msgContent.append("##### 科学包（OCC）:").append(LINE_CHANGE);
                            List<BDataTransmissionFrameLog> farmeLogList = dataTransmissionFrameLogService.queryErrorLogs(dataTransmissionId, occCode, filePath, limitSzie);
                            farmeLogList.forEach(farmeLog -> {
                                msgContent.append("> ###### ").append(farmeLog.getPreFrameCount())
                                        .append("[").append(farmeLog.getPreFrameAddress()).append("]")
                                        .append(" --> ").append(farmeLog.getNextFrameCount())
                                        .append("[").append(farmeLog.getNextFrameAddress()).append("]")
                                        .append(" 差：").append(farmeLog.getFrameCountDifferentValue()).append(LINE_CHANGE);
                            });
                            if (limitSzie == farmeLogList.size()) {
                                msgContent.append("[查看更多](https://satmanager.qxsjcloud.com/) ").append(LINE_CHANGE);
                            }
                        } else {
                            msgContent.append("##### 科学包（OCC）: 帧连续正常").append(LINE_CHANGE);
                        }
                    }

                    List<DataTransFrameLog> tmList = frameSummaryGroup.get(tmCode);
                    if (CollectionUtil.isEmpty(tmList)) {
                        msgContent.append("##### 平台包（TM）: 当圈未包含").append(LINE_CHANGE);
                    } else {
                        Map<Integer, Long> countMap = tmList.stream().collect(Collectors.toMap(DataTransFrameLog::getType, DataTransFrameLog::getCount, (key1, key2) -> key2));
                        //有错误的情况
                        Long errorSize = countMap.get(errorType);
                        if (ObjectUtil.isNotEmpty(errorSize)) {
                            msgContent.append("##### 平台包（TM）:");
                            List<BDataTransmissionFrameLog> farmeLogList = dataTransmissionFrameLogService.queryErrorLogs(dataTransmissionId, tmCode, filePath, limitSzie);
                            farmeLogList.forEach(farmeLog -> {
                                msgContent.append("> ###### ").append(farmeLog.getPreFrameCount())
                                        .append("[").append(farmeLog.getPreFrameAddress()).append("]")
                                        .append(" --> ").append(farmeLog.getNextFrameCount())
                                        .append("[").append(farmeLog.getNextFrameAddress()).append("]")
                                        .append(" 差：").append(farmeLog.getFrameCountDifferentValue()).append(LINE_CHANGE);
                            });
                            if (limitSzie == farmeLogList.size()) {
                                msgContent.append("[查看更多](https://satmanager.qxsjcloud.com/)").append(LINE_CHANGE);
                            }
                        } else {
                            msgContent.append("##### 平台包（TM）: 帧连续正常").append(LINE_CHANGE);
                        }
                    }
                }

            }
        } else {
            msgContent.append("##### 当圈未含数传帧").append(LINE_CHANGE);
        }
        /* 发送遥测参数接收开始消息到钉钉 */
        String title = sat.getCnName() + "【数传任务统计】";
        title = MarkdownUtil.generateBoldContent(title);
        DingTalkMessage dingMsg = new DingTalkMessage(dbData.getSatelliteId(), title, msgContent.toString(), DingTalkLogEnum.DATA_TRANS_SUMMARY.getValue());
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(dbData.getSatelliteId())), dingMsg);
        log.info("数传#{}，钉钉信息已生成...并推送至MQ", dataTransmissionId);
        return CommonResponse.success();
    }
}
