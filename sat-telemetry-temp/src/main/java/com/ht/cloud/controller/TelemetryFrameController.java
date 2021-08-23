package com.ht.cloud.controller;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.FrameQualityData;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.factory.TelemetryFrameFactory;
import com.ht.cloud.service.IBFrameDataService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.ThreadUtil;

import cn.hutool.core.collection.CollectionUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat-manager-cloud
 * @description: 遥测帧相关Controller
 * @author: JiachengLai
 * @create: 2021-03-16
 **/

@Slf4j
@RestController
@RequestMapping("/telemetryFrame")
public class TelemetryFrameController {
    @Autowired
    private IBFrameDataService frameDataService;

    /**
     * 查询遥测帧信息
     *
     * @param satelliteId     卫星id
     * @param timeType        查询时间类型 1-星上时间 2-插入时间
     * @param searchTimeRange 查询时间范围
     */
    @ResponseBody
    @RequestMapping("/query")
    public CommonResponse<? extends Object> query(Long satelliteId, Integer timeType
            , @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime[] searchTimeRange) {
        if (satelliteId == null) {
            return CommonResponse.error("传入的satelliteId为空！");
        }
        if (!Arrays.asList(1, 2).contains(timeType)) {
            return CommonResponse.error("传入的TimeType值需为 1-星上时间 或 2-插入时间！");
        }
        if (searchTimeRange.length != 2) {
            return CommonResponse.error("传入的searchTimeRange不为一个时间范围！");
        }
        LambdaQueryChainWrapper<BFrameData> lambdaQuery = frameDataService.lambdaQuery();
        lambdaQuery.eq(BFrameData::getSatelliteId, satelliteId);
        if (timeType == 1) {
            lambdaQuery.between(BFrameData::getSatelliteTime, Timestamp.valueOf(searchTimeRange[0]), Timestamp.valueOf(searchTimeRange[1]));
        } else if (timeType == 2) {
            lambdaQuery.between(BFrameData::getInsertTime, Timestamp.valueOf(searchTimeRange[0]), Timestamp.valueOf(searchTimeRange[1]));
        }
        lambdaQuery.orderByAsc(BFrameData::getInsertTime);
        return CommonResponse.success(frameDataService.exueteQuery(lambdaQuery));
    }

    /**
     * 查询遥测帧质量信息
     *
     * @param telemetryPlanId 圈次id
     */
    @ResponseBody
    @RequestMapping("/queryFrameQualityData")
    public CommonResponse<?> query(Long satelliteId, Long telemetryPlanId) {
        if (telemetryPlanId == null) {
            return CommonResponse.error("传入的telemetryPlanId为空！");
        }
        if(telemetryPlanId> 0) {
            return CommonResponse.success(new ArrayList<>());
        }
        LambdaQueryChainWrapper<BFrameData> lambdaQuery = frameDataService.lambdaQuery().eq(BFrameData::getSatelliteId, satelliteId)
            .eq(BFrameData::getTelemetryPlanId, telemetryPlanId)
            .orderByAsc(BFrameData::getInsertTime);
        /* 根据圈次id查询遥测帧数据 */
        List<BFrameData> frameDataList = frameDataService.exueteQuery(lambdaQuery);
        if (CollectionUtil.isEmpty(frameDataList)) {
            return CommonResponse.success(new ArrayList<>());
        }
        /* 补全时间段内缺失时间 */
        Map<String, List<BFrameData>> insertTimeFrameDataList = frameDataList.stream()
                .collect(Collectors.groupingBy(e -> DateUtil.formatByDefault(e.getInsertTime())));
        List<FrameQualityData> resultList = new ArrayList<>();
        LocalDateTime firstOneTime = frameDataList.get(0).getInsertTime();
        LocalDateTime lastOneTime = frameDataList.get(frameDataList.size() - 1).getInsertTime();
        LocalDateTime currentTime = firstOneTime;

        while (currentTime.isBefore(lastOneTime)) {
            List<BFrameData> list = insertTimeFrameDataList.get(DateUtil.formatByDefault(currentTime));

            FrameQualityData frameQualityData = new FrameQualityData(currentTime, 0, 0, 0);
            if (CollectionUtil.isEmpty(list)) { /* 对应时间无遥测帧数据 */
                frameQualityData.addEmptyCount();
                resultList.add(frameQualityData);
            } else { /* 对应时间包含遥测帧数据 */
                for (BFrameData tempFrameData : list) {
                    if (tempFrameData.getIsValid()) {
                        frameQualityData.addRightCount();
                    } else {
                        frameQualityData.addWrongCount();
                    }
                }
                resultList.add(frameQualityData);
            }
            currentTime = currentTime.plusSeconds(1);
        }

        /*
         * let timeArr = []
         * let rightArr = []
         * let wrongArr = []
         * let emptyArr = []
         */
        Map<String, Object> echartsDataMap = new HashMap<>();
        List<String> timeList = new ArrayList<>();
        List<Integer> rightCountList = new ArrayList<>();
        List<Integer> wrongCountList = new ArrayList<>();
        List<Integer> emptyCountList = new ArrayList<>();
        resultList.forEach(item -> {
            timeList.add(DateUtil.formatByDefault(item.getCurrent()));
            rightCountList.add(item.getRightCount());
            wrongCountList.add(item.getWrongCount());
            emptyCountList.add(item.getEmptyCount());
        });
        echartsDataMap.put("timeList", timeList);
        echartsDataMap.put("rightCountList", rightCountList);
        echartsDataMap.put("wrongCountList", wrongCountList);
        echartsDataMap.put("emptyCountList", emptyCountList);

        return CommonResponse.success(echartsDataMap);
    }
    
    /**
     * 供应商+卫星+圈次ID 回放数据
     * @param providerId            供应商ID
     * @param satelliteId           卫星ID
     * @param telemetryPlanId       圈次ID
     * @param frameData             回放数据
     * @param interval              回放间隔
     * @return
     */
    @RequestMapping(value = "/replayTelemetry", method = RequestMethod.POST)
    public CommonResponse<Object> replayTelemetryOld(Long telemetryPlanId,Integer interval, Integer timeType,
        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime[] searchTimeRange) {

        LambdaQueryChainWrapper<BFrameData> lambdaQuery = frameDataService.lambdaQuery();
        if(null != telemetryPlanId) {
            lambdaQuery.eq(null != telemetryPlanId, BFrameData::getTelemetryPlanId, telemetryPlanId);
        }else {
            if (timeType == 1) {
                lambdaQuery.between(BFrameData::getSatelliteTime, Timestamp.valueOf(searchTimeRange[0]), Timestamp.valueOf(searchTimeRange[1]));
            } else if (timeType == 2) {
                lambdaQuery.between(BFrameData::getInsertTime, Timestamp.valueOf(searchTimeRange[0]), Timestamp.valueOf(searchTimeRange[1]));
            }
        }
        lambdaQuery.orderByAsc(BFrameData::getInsertTime);
        List<BFrameData> dataList = lambdaQuery.list();
        if(CollectionUtil.isEmpty(dataList)) {
            return CommonResponse.error("无对应遥测帧信息");
        }
        /* 开始回放 */
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            try {
                dataList.forEach((data)->{
                    TcpDataMessage tcpDataMessage = new TcpDataMessage(data.getSatelliteId(), data.getFrameData(), data.getTelemetryPlanId(), false);
                    try {
                        TelemetryFrameFactory.makeTelemetryFrame(tcpDataMessage).unpack();
                    } catch (Exception e) {
                        e.printStackTrace();
                        return;
                    }
                    ThreadUtil.safeSleep(interval);
                });
            } catch (Exception e) {
                log.error("数据回放遥测帧处理异常", e);
            }
        });
        return CommonResponse.success("正在回放遥测帧{}条 " + dataList.size());
    }
}
