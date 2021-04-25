package com.ht.cloud.controller;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import com.ht.cloud.enums.DataTransmissionTypeEnum;
import com.ht.cloud.enums.InstructionContentTypeEnum;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.InstructionTypeEnum;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.service.ISTelemetryPlanInstructionLogService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;

import cn.hutool.core.util.StrUtil;
import lombok.extern.log4j.Log4j;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-06-29
 **/

@Log4j
@Controller
@RequestMapping("/dataTransmissionTask")
public class DataTransmissionTaskController {
    @Autowired
    private IBTelemetryPlanService telemetryPlanService;
    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;
    @Autowired
    private IBStationService stationService;
    @Autowired
    private IRTelemetryPlanInstructionService planInstructionService;
    @Autowired
    private ISTelemetryPlanInstructionLogService planInstructionLogService;

    /**
	 * 获取数传任务
	 * @param task
	 * @return
	 */
    @ResponseBody
    @RequestMapping("/getDataTransmissionTasksPaging")
    public CommonResponse<IPage<BDataTransmissionTask>> getDataTransmissionTasksPaging(String condition, @RequestParam("page") String pageJson) {
        Page<BDataTransmissionTask> page = JacksonUtil.parseObject(pageJson, Page.class);

        LambdaQueryWrapper<BDataTransmissionTask> wrapper = Wrappers.lambdaQuery();
        if (StrUtil.isNotBlank(condition)) {
            BDataTransmissionTask conditionTask = JacksonUtil.parseObject(condition, BDataTransmissionTask.class);
            Integer satelliteId = conditionTask.getSatelliteId();
            String targetStationName = conditionTask.getTargetStationName();
            LocalDateTime[] timeRange = conditionTask.getTimeRange();
            wrapper.eq(satelliteId != null, BDataTransmissionTask::getSatelliteId, satelliteId)
                    .like(StrUtil.isNotBlank(targetStationName), BDataTransmissionTask::getCode, targetStationName)
                    .between(timeRange != null && timeRange.length == 2, BDataTransmissionTask::getStartTime
                            , timeRange == null ? null : timeRange[0], timeRange == null ? null : timeRange[1]);
        }
        wrapper.orderByDesc(BDataTransmissionTask::getStartTime);
        IPage<BDataTransmissionTask> taskList = dataTransmissionTaskService.listWithDetailPaging(page, wrapper);
        taskList.getRecords().forEach(item -> {
            Integer mode = item.getMode();
            DataTransmissionTypeEnum type = DataTransmissionTypeEnum.getEnumByType(mode);
            item.setModeDescription(type.getDescription());
        });
        return CommonResponse.success(taskList);
    }
	/**
	 * 更新数传任务
	 * @param task
	 * @return
	 */
    @ResponseBody
    @RequestMapping("/update")
    public CommonResponse<Object> update(String task) {
        BDataTransmissionTask tempTask = JacksonUtil.parseObject(task, BDataTransmissionTask.class);
        Integer satelliteId = tempTask.getSatelliteId();
        Long taskId = tempTask.getId();
        LocalDateTime startTime = tempTask.getStartTime();
        DataTransmissionTypeEnum typeEnum = DataTransmissionTypeEnum.getEnumByDescription(tempTask.getModeDescription());

        /* 获取当前任务原始信息 */
        BDataTransmissionTask oldTask = dataTransmissionTaskService.getById(taskId);

        /* 判断是否需要变更指令 */
        String dataBlock = "";
        Long oldPlanId = oldTask.getScheduledPlanId();
        Long newPlanId = tempTask.getScheduledPlanId(); // 新选择的遥测圈次id
        boolean needGenNewIns = !typeEnum.getType().equals(oldTask.getMode())
                || !tempTask.getTransmissionRate().equals(oldTask.getTransmissionRate())
                || !newPlanId.equals(oldPlanId);
        if (needGenNewIns) {
            /* 获取新的遥测圈次 */
            BTelemetryPlan newPlan = telemetryPlanService.getById(newPlanId);
            /* 获取数传任务已发送指令数 */
            Integer sentInstructionCount = planInstructionService.lambdaQuery()
                    .eq(RTelemetryPlanInstruction::getTelemetryPlanId, oldPlanId)
                    .eq(RTelemetryPlanInstruction::getInstructionType, InstructionContentTypeEnum.DATA_TRANSMISSION_INSTRUCTION.getStatus())
                    .eq(RTelemetryPlanInstruction::getDataTransmissionTaskId, taskId)
                    .ne(RTelemetryPlanInstruction::getStatus, 0)
                    .count();
            if (sentInstructionCount > 0) {
                return CommonResponse.validateError("此数传圈次指令已在上注过程中无法进行修改！");
            }
            /* 删除遥测圈次中的对应指令 */
            planInstructionService.lambdaUpdate()
                    .eq(RTelemetryPlanInstruction::getTelemetryPlanId, oldPlanId)
                    .eq(RTelemetryPlanInstruction::getInstructionType, InstructionContentTypeEnum.DATA_TRANSMISSION_INSTRUCTION.getStatus())
                    .eq(RTelemetryPlanInstruction::getDataTransmissionTaskId, taskId)
                    .eq(RTelemetryPlanInstruction::getStatus, 0)
                    .remove();
            /* 生成新的遥测圈次指令 */
            //####dataBlock = this.getTransmissionDataBlock(satelliteId, typeEnum, startTime, tempTask.getEndTime());
            dataBlock="";
            /* 生成新数传指令 */
            RTelemetryPlanInstruction planInstruction = new RTelemetryPlanInstruction();
            planInstruction.setType(InstructionTypeEnum.PROGRAM_CONTROL_INSTRUCTION_BLOCK.getStatus());
            String description = (dataBlock.length() >> 1) + " "
                    + "程控指令块（" + typeEnum.getDescription() + "数传-" + newPlan.getStation()
                    + ",起始时间：" + DateUtil.formatByDefault(startTime) + "）";
            planInstruction.setDescription(description);
            planInstruction.setRawContent(dataBlock);
            planInstruction.setStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());// 等待处理
            planInstruction.setTelemetryPlanId(newPlanId);
            planInstruction.setExecTime(oldTask.getStartTime());
            planInstruction.setUpdateTime(LocalDateTime.now());
            planInstruction.setInstructionType(InstructionContentTypeEnum.DATA_TRANSMISSION_INSTRUCTION.getStatus());// 数传指令
            planInstruction.setDataTransmissionTaskId(taskId);
            /* 读取出圈次所有指令并排序 */
            List<RTelemetryPlanInstruction> newPlanInsList = planInstructionService.lambdaQuery()
                    .eq(RTelemetryPlanInstruction::getTelemetryPlanId, newPlanId).list();
            newPlanInsList.add(planInstruction);
            newPlanInsList = newPlanInsList.stream()
                    .sorted(Comparator.comparing(RTelemetryPlanInstruction::getExecTime, Comparator.nullsLast(LocalDateTime::compareTo)))
                    .collect(Collectors.toList());
            for (int i = 0, len = newPlanInsList.size(); i < len; i++) {
                newPlanInsList.get(i).setSort(i);
            }
            /* 删除原指令并插入新指令 */
            planInstructionService.lambdaUpdate().eq(RTelemetryPlanInstruction::getTelemetryPlanId, newPlanId).remove();
            planInstructionService.saveBatch(newPlanInsList);
        }
        /* 修改原数传任务数据 */
        Integer taskMode = typeEnum.getType();
        dataTransmissionTaskService.lambdaUpdate().eq(BDataTransmissionTask::getId, taskId)
                .set(needGenNewIns, BDataTransmissionTask::getMode, taskMode)
                .set(needGenNewIns, BDataTransmissionTask::getTransmissionRate, tempTask.getTransmissionRate())
                .set(needGenNewIns, BDataTransmissionTask::getScheduledPlanId, newPlanId)
                .set(needGenNewIns, BDataTransmissionTask::getDataBlock, dataBlock)
                .set(BDataTransmissionTask::getDescription, tempTask.getDescription())
                .set(BDataTransmissionTask::getReceiveStatus, tempTask.getReceiveStatus())
                .set(BDataTransmissionTask::getReceivePictureNumber, tempTask.getReceivePictureNumber())
                .update();
        return CommonResponse.success();
    }
	/**
	 * 移除数传任务
	 * @param id
	 * @return
	 */
    @ResponseBody
    @RequestMapping("/remove")
    public CommonResponse<Object> remove(Long id) {
        /* 先找到对应指令 */
        List<RTelemetryPlanInstruction> insList = planInstructionService.lambdaQuery()
                .select(RTelemetryPlanInstruction::getId)
                .eq(RTelemetryPlanInstruction::getInstructionType, InstructionContentTypeEnum.DATA_TRANSMISSION_INSTRUCTION.getStatus())
                .eq(RTelemetryPlanInstruction::getDataTransmissionTaskId, id)
                .list();
        List<Long> insIdList = insList.stream().map(RTelemetryPlanInstruction::getId).collect(Collectors.toList());
        /* 删除数传任务指令日志，否则关联查询会报错 */
        planInstructionLogService.lambdaUpdate()
                .in(STelemetryPlanInstructionLog::getInstructionId, insIdList)
                .remove();
        /* 删除对应遥测圈次中数传任务指令 */
        planInstructionService.lambdaUpdate()
                .in(RTelemetryPlanInstruction::getId, insIdList)
                .remove();
        /* 删除数传任务 */
        dataTransmissionTaskService.removeById(id);
        return CommonResponse.success();
    }
    
}
