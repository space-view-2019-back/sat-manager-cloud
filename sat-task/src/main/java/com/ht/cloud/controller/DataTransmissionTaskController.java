package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.ZipUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.TaskTypeEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.service.feign.SatInstructionFeignService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.DataTransmissionTaskVo;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-08-26
 **/

@Slf4j
@RestController
@RequestMapping("/dataTransmissionTask")
public class DataTransmissionTaskController {
    @Autowired
    private IBSatelliteService satelliteService;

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

    @Autowired
    private IBDataTransmissionFrameLogService dataTransmissionFrameLogService;

    /**
     * 批量保存数传任务
     *
     * @param transmissionTaskVoList 数传任务List
     */
    @PostMapping("/saveBatch")
    public CommonResponse<?> saveBatch(@RequestBody List<DataTransmissionTaskVo> transmissionTaskVoList) {
        List<BDataTransmissionTask> dataTransmissionTasks = new ArrayList<>();
        List<RTelemetryPlanInstruction> telemetryPlanInstructions = new ArrayList<>();
        for (DataTransmissionTaskVo taskVo : transmissionTaskVoList) {
            LocalDateTime scheduledStartTime = taskVo.getScheduledStartTime();
            LocalDateTime scheduledEndTime = taskVo.getScheduledEndTime();
            Long satelliteId = taskVo.getSatelliteId();
            Long telemetryPlanId = taskVo.getTelemetryPlanId();
            Boolean isNeedInstruction = taskVo.getIsNeedInstruction();
            Long templateId = taskVo.getTemplateId();
            Map<String, String> templateOptions = taskVo.getTemplateOptions();
            String templateOptionsJson = CollectionUtil.isNotEmpty(templateOptions) ? JacksonUtil.toJsonString(templateOptions) : "";

            /* 构建数传任务对象 */
            BSatellite satellite = satelliteService.getById(satelliteId);
            String taskCode = String.format("%s_%s", satellite.getEnName(), DateUtil.format(scheduledStartTime, "yyMMddHHmm"));
            BDataTransmissionTask task = new BDataTransmissionTask();
            long taskId = IdUtil.getSnowflake(1, 1).nextId();
            task.setId(taskId);
            task.setCode(taskCode);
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
            if (ObjectUtil.isNull(telemetryPlanId)) {
                continue;
            }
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
                planInstruction.setDescription(String.format("%s数传任务_%s", taskCode, blockCategory.get("name")));
                planInstruction.setSendStatus(0);
                planInstruction.setInsertTime(LocalDateTime.now());
                planInstruction.setUpdateTime(LocalDateTime.now());
                planInstruction.setTelemetryPlanId(telemetryPlanId);
                planInstruction.setTaskType(TaskTypeEnum.DATA_TRANSMISSION_TASK.getType());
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
     * 更新数传任务
     *
     * @param taskVo 数传任务
     */
    @PostMapping("/update")
    public CommonResponse<?> update(@RequestBody DataTransmissionTaskVo taskVo) {
        List<RTelemetryPlanInstruction> telemetryPlanInstructions = new ArrayList<>();
        Long taskId = taskVo.getId();
        if (ObjectUtil.isEmpty(taskId)) {
            return CommonResponse.error("未传入数传任务id！");
        }

        BDataTransmissionTask taskById = this.dataTransmissionTaskService.getById(taskId);
        LocalDateTime scheduledStartTime = taskVo.getScheduledStartTime();
        LocalDateTime scheduledEndTime = taskVo.getScheduledEndTime();
        LocalDateTime actualStartTime = taskVo.getActualStartTime();
        LocalDateTime actualEndTime = taskVo.getActualEndTime();
        Float maxElevation = taskVo.getMaxElevation();
        Float minElevation = taskVo.getMinElevation();
        String description = taskVo.getDescription();
        Long satelliteId = taskVo.getSatelliteId();
        Long telemetryPlanId = taskVo.getTelemetryPlanId();
        Long stationId = taskVo.getStationId();
        Boolean isNeedInstruction = taskVo.getIsNeedInstruction();
        Long templateId = taskVo.getTemplateId();
        Map<String, String> templateOptions = taskVo.getTemplateOptions();
        String templateOptionsJson = CollectionUtil.isNotEmpty(templateOptions) ? JacksonUtil.toJsonString(templateOptions) : "";

        if (ObjectUtil.isNull(scheduledStartTime) || ObjectUtil.isNull(scheduledEndTime)) {
            return CommonResponse.error("未传入数传任务预计开始时间或数传任务预计结束时间！");
        }

        /* 更新数传任务对象 */
        BSatellite satellite = satelliteService.getById(satelliteId);
        String taskCode = String.format("%s_%s", satellite.getEnName(), DateUtil.format(scheduledStartTime, "yyMMddHHmm"));

        this.dataTransmissionTaskService.lambdaUpdate()
                .eq(BDataTransmissionTask::getId, taskId)
                .set(BDataTransmissionTask::getCode, taskCode)
                .set(BDataTransmissionTask::getScheduledStartTime, scheduledStartTime)
                .set(BDataTransmissionTask::getScheduledEndTime, scheduledEndTime)
                .set(BDataTransmissionTask::getScheduledDuration, (int) Duration.between(scheduledStartTime, scheduledEndTime).getSeconds())
                .set(BDataTransmissionTask::getActualStartTime, actualStartTime)
                .set(BDataTransmissionTask::getActualEndTime, actualEndTime)
                .set(BDataTransmissionTask::getMaxElevation, maxElevation)
                .set(BDataTransmissionTask::getMinElevation, minElevation)
                .set(BDataTransmissionTask::getInstructionConfig, templateOptionsJson)
                .set(BDataTransmissionTask::getInstructionTemplateId, templateId)
                .set(BDataTransmissionTask::getDescription, description)
                .set(BDataTransmissionTask::getTelemetryPlanId, telemetryPlanId)
                .set(BDataTransmissionTask::getStationId, stationId)
                .set(BDataTransmissionTask::getUpdateTime, LocalDateTime.now())
                .update();

        /* 校验对应测控圈次是否存在 */
        if (ObjectUtil.isNull(telemetryPlanId)) {
            return CommonResponse.success();
        }

        BTelemetryPlan telemetryPlan = this.telemetryPlanService.getById(telemetryPlanId);
        if (ObjectUtil.isEmpty(telemetryPlan)) {
            return CommonResponse.error(String.format("测控圈次%s不存在", telemetryPlanId));
        }

        /* 若数传任务已结束，不再去重新生成数传指令 */
        if (ObjectUtil.isNotNull(taskById.getActualStartTime())
                && ObjectUtil.isNotNull(taskById.getActualEndTime())) {
            return CommonResponse.success();
        }

        /* 生成数传指令 */
        if (!isNeedInstruction) {
            this.telemetryPlanInstructionService.lambdaUpdate()
                    .eq(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.DATA_TRANSMISSION_TASK.getType())
                    .eq(RTelemetryPlanInstruction::getTaskId, taskId)
                    .remove();
            return CommonResponse.success();
        }

        /* 若更换了数传预计开始时间变更||数传预计结束时间变更||测控圈次||指令模板变更||指令模板选项变更才继续下面的步骤 */
        if (taskById.getScheduledStartTime().isEqual(scheduledStartTime)
                && taskById.getScheduledEndTime().isEqual(scheduledEndTime)
                && ObjectUtil.isNotNull(taskById.getTelemetryPlanId())
                && ObjectUtil.isNotNull(taskById.getInstructionTemplateId())
                && ObjectUtil.isNotNull(taskById.getInstructionConfig())
                && taskById.getTelemetryPlanId().equals(telemetryPlanId)
                && taskById.getInstructionTemplateId().equals(templateId)
                && taskById.getInstructionConfig().equals(templateOptionsJson)) {
            return CommonResponse.success();
        }

        /* 删除原数传指令 */
        this.telemetryPlanInstructionService.lambdaUpdate()
                .eq(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.DATA_TRANSMISSION_TASK.getType())
                .eq(RTelemetryPlanInstruction::getTaskId, taskId)
                .remove();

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
            planInstruction.setDescription(String.format("%s数传任务_%s", taskCode, blockCategory.get("name")));
            planInstruction.setSendStatus(0);
            planInstruction.setInsertTime(LocalDateTime.now());
            planInstruction.setUpdateTime(LocalDateTime.now());
            planInstruction.setTelemetryPlanId(telemetryPlanId);
            planInstruction.setTaskType(TaskTypeEnum.DATA_TRANSMISSION_TASK.getType());
            planInstruction.setTaskId(taskId);
            planInstruction.setSendType(1);
            planInstruction.setInstructionSendType(1);
            telemetryPlanInstructions.add(planInstruction);
        }

        /* 数传任务及数传任务指令入库 */
        this.telemetryPlanInstructionService.saveBatch(telemetryPlanInstructions);
        return CommonResponse.success();
    }


    /**
     * 删除数传任务圈次
     *
     * @param taskId b_data_transmission_task表id
     */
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
                    .eq(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.DATA_TRANSMISSION_TASK.getType())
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

    /**
     * 获取虚拟信道连续性质量
     *
     * @param taskId b_data_transmission_task表id
     */
    @PostMapping("/getVirtualChannelQuality")
    public CommonResponse<?> getVirtualChannelQuality(Long taskId) {
        List<BDataTransmissionFrameLog> logList = this.dataTransmissionFrameLogService.lambdaQuery()
                .eq(BDataTransmissionFrameLog::getDataTransmissionTaskId, taskId)
                .ne(BDataTransmissionFrameLog::getType, 3)
                .orderByAsc(BDataTransmissionFrameLog::getSort)
                .list();

        /* 分文件名聚合帧日志 */
        Map<String, List<BDataTransmissionFrameLog>> fileNameFrameLogs = logList.stream()
                .collect(Collectors.groupingBy(BDataTransmissionFrameLog::getDatFilePath));

        /* 遍历各数传文件数据 */
        Map<String, Map<String, Object>> fileChannelDetailMap = new HashMap<>();
        fileNameFrameLogs.forEach((fileName, frameLogs) -> {
            /* 分虚拟信道聚合帧日志 */
            Map<String, List<BDataTransmissionFrameLog>> channelNameLogs = frameLogs.stream()
                    .collect(Collectors.groupingBy(BDataTransmissionFrameLog::getVirtualChannelName));
            /* 遍历各虚拟信道数据 */
            Map<String, Object> channelNameChannelDetailMap = new HashMap<>();
            channelNameLogs.forEach((channelName, logs) -> {
                long channelSort = 1;
                // 构建 key-虚拟信道sort value-虚拟信道日志的map
                LinkedHashMap<Long, FrameContinuousChartDetail> channelSortLogMap = new LinkedHashMap<>();
                List<Double[]> chartData = new ArrayList<>();
                for (BDataTransmissionFrameLog frameLog : logs) {
                    Integer type = frameLog.getType();
                    Long preFrameCount = frameLog.getPreFrameCount();
                    Long nextFrameCount = frameLog.getNextFrameCount();
                    String preFrameAddress = frameLog.getPreFrameAddress();
                    String nextFrameAddress = frameLog.getNextFrameAddress();
                    String frameAdressRange = preFrameAddress + "~" + nextFrameAddress;
                    if (type == 1) {
                        for (long i = preFrameCount; i <= nextFrameCount; i++) {
                            FrameContinuousChartDetail continuousChartDetail = new FrameContinuousChartDetail();
                            continuousChartDetail.setFrameCount(i);
                            continuousChartDetail.setFrameAddress(frameAdressRange);
                            continuousChartDetail.setType(1);
                            continuousChartDetail.setValue(1.0);
                            chartData.add(new Double[]{(double) channelSort, 1.0});
                            channelSortLogMap.put(channelSort++, continuousChartDetail);
                        }
                    } else {
                        for (long i = preFrameCount + 1; i < nextFrameCount; i++) {
                            FrameContinuousChartDetail continuousChartDetail = new FrameContinuousChartDetail();
                            continuousChartDetail.setFrameCount(i);
                            continuousChartDetail.setFrameAddress(frameAdressRange);
                            continuousChartDetail.setType(2);
                            continuousChartDetail.setValue(0.2);
                            chartData.add(new Double[]{(double) channelSort, 0.2});
                            channelSortLogMap.put(channelSort++, continuousChartDetail);
                        }
                    }
                }
                channelNameChannelDetailMap.put(channelName, channelSortLogMap);
                channelNameChannelDetailMap.put(channelName + "Chart", chartData);
            });
            fileChannelDetailMap.put(fileName, channelNameChannelDetailMap);
        });

        return CommonResponse.success(ZipUtil.gzip(JacksonUtil.toJsonString(fileChannelDetailMap), StandardCharsets.UTF_8.displayName()));
        // return CommonResponse.success(fileChannelDetailMap);
    }

    @Data
    static class FrameContinuousChartDetail {
        /**
         * 当前帧计数
         */
        private Long frameCount;

        /**
         * 当前帧地址区间
         */
        private String frameAddress;

        /**
         * 1-正常 2-缺失
         */
        private Integer type;

        /**
         * 在echart上显示的值
         */
        private Double value;
    }
}
