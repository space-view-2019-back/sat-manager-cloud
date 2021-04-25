package com.ht.cloud.controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import com.alibaba.fastjson.JSONObject;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.RegexUtil;

import cn.hutool.core.collection.CollectionUtil;

/**
 * 测控计划Controller
 */

@Controller
@RequestMapping("/planInstruction")
public class TelemetryPlanInstructionController {
	
    @Autowired
    private IRTelemetryPlanInstructionService planInstructionService;

    /**
     * 获取测控圈次对应的上注指令
     */
    @ResponseBody
    @RequestMapping("/getInstructionsByPlanId")
    public CommonResponse<List<RTelemetryPlanInstruction>> getInstructionsByPlanId(Long planId) {
        List<RTelemetryPlanInstruction> list = planInstructionService.lambdaQuery()
                .eq(RTelemetryPlanInstruction::getTelemetryPlanId, planId)
                .orderByAsc(RTelemetryPlanInstruction::getSort).list();
        return CommonResponse.success(list);
    }

    /**
     * 批量创建测控圈次
     */
    @ResponseBody
    @RequestMapping("/saveInstructionsBatch")
    public CommonResponse<Object> saveInstructionsBatch(Long planId, String instructionsJson) {
        if (planId == null) {
            return CommonResponse.validateError("指令所绑定圈次ID为空！");
        }
        /* 获取本圈次所有指令 */
        List<RTelemetryPlanInstruction> instructionList = planInstructionService.lambdaQuery()
                .eq(RTelemetryPlanInstruction::getTelemetryPlanId, planId).list();
        /* 判断本圈次是否存在已上注指令 */
        long count = instructionList.stream().filter(e -> e.getStatus() != 0).count();
        if (count > 0) {
            return CommonResponse.validateError("本圈次存在进行上注操作指令，无法圈次指令！");
        }
        /* 筛选出数传任务指令，防止重复添加 */
        List<RTelemetryPlanInstruction> allInsList = new ArrayList<>(); // 最后入库的指令List
        List<RTelemetryPlanInstruction> transmissionInsList = instructionList.stream().filter(e ->
                e.getDataTransmissionTaskId() != null && Integer.valueOf(1).equals(e.getInstructionType()))
                .collect(Collectors.toList()); // 原已入库数传指令
        List<String> transmissionInsContentList = new ArrayList<>();
        if (CollectionUtil.isNotEmpty(transmissionInsList)) {
            transmissionInsContentList = transmissionInsList.stream()
                    .map(RTelemetryPlanInstruction::getRawContent).collect(Collectors.toList());
        }

        List<RTelemetryPlanInstruction> planInstructions = JSONObject.parseArray(instructionsJson, RTelemetryPlanInstruction.class);
        Iterator<RTelemetryPlanInstruction> insIterator = planInstructions.iterator();
        while (insIterator.hasNext()) {
            RTelemetryPlanInstruction instruction = insIterator.next();
            if (transmissionInsContentList.contains(instruction.getRawContent())) {
                insIterator.remove();
                continue;
            }
            String description = instruction.getDescription();// 指令描述
            LocalDateTime execTime = null;
            Matcher startTimeMatcher1 = RegexUtil.getMatcherByRegAndData("\\d{4}/\\d{2}/\\d{2} \\d{2}:\\d{2}:\\d{2}", description);
            if (startTimeMatcher1.find()) {
                String time = startTimeMatcher1.group();
                execTime = DateUtil.toLocalDateTime(time, "yyyy/MM/dd HH:mm:ss");
            }
            Matcher startTimeMatcher2 = RegexUtil.getMatcherByRegAndData("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}", description);
            if (startTimeMatcher2.find()) {
                String time = startTimeMatcher2.group();
                execTime = DateUtil.toLocalDateTime(time, "yyyy-MM-dd HH:mm:ss");
            }
            Integer type = null;
            if (description.contains("指令块")) {
                type = 3;
            } else if (description.contains("数据块")) {
                type = 4;
            }
            instruction.setType(type);
            instruction.setStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
            instruction.setTelemetryPlanId(planId);
            instruction.setExecTime(execTime);
            instruction.setUpdateTime(LocalDateTime.now());
        }
        allInsList.addAll(planInstructions);
        allInsList.addAll(transmissionInsList);
        /* 对插入指令List按execTime排序再入库 */
        allInsList = allInsList.stream()
                .sorted(Comparator.comparing(RTelemetryPlanInstruction::getExecTime, Comparator.nullsLast(LocalDateTime::compareTo)))
                .collect(Collectors.toList());
        for (int i = 0, len = allInsList.size(); i < len; i++) {
            allInsList.get(i).setSort(i);
        }
        /* 删除本圈次指令 */
        planInstructionService.lambdaUpdate().eq(RTelemetryPlanInstruction::getTelemetryPlanId, planId).remove();
        planInstructionService.saveBatch(allInsList);

        return CommonResponse.success();
    }
}