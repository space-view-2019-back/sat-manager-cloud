package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.collection.CollectionUtil;
import com.alibaba.fastjson.JSONObject;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.entity.RTelemetryPlanInstruction;
import com.ht.cloud.model.enums.InstructionStatusEnum;
import com.ht.cloud.model.enums.InstructionTypeEnum;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.utils.ExtendedStpUtil;
import com.ht.cloud.utils.RegexUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

/**
 * 测控计划Controller
 */

@Controller
@RequestMapping("/planInstruction")
public class TelemetryPlanInstructionController {
    @Autowired
    private IRTelemetryPlanInstructionService planInstructionService;
    @Autowired
    private UserController userController;

    /**
     * 获取测控圈次对应的上注指令
     */
    @ResponseBody
    @RequestMapping("/getInstructionsByPlanId")
    @SaCheckPermission(value = "taskManagement:display")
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
    @SaCheckPermission(value = "taskManagement:manage")
    public CommonResponse<Object> saveInstructionsBatch(HttpServletRequest request, Long planId, String instructionsJson) {
        if (planId == null) {
            return CommonResponse.validateError("指令所绑定圈次ID为空！");
        }
        /* 获取本圈次所有指令 */
        List<RTelemetryPlanInstruction> instructionList = planInstructionService.lambdaQuery()
                .eq(RTelemetryPlanInstruction::getTelemetryPlanId, planId)
//                .eq(RTelemetryPlanInstruction::getInstructionType, InstructionContentTypeEnum.DATA_TRANSMISSION_INSTRUCTION.getStatus())
                .list();
        /* 判断本圈次是否存在已上注指令 */
        long count = instructionList.stream().filter(e -> e.getSendStatus() != 0).count();
        if (count > 0) {
            return CommonResponse.validateError("本圈次存在进行上注操作指令，无法圈次指令！");
        }
        /* 筛选出数传任务指令，防止重复添加 */
        List<RTelemetryPlanInstruction> allInsList = new ArrayList<>(); // 最后入库的指令List
        List<RTelemetryPlanInstruction> transmissionInsList = instructionList.stream().filter(e ->
                        e.getTelemetryPlanId() != null && Integer.valueOf(1).equals(e.getInstructionType()))
                .collect(Collectors.toList()); // 原已入库数传指令
        List<String> transmissionInsContentList = new ArrayList<>();
        if (CollectionUtil.isNotEmpty(transmissionInsList)) {
            transmissionInsContentList = transmissionInsList.stream()
                    .map(RTelemetryPlanInstruction::getContent).collect(Collectors.toList());
        }

        List<RTelemetryPlanInstruction> planInstructions = JSONObject.parseArray(instructionsJson, RTelemetryPlanInstruction.class);
        Iterator<RTelemetryPlanInstruction> insIterator = planInstructions.iterator();
        while (insIterator.hasNext()) {
            RTelemetryPlanInstruction instruction = insIterator.next();
            String description = instruction.getDescription();// 指令描述
            Matcher startTimeMatcher1 = RegexUtil.getMatcher("\\d{4}/\\d{2}/\\d{2} \\d{2}:\\d{2}:\\d{2}", description);
            if (startTimeMatcher1.find()) {
                String time = startTimeMatcher1.group();
            }
            Matcher startTimeMatcher2 = RegexUtil.getMatcher("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}", description);
            if (startTimeMatcher2.find()) {
                String time = startTimeMatcher2.group();
            }
            InstructionTypeEnum type = null;
            if (description.contains("指令块")) {
                type = InstructionTypeEnum.PROGRAM_CONTROL_INSTRUCTION_BLOCK;
            } else if (description.contains("数据块")) {
                type = InstructionTypeEnum.PROGRAM_CONTROL_DATA_BLOCK;;
            }
            instruction.setInstructionType(type);
            instruction.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
            instruction.setTelemetryPlanId(planId);
            instruction.setUpdateTime(LocalDateTime.now());
            instruction.setInsertTime(LocalDateTime.now());
            instruction.setInsertUserId(userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId());
        }
        allInsList.addAll(planInstructions);
        allInsList.addAll(transmissionInsList);
        for (int i = 0, len = allInsList.size(); i < len; i++) {
            allInsList.get(i).setSort(i);
        }
        /* 删除本圈次指令 */
        planInstructionService.lambdaUpdate().eq(RTelemetryPlanInstruction::getTelemetryPlanId, planId).remove();
        planInstructionService.saveBatch(allInsList);

        return CommonResponse.success();
    }
}