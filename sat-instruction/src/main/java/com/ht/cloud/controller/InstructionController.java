package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BInstruction;
import com.ht.cloud.service.IBInstructionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-25
 **/

@Slf4j
@RestController
@RequestMapping("/instruction")
public class InstructionController {
    @Autowired
    private IBInstructionService instructionService;

    /**
     * 指令发送开始
     *
     * @parma telemetryPlanId 测控圈次ID
     */
    @RequestMapping(value = "/startInsSending")
    public void startInsSending(Long telemetryPlanId) {

    }

    /**
     * 指令发送暂停
     *
     * @parma telemetryPlanId 测控圈次ID
     */
    @RequestMapping(value = "/suspendInsSending")
    public void suspendInsSending(Long telemetryPlanId) {

    }

    /**
     * 指令发送继续
     *
     * @parma telemetryPlanId 测控圈次ID
     */
    @RequestMapping(value = "/resumeInsSending")
    public void resumeInsSending(Long telemetryPlanId) {

    }

    /**
     * 指令发送中止
     *
     * @parma telemetryPlanId 测控圈次ID
     */
    @RequestMapping(value = "/stopInsSending")
    public void stopInsSending(Long telemetryPlanId) {

    }

    /**
     * 根据卫星ID查询可用的指令分组
     *
     * @param satelliteID
     * @return
     */
    @RequestMapping(value = "/queryInsGroupBySatId")
    public CommonResponse queryInsGroupBySatId(Long satelliteID) {
        Map<String, List<BInstruction>> insMap = instructionService.lambdaQuery().
                eq(BInstruction::getSatelliteId, satelliteID).
                eq(BInstruction::getIsDisable, false).
                orderByAsc(BInstruction::getCategory).
                list().stream().collect(Collectors.groupingBy(BInstruction::getCategory));
        return CommonResponse.success(insMap);
    }
}
