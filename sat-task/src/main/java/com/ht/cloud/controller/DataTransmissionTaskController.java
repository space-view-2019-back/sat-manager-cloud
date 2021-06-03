package com.ht.cloud.controller;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import com.ht.cloud.enums.DataTransmissionTypeEnum;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.InstructionTypeEnum;
import com.ht.cloud.enums.TaskTypeEnum;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.service.ISTelemetryPlanInstructionLogService;
import com.ht.cloud.service.feign.SatInstructionFeignService;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.utils.JacksonUtil;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-06-29
 **/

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
    @Autowired
    private SatInstructionFeignService satInstructionFeignService;

	/**
	 * 更新数传任务
	 * @param task
	 * @return
	 */
    @ResponseBody
    @RequestMapping("/update")
    public CommonResponse<Object> update(HttpServletRequest request,String task) {
    	
        BDataTransmissionTask tempTask = JacksonUtil.parseObject(task, BDataTransmissionTask.class);
        
        Long taskId = tempTask.getId();
        DataTransmissionTypeEnum typeEnum = DataTransmissionTypeEnum.getEnumByType(tempTask.getMode());

        /* 获取当前任务原始信息 */
        BDataTransmissionTask oldTask = dataTransmissionTaskService.getById(taskId);
        LocalDateTime startTime = oldTask.getScheduledStartTime();
        Long satelliteId = oldTask.getSatelliteId();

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
                    .eq(RTelemetryPlanInstruction::getInstructionType, InstructionTypeEnum.PROGRAM_CONTROL_INSTRUCTION_BLOCK.getType())
                    .eq(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.DATA_TRANSMISSION_TASK.getType())
                    .ne(RTelemetryPlanInstruction::getSendStatus, 0)
                    .count();
            if (sentInstructionCount > 0) {
                return CommonResponse.validateError("此数传圈次指令已在上注过程中无法进行修改！");
            }
            /* 删除遥测圈次中的对应指令 */
            planInstructionService.lambdaUpdate()
                    .eq(RTelemetryPlanInstruction::getTelemetryPlanId, oldPlanId)
                    .eq(RTelemetryPlanInstruction::getInstructionType, InstructionTypeEnum.PROGRAM_CONTROL_INSTRUCTION_BLOCK.getType())
                    .eq(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.DATA_TRANSMISSION_TASK.getType())
                    .eq(RTelemetryPlanInstruction::getSendStatus, 0)
                    .remove();
            /* 生成新的遥测圈次指令 */
            
          //指令数据库获取
       		 Map<String,Object> paramMap = new HashMap<>();
       		 paramMap.put("satelliteId", satelliteId);
       		 paramMap.put("templateId", tempTask.getTemplateId());
       		 paramMap.put("configMap", tempTask.getTemplateConfig());
       		 paramMap.put("startTime", startTime);
       		 paramMap.put("endTime", tempTask.getScheduledEndTime());         
       		 try {
    			 CommonResponse<String> generateRet= satInstructionFeignService.generateInstructionBlock(paramMap);
    				if(!generateRet.isStatus()) {
    					return CommonResponse.error(generateRet.getMsg());
    				}
    				dataBlock = generateRet.getInfo();
    		 }catch (Exception e) {
    			return CommonResponse.error("指令模板错误！！！");
    		}
            /* 生成新数传指令 */
            RTelemetryPlanInstruction planInstruction = new RTelemetryPlanInstruction();
            String descFormat = "程控指令块(%s数传-%s,起始时间：%s)";
            String description = String.format(descFormat, typeEnum.getDescription(),newPlan.getStation(),startTime);
           
            planInstruction.setDescription(description);
            planInstruction.setContent(dataBlock);
            planInstruction.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());// 等待处理
            planInstruction.setTelemetryPlanId(newPlanId);
            planInstruction.setUpdateTime(LocalDateTime.now());
            planInstruction.setInstructionType(InstructionTypeEnum.PROGRAM_CONTROL_INSTRUCTION_BLOCK.getType());// 数传指令
            planInstruction.setInsertTime(LocalDateTime.now());
            planInstruction.setInsertUserId(AuthUtil.getUserInfo(request).getId());
            
            /* 读取出圈次所有指令并排序 */
            List<RTelemetryPlanInstruction> newPlanInsList = planInstructionService.lambdaQuery()
                    .eq(RTelemetryPlanInstruction::getTelemetryPlanId, newPlanId).list();
            newPlanInsList.add(planInstruction);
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
                .set(!tempTask.getTemplateId().equals(oldTask.getTemplateId()), BDataTransmissionTask::getTemplateId, oldTask.getTemplateId())
                .set(!tempTask.getTemplateId().equals(oldTask.getTemplateId()), BDataTransmissionTask::getTemplateConfig, oldTask.getTemplateConfig())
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
                .eq(RTelemetryPlanInstruction::getInstructionType, InstructionTypeEnum.PROGRAM_CONTROL_INSTRUCTION_BLOCK.getType())
                .eq(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.DATA_TRANSMISSION_TASK.getType())
                .eq(RTelemetryPlanInstruction::getTelemetryPlanId, id)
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
    
    public static void main(String[] args) {
        BDataTransmissionTask task = new BDataTransmissionTask();
        System.out.println(JacksonUtil.toJsonString(task));
    }
    
}
