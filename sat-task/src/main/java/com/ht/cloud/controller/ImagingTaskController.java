package com.ht.cloud.controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BImagingTask;
import com.ht.cloud.entity.BInstructionTemplate;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.TaskTypeEnum;
import com.ht.cloud.service.IBImagingTaskService;
import com.ht.cloud.service.IBInstructionTemplateService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.service.ISUserService;
import com.ht.cloud.service.feign.SatInstructionFeignService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.ImagingTaskVo;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;

/**
 * @program: sat-manager-cloud
 * @description: 成像任务Controller
 * @author: JiachengLai
 * @create: 2021-09-16
 **/
@RestController
@RequestMapping("/imagingTask")
public class ImagingTaskController {
    @Autowired
    private IBTelemetryPlanService telemetryPlanService;

    @Autowired
    private SatInstructionFeignService satInstructionFeignService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IBImagingTaskService imagingTaskService;

    @Autowired
    private IRTelemetryPlanInstructionService telemetryPlanInstructionService;

    @Autowired
    private ISUserService userService;

    @Autowired
    private IBInstructionTemplateService instructionTemplateService;

    /**
     * 批量保存成像任务
     *
     * @param imagingTaskVoList 成像任务List
     */
    @ResponseBody
    @PostMapping("/saveBatch")
    public CommonResponse<?> saveBatch(@RequestBody List<ImagingTaskVo> imagingTaskVoList) {
        List<BImagingTask> imagingTasks = new ArrayList<>();
        List<RTelemetryPlanInstruction> telemetryPlanInstructions = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (ImagingTaskVo taskVo : imagingTaskVoList) {
            LocalDateTime scheduledStartTime = taskVo.getScheduledStartTime();
            LocalDateTime scheduledEndTime = taskVo.getScheduledEndTime();
            Long satelliteId = taskVo.getSatelliteId();
            BSatellite satellite = satelliteService.getById(satelliteId);
            Long telemetryPlanId = taskVo.getTelemetryPlanId();
            Boolean isNeedInstruction = taskVo.getIsNeedInstruction();
            Long templateId = taskVo.getTemplateId();
            Map<String, String> templateOptions = taskVo.getTemplateOptions();
            String templateOptionsJson = CollectionUtil.isNotEmpty(templateOptions) ? JacksonUtil.toJsonString(templateOptions) : "";
            Double rollAngle = taskVo.getRollAngle();
            Double headingAngle = taskVo.getHeadingAngle();
            Double pitchAngle = taskVo.getPitchAngle();

            /* 构建成像任务对象 */
            String taskCode = String.format("%s_%s", satellite.getEnName(), DateUtil.format(scheduledStartTime, "yyMMddHHmm"));
            BImagingTask task = new BImagingTask();
            long taskId = IdUtil.getSnowflake(1, 1).nextId();
            task.setId(taskId);
            task.setType(taskVo.getType());
            task.setCode(taskCode);
            task.setDemandId(taskVo.getDemandId());
            task.setScheduledStartTime(scheduledStartTime);
            task.setScheduledEndTime(scheduledEndTime);
            task.setActualStartTime(taskVo.getActualStartTime());
            task.setActualEndTime(taskVo.getActualEndTime());
            task.setDescription(taskVo.getDescription());
            task.setTemplateId(templateId);
            task.setTemplateConfig(templateOptionsJson);
            task.setInstructionFlag(0);
            task.setTelemetryPlanId(telemetryPlanId);
            task.setSatelliteId(satelliteId);
            task.setCreateTime(now);
            task.setUpdateTime(now);
            task.setRollAngle(rollAngle);
            task.setHeadingAngle(headingAngle);
            task.setPitchAngle(pitchAngle);
            imagingTasks.add(task);

            /* 校验对应测控圈次是否存在 */
            BTelemetryPlan telemetryPlan = this.telemetryPlanService.getById(telemetryPlanId);
            if (ObjectUtil.isEmpty(telemetryPlan)) {
                continue;
            }

            /* 生成成像指令 */
            if (!isNeedInstruction) {
                continue;
            }
            CommonResponse<Object> response = this.satInstructionFeignService.generateTemplateInstruction(
                    satelliteId, templateId
                    , DateUtil.formatByDefault(scheduledStartTime), DateUtil.formatByDefault(scheduledEndTime)
                    , templateOptionsJson);
            if (!response.isStatus()) {
                return CommonResponse.error("成像任务指令生成失败，原因为：" + response.getMsg());
            }

            /* 添加指令到测控圈次指令表中 */
            List<String> instructionList = (List<String>) response.getInfo();
            List<LinkedHashMap<String, Object>> instructionTemplates = (List<LinkedHashMap<String, Object>>) this.satInstructionFeignService.getInstructionTemplateDetails(satelliteId, 2).getInfo();
            LinkedHashMap<String, Object> instructionTemplate = instructionTemplates.stream().filter(e -> e.get("id").equals(templateId.toString())).findFirst().get();
            List<LinkedHashMap<String, Object>> blockCategoryList = (List<LinkedHashMap<String, Object>>) instructionTemplate.get("blockCategoryList");
            for (int i = 0, size = instructionList.size(); i < size; i++) {
                LinkedHashMap<String, Object> blockCategory = blockCategoryList.get(i);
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
                planInstruction.setDescription(String.format("%s成像任务_%s", taskCode, blockCategory.get("name")));
                planInstruction.setSendStatus(0);
                planInstruction.setInsertTime(now);
                planInstruction.setUpdateTime(now);
                planInstruction.setTelemetryPlanId(telemetryPlanId);
                planInstruction.setTaskType(TaskTypeEnum.IMAGING_TASK.getType());
                planInstruction.setTaskId(taskId);
                planInstruction.setSendType(1);
                planInstruction.setInstructionSendType(1);
                telemetryPlanInstructions.add(planInstruction);
            }
        }

        /* 成像任务及成像任务指令入库 */
        this.imagingTaskService.saveBatch(imagingTasks);
        this.telemetryPlanInstructionService.saveBatch(telemetryPlanInstructions);
        return CommonResponse.success();
    }

    /**
     * 更新成像任务
     *
     * @param taskVo 成像任务List
     */
    @ResponseBody
    @PostMapping("/update")
    public CommonResponse<?> update(@RequestBody ImagingTaskVo taskVo) {
        Long taskId = taskVo.getId();
        BImagingTask originTask = this.imagingTaskService.getById(taskId);

        /* 获取任务对应的卫星 */
        Long satelliteId = taskVo.getSatelliteId();
        BSatellite satellite = satelliteService.getById(satelliteId);

        /* 更新任务数据 */
        LocalDateTime now = LocalDateTime.now();
        Long telemetryPlanId = taskVo.getTelemetryPlanId();
        LocalDateTime scheduledStartTime = taskVo.getScheduledStartTime();
        LocalDateTime scheduledEndTime = taskVo.getScheduledEndTime();
        Long templateId = taskVo.getTemplateId();
        Map<String, String> templateOptions = taskVo.getTemplateOptions();
        String templateOptionsJson = CollectionUtil.isNotEmpty(templateOptions) ? JacksonUtil.toJsonString(templateOptions) : "";
        originTask.setType(taskVo.getType());
        originTask.setScheduledEndTime(scheduledStartTime);
        originTask.setScheduledEndTime(scheduledEndTime);
        originTask.setDescription(taskVo.getDescription());
        originTask.setTemplateId(templateId);
        originTask.setTemplateConfig(templateOptionsJson);
        originTask.setTelemetryPlanId(telemetryPlanId);
        originTask.setRollAngle(taskVo.getRollAngle());
        originTask.setHeadingAngle(taskVo.getHeadingAngle());
        originTask.setPitchAngle(taskVo.getPitchAngle());
        originTask.setUpdateTime(now);
        String taskCode = String.format("%s_%s", satellite.getEnName(), DateUtil.format(scheduledStartTime, "yyMMddHHmm"));
        originTask.setCode(taskCode);
        List<RTelemetryPlanInstruction> telemetryPlanInstructions = new ArrayList<>();

        /* 校验对应测控圈次是否存在 */
        if (ObjectUtil.isEmpty(telemetryPlanId)) {
            return CommonResponse.success();
        }

        BTelemetryPlan telemetryPlan = this.telemetryPlanService.getById(telemetryPlanId);
        if (ObjectUtil.isEmpty(telemetryPlan)) {
            return CommonResponse.error("数传任务对应的测控圈次不存在！");
        }

        /* 生成成像指令 */
        Boolean isNeedInstruction = taskVo.getIsNeedInstruction();
        if (!isNeedInstruction) {
            /* 移除原来的成像指令 */
            this.telemetryPlanInstructionService.lambdaUpdate()
                    .eq(RTelemetryPlanInstruction::getTaskType, 2)
                    .eq(RTelemetryPlanInstruction::getTaskId, taskId)
                    .remove();
            CommonResponse.success();
        }

        CommonResponse<Object> response = this.satInstructionFeignService.generateTemplateInstruction(
                satelliteId, templateId
                , DateUtil.formatByDefault(scheduledStartTime), DateUtil.formatByDefault(scheduledEndTime)
                , templateOptionsJson);
        if (!response.isStatus()) {
            return CommonResponse.error("成像任务指令生成失败，原因为：" + response.getMsg());
        }

        /* 添加指令到测控圈次指令表中 */
        List<String> instructionList = (List<String>) response.getInfo();
        List<LinkedHashMap<String, Object>> instructionTemplates = (List<LinkedHashMap<String, Object>>) this.satInstructionFeignService.getInstructionTemplateDetails(satelliteId, 2).getInfo();
        LinkedHashMap<String, Object> instructionTemplate = instructionTemplates.stream().filter(e -> e.get("id").equals(templateId.toString())).findFirst().get();
        List<LinkedHashMap<String, Object>> blockCategoryList = (List<LinkedHashMap<String, Object>>) instructionTemplate.get("blockCategoryList");
        for (int i = 0, size = instructionList.size(); i < size; i++) {
            LinkedHashMap<String, Object> blockCategory = blockCategoryList.get(i);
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
            planInstruction.setDescription(String.format("%s成像任务_%s", taskCode, blockCategory.get("name")));
            planInstruction.setSendStatus(0);
            planInstruction.setInsertTime(now);
            planInstruction.setUpdateTime(now);
            planInstruction.setTelemetryPlanId(telemetryPlanId);
            planInstruction.setTaskType(TaskTypeEnum.IMAGING_TASK.getType());
            planInstruction.setTaskId(taskId);
            planInstruction.setSendType(1);
            planInstruction.setInstructionSendType(1);
            telemetryPlanInstructions.add(planInstruction);
        }

        /* 成像任务及成像任务指令入库 */
        this.imagingTaskService.updateById(originTask);
        this.telemetryPlanInstructionService.saveBatch(telemetryPlanInstructions);
        return CommonResponse.success();
    }

    /**
     * 删除成像任务圈次
     *
     * @param taskId b_imaging_task表id
     */
    @PostMapping("/delete")
    public CommonResponse<?> delete(Long taskId) {
        /* 再删除对应的任务指令 */
        boolean isRemoveIns = this.telemetryPlanInstructionService.lambdaUpdate().eq(RTelemetryPlanInstruction::getTaskId, taskId).remove();

        /* 先删除对应的数传任务 */
        boolean isRemoveTask = this.imagingTaskService.removeById(taskId);

        return CommonResponse.success();
    }

    @PostMapping("/listPaging")
    public CommonResponse<?> listPaging(@RequestBody ImagingTaskVo taskVo) {
        /* 参数校验 */
        Long satelliteId = taskVo.getSatelliteId();
        Page<BImagingTask> page = taskVo.getPage();
        if (ObjectUtil.isEmpty(satelliteId)) {
            return CommonResponse.error("传入的卫星ID为空！");
        }
        if (ObjectUtil.isEmpty(page)) {
            return CommonResponse.error("未传入分页条件！");
        }

        /* 构建条件构造器 */
        LocalDateTime scheduledStartTime = taskVo.getScheduledStartTime();
        LocalDateTime scheduledEndTime = taskVo.getScheduledEndTime();

        LambdaQueryWrapper<BImagingTask> wrapper = Wrappers.lambdaQuery(BImagingTask.class);
        wrapper.eq(BImagingTask::getSatelliteId, satelliteId)
                .ge(ObjectUtil.isNotEmpty(scheduledStartTime), BImagingTask::getScheduledStartTime, scheduledStartTime)
                .le(ObjectUtil.isNotEmpty(scheduledEndTime), BImagingTask::getScheduledEndTime, scheduledEndTime)
                .orderByDesc(BImagingTask::getScheduledStartTime);

        /* 分页查询 */
        IPage<BImagingTask> taskPage = this.imagingTaskService.listPaging(page, wrapper);

        /* 设置任务其他相关信息 */
        Map<Long, String> idNicknameMap = this.userService.list().stream().collect(Collectors.toMap(SUser::getId, SUser::getNickname));
        Map<Long, String> idTemplateNameMap = this.instructionTemplateService.list().stream().collect(Collectors.toMap(BInstructionTemplate::getId, BInstructionTemplate::getName));
        List<BImagingTask> records = taskPage.getRecords();
        records.forEach(record -> {
            /* 设置测控圈次值班人员 */
            BTelemetryPlan telemetryPlan = record.getTelemetryPlan();
            if (ObjectUtil.isNotNull(telemetryPlan)) {
                Long caretakerUserId = telemetryPlan.getCaretakerUserId();
                if (ObjectUtil.isNotNull(caretakerUserId)) {
                    String nickname = idNicknameMap.get(caretakerUserId);
                    telemetryPlan.setCaretakerUserName(nickname);
                }
            }

            /* 设置指令模板名称 */
            Long instructionTemplateId = record.getTemplateId();
            if (ObjectUtil.isNotNull(instructionTemplateId)) {
                record.setTemplateName(idTemplateNameMap.get(instructionTemplateId));
            }
        });
        return CommonResponse.success(taskPage);
    }
}
