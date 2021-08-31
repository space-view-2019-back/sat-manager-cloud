package com.ht.cloud.controller;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.service.feign.SatInstructionFeignService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.DataTransmissionTaskVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-08-26
 **/

@Controller
@Slf4j
@RequestMapping("/dataTransmissionTask")
public class DataTransmissionTaskController {
    @Autowired
    private IBTelemetryPlanService telemetryPlanService;

    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;

    @Autowired
    private SatInstructionFeignService satInstructionFeignService;

    @Autowired
    private IRTelemetryPlanInstructionService telemetryPlanInstructionService;

    @ResponseBody
    @PostMapping("/saveBatch")
    public CommonResponse<?> saveBatch(@RequestBody List<DataTransmissionTaskVo> transmissionTaskVoList) {
        System.out.println(transmissionTaskVoList);

        List<BDataTransmissionTask> dataTransmissionTasks = new ArrayList<>();
        List<RTelemetryPlanInstruction> telemetryPlanInstructions = new ArrayList<>();
        for (DataTransmissionTaskVo taskVo : transmissionTaskVoList) {
            LocalDateTime scheduledStartTime = taskVo.getScheduledStartTime();
            LocalDateTime scheduledEndTime = taskVo.getScheduledEndTime();
            Long satelliteId = taskVo.getSatelliteId();
            Long telemetryPlanId = taskVo.getTelemetryPlanId();
            Long templateId = taskVo.getTemplateId();
            String templateOptionsJson = JacksonUtil.toJsonString(taskVo.getTemplateOptions());

            /* 构建数传任务对象 */
            BDataTransmissionTask task = new BDataTransmissionTask();
            long taskId = IdUtil.getSnowflake(1, 1).nextId();
            task.setId(taskId);
            task.setScheduledStartTime(scheduledStartTime);
            task.setScheduledEndTime(scheduledEndTime);
            task.setScheduledDuration((int) Duration.between(scheduledStartTime, scheduledEndTime).getSeconds());
            task.setMaxElevation(taskVo.getMaxElevation());
            task.setMinElevation(taskVo.getMinElevation());
            task.setInstructionConfig(templateOptionsJson);
            task.setInstructionTemplateId(templateId);
            task.setDescription("任务规划创建的数传任务");
            task.setInstructionSendFlag(0);
            task.setTelemetryPlanId(telemetryPlanId);
            task.setStationId(taskVo.getStationId());
            task.setSatelliteId(satelliteId);
            task.setUpdateTime(LocalDateTime.now());
            dataTransmissionTasks.add(task);

            /* 校验对应测控圈次是否存在 */
            BTelemetryPlan telemetryPlan = this.telemetryPlanService.getById(telemetryPlanId);
            if (ObjectUtil.isEmpty(telemetryPlan)) {
                return CommonResponse.error("不存在的测控圈次id：" + telemetryPlanId);
            }

            /* 生成数传指令 */
            LocalDateTime templateStartTime = taskVo.getTemplateStartTime();
            LocalDateTime templateEndTime = taskVo.getTemplateEndTime();
            CommonResponse<Object> response = this.satInstructionFeignService.generateTemplateInstruction(
                    satelliteId, templateId
                    , DateUtil.formatByDefault(templateStartTime), DateUtil.formatByDefault(templateEndTime)
                    , templateOptionsJson);
            if (!response.isStatus()) {
                return CommonResponse.error("数传任务指令生成失败，原因为：" + response.getMsg());
            }

            /* 添加指令到测控圈次指令表中 */
            List<String> instructionList = (List<String>) response.getInfo();
            List<LinkedHashMap<String, Object>> instructionTemplates = (List<LinkedHashMap<String, Object>>) this.satInstructionFeignService.getInstructionTemplateDetails(satelliteId, 1).getInfo();
            LinkedHashMap<String, Object> instructionTemplate = instructionTemplates.stream().filter(e -> e.get("id").equals(templateId.toString())).findFirst().get();
            List<LinkedHashMap<String, Object>> blockCategoryList = (List<LinkedHashMap<String, Object>>) instructionTemplate.get("blockCategoryList");
            for (int i = 0, size = instructionList.size(); i < size; i++) {
                LinkedHashMap blockCategory = blockCategoryList.get(i);
                /* 获取指令类型 */
                Integer type = (Integer) blockCategory.get("type");
                Integer insType = null;
                if (type == 1) {
                    insType = 4;
                } else if (type == 2) {
                    insType = 3;
                }
                /* 构建圈次指令对象 */
                RTelemetryPlanInstruction planInstruction = new RTelemetryPlanInstruction();
                planInstruction.setInstructionType(insType);
                planInstruction.setContent(instructionList.get(i));
                planInstruction.setSort(i + 1);
                planInstruction.setDescription((String) blockCategory.get("name"));
                planInstruction.setSendStatus(0);
                planInstruction.setInsertTime(LocalDateTime.now());
                planInstruction.setUpdateTime(LocalDateTime.now());
                planInstruction.setTelemetryPlanId(telemetryPlanId);
                planInstruction.setTaskType(1);
                planInstruction.setTaskId(taskId);
                planInstruction.setSendType(1);
                planInstruction.setInstructionSendType(1);
                telemetryPlanInstructions.add(planInstruction);
            }
        }

        /* 数传任务及数传任务指令入库 */
        this.dataTransmissionTaskService.saveBatch(dataTransmissionTasks);
        this.telemetryPlanInstructionService.saveBatch(telemetryPlanInstructions);
        return CommonResponse.success();
    }
}
