package com.ht.cloud.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import com.ht.cloud.service.ISTelemetryPlanInstructionLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-30
 **/

@RestController
@RequestMapping("/instructionLog")
public class InstructionLogController {

    @Autowired
    private ISTelemetryPlanInstructionLogService instructionLogService;

    /**
     * 查询指令日志（指令日志中包含指令信息）
     *
     * @param satelliteId 卫星ID
     * @param startTime   查询开始星时
     * @param endTime     查询结束星时
     * @return 指令日志List
     */
    @RequestMapping(value = "/query")
    public CommonResponse<List<STelemetryPlanInstructionLog>> query(
            @RequestParam("satelliteId") Long satelliteId,
            @RequestParam("startTime") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
            @RequestParam("endTime") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime) {
        LambdaQueryWrapper<STelemetryPlanInstructionLog> instructionLogWrapper = Wrappers.lambdaQuery();
        instructionLogWrapper.between(STelemetryPlanInstructionLog::getSatelliteTime, startTime, endTime)
                .eq(STelemetryPlanInstructionLog::getSatelliteId, satelliteId)
                .orderByAsc(STelemetryPlanInstructionLog::getSatelliteTime);
        List<STelemetryPlanInstructionLog> instructionLogList = instructionLogService.listWithInstruction(instructionLogWrapper);
        return CommonResponse.success(instructionLogList);
    }
}
