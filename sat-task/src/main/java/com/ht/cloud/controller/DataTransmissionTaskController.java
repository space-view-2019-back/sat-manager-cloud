package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.*;
import com.ht.cloud.service.*;
import com.ht.cloud.service.feign.SatInstructionFeignService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.DataTransmissionTaskVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-08-26
 **/

@RestController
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

    @Autowired
    private IBProviderService providerService;

    @Autowired
    private ISUserService userService;

    @Autowired
    private IBInstructionTemplateService instructionTemplateService;

    /**
     * 批量保存数传任务
     *
     * @param transmissionTaskVoList 数传任务List
     */
    @ResponseBody
    @PostMapping("/saveBatch")
    public CommonResponse<?> saveBatch(@RequestBody List<DataTransmissionTaskVo> transmissionTaskVoList) {
        List<BDataTransmissionTask> dataTransmissionTasks = new ArrayList<>();
        List<RTelemetryPlanInstruction> telemetryPlanInstructions = new ArrayList<>();
        for (DataTransmissionTaskVo taskVo : transmissionTaskVoList) {
            Long id = taskVo.getId();
            LocalDateTime scheduledStartTime = taskVo.getScheduledStartTime();
            LocalDateTime scheduledEndTime = taskVo.getScheduledEndTime();
            Long satelliteId = taskVo.getSatelliteId();
            Long telemetryPlanId = taskVo.getTelemetryPlanId();
            Boolean isNeedInstruction = taskVo.getIsNeedInstruction();
            Long templateId = taskVo.getTemplateId();
            Map<String, String> templateOptions = taskVo.getTemplateOptions();
            String templateOptionsJson = CollectionUtil.isNotEmpty(templateOptions) ? JacksonUtil.toJsonString(templateOptions) : null;

            /* 若为已存在的数传任务则删除历史数据 */
            if (ObjectUtil.isNotNull(id)) {
                this.delete(id);
            }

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
            task.setDescription(taskVo.getDescription());
            task.setInstructionSendFlag(0);
            task.setDatFileParseFlag(0);
            task.setTelemetryPlanId(telemetryPlanId);
            task.setStationId(taskVo.getStationId());
            task.setSatelliteId(satelliteId);
            task.setCreateTime(LocalDateTime.now());
            task.setUpdateTime(LocalDateTime.now());
            dataTransmissionTasks.add(task);

            /* 校验对应测控圈次是否存在 */
            BTelemetryPlan telemetryPlan = this.telemetryPlanService.getById(telemetryPlanId);
            if (ObjectUtil.isEmpty(telemetryPlan)) {
                continue;
            }

            /* 生成数传指令 */
            if (!isNeedInstruction) {
                continue;
            }
            CommonResponse<Object> response = this.satInstructionFeignService.generateTemplateInstruction(
                    satelliteId, templateId
                    , DateUtil.formatByDefault(scheduledStartTime), DateUtil.formatByDefault(scheduledEndTime)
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

    /**
     * 删除数传任务圈次
     *
     * @param taskId b_data_transmission_task表id
     */
    @ResponseBody
    @PostMapping("/delete")
    public CommonResponse<?> delete(Long taskId) {
        /* 再删除对应的任务指令 */
        boolean isRemoveIns = this.telemetryPlanInstructionService.lambdaUpdate().eq(RTelemetryPlanInstruction::getTaskId, taskId).remove();

        /* 先删除对应的数传任务 */
        boolean isRemoveTask = this.dataTransmissionTaskService.removeById(taskId);

        return CommonResponse.success();
    }

    /**
     * 展示数传任务圈次（分页）
     *
     * @param taskVo 查询条件
     */
    @ResponseBody
    @PostMapping("/listPaging")
    public CommonResponse<?> listPaging(@RequestBody DataTransmissionTaskVo taskVo) {
        /* 参数校验 */
        Long satelliteId = taskVo.getSatelliteId();
        Page<BDataTransmissionTask> page = taskVo.getPage();
        if (ObjectUtil.isEmpty(satelliteId)) {
            return CommonResponse.error("传入的卫星ID为空！");
        }
        if (ObjectUtil.isEmpty(page)) {
            return CommonResponse.error("未传入分页条件！");
        }

        /* 构建条件构造器 */
        LocalDateTime scheduledStartTime = taskVo.getScheduledStartTime();
        LocalDateTime scheduledEndTime = taskVo.getScheduledEndTime();

        LambdaQueryWrapper<BDataTransmissionTask> wrapper = Wrappers.lambdaQuery(BDataTransmissionTask.class);
        wrapper.eq(BDataTransmissionTask::getSatelliteId, satelliteId)
                .ge(ObjectUtil.isNotEmpty(scheduledStartTime), BDataTransmissionTask::getScheduledStartTime, scheduledStartTime)
                .le(ObjectUtil.isNotEmpty(scheduledEndTime), BDataTransmissionTask::getScheduledEndTime, scheduledEndTime)
                .orderByDesc(BDataTransmissionTask::getScheduledStartTime);

        /* 分页查询 */
        IPage<BDataTransmissionTask> taskPage = this.dataTransmissionTaskService.listPaging(page, wrapper);

        /* 设置地面站运营商 */
        List<BDataTransmissionTask> records = taskPage.getRecords();
        if (CollectionUtil.isNotEmpty(records)) {
            Map<Long, BProvider> IdBProviderMap = this.providerService.list().stream().collect(Collectors.toMap(BProvider::getId, e -> e));
            Map<Long, String> idNicknameMap = this.userService.list().stream().collect(Collectors.toMap(SUser::getId, SUser::getNickname));
            Map<Long, String> idTemplateNameMap = this.instructionTemplateService.list().stream().collect(Collectors.toMap(BInstructionTemplate::getId, BInstructionTemplate::getName));

            List<Long> taskIds = records.stream().map(BDataTransmissionTask::getId).collect(Collectors.toList());
            Map<Long, List<RTelemetryPlanInstruction>> idPlanInsListMap = this.telemetryPlanInstructionService.lambdaQuery()
                    .eq(RTelemetryPlanInstruction::getTaskType, 1)
                    .in(RTelemetryPlanInstruction::getTaskId, taskIds)
                    .list()
                    .stream().collect(Collectors.groupingBy(RTelemetryPlanInstruction::getTaskId));
            records.forEach(record -> {
                /* 设置数传任务指令 */
                List<RTelemetryPlanInstruction> planInstructions = idPlanInsListMap.get(record.getId());
                record.setPlanInstructions(planInstructions);

                /* 设置地面站运营商 */
                BStation station = record.getStation();
                if (ObjectUtil.isNotNull(station)) {
                    Long providerId = station.getProviderId();
                    record.setProvider(IdBProviderMap.get(providerId));
                }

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
                Long instructionTemplateId = record.getInstructionTemplateId();
                if (ObjectUtil.isNotNull(instructionTemplateId)) {
                    record.setInstructionTemplateName(idTemplateNameMap.get(instructionTemplateId));
                }
            });
        }

        return CommonResponse.success(taskPage);
    }
}
