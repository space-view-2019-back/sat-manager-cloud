package com.ht.cloud.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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

}
