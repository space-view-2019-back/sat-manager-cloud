package com.ht.cloud.controller;

import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.service.IBFrameDataService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Arrays;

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
            lambdaQuery.between(BFrameData::getSatelliteTime, searchTimeRange[0], searchTimeRange[1])
                    .orderByAsc(BFrameData::getSatelliteTime);
        } else if (timeType == 2) {
            lambdaQuery.between(BFrameData::getInsertTime, searchTimeRange[0], searchTimeRange[1])
                    .orderByAsc(BFrameData::getInsertTime);
        }

        return CommonResponse.success(lambdaQuery.list());
    }
}
