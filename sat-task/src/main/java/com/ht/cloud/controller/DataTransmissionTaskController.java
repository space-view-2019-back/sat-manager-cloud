package com.ht.cloud.controller;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.alibaba.nacos.client.naming.utils.CollectionUtils;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.GlobalConstant;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BCaretakerPlanManaage;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.DataTransmissionTypeEnum;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.InstructionTypeEnum;
import com.ht.cloud.enums.TaskTypeEnum;
import com.ht.cloud.service.IBCaretakerPlanManaageService;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISRoleService;
import com.ht.cloud.service.ISTelemetryPlanInstructionLogService;
import com.ht.cloud.service.ISUserService;
import com.ht.cloud.service.feign.SatInstructionFeignService;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.StationDetailInfoVo;
import com.ht.cloud.vo.TaskPlanVo;

import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-06-29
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
    private IRTelemetryPlanInstructionService planInstructionService;
    @Autowired
    private ISTelemetryPlanInstructionLogService planInstructionLogService;
    @Autowired
    private SatInstructionFeignService satInstructionFeignService;
    @Autowired
    private IRedisService redisService;
    @Autowired
    private IBStationService stationService;
    @Autowired
    private ISUserService userService;
    @Autowired
    private IBCaretakerPlanManaageService caretakerPlanManaageService;
    @Autowired
    private ISRoleService roleService;
    
    @ResponseBody
    @RequestMapping(value = "/saveBatch", method = RequestMethod.POST)
    public CommonResponse<Object> saveBatch(HttpServletRequest request,String task) {
        LinkedList<TaskPlanVo> taskPlanList  = JacksonUtil.parseObject(task, new TypeReference<LinkedList<TaskPlanVo>>() {});
        if (CollectionUtils.isEmpty(taskPlanList)) {
            return CommonResponse.error("任务规划列表不能为空！！");
        }
        // 从缓存中拿取所有的卫星缓存
        Map<Object, Object> satelliteMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_BSATELLITE);
        StringBuffer info = new StringBuffer();
        Long curUserId = AuthUtil.getUserInfo(request).getId();
        //先找出所有运管人员
        Long roleId = roleService.getRoleIdByName(GlobalConstant.MAINTAIN_ROLE_NAME);
        List<SUser> userList = userService.getUserByRoleId(roleId);
        Map<Long, SUser> userMap  =  userList.stream().collect(Collectors.toMap(SUser::getId, e -> e));
          
        /*校验参数准确性*/
        for (int index = 0; index < taskPlanList.size(); index++) {
            TaskPlanVo taskPlan = taskPlanList.get(index);
            final int fIndex = index + 1;
            Object satelliteObj = satelliteMap.get(String.valueOf(taskPlan.getSatelliteId()));
            if (null == satelliteObj) {
                info.append(String.format("序号：%s , 卫星ID错误【%s】\r\n", fIndex, taskPlan.getSatelliteId()));
                continue;
            }
            TaskTypeEnum taskTypeEnum = TaskTypeEnum.getEnumByType(taskPlan.getTaskType());
            if (null == taskTypeEnum) {
                info.append(String.format("序号：%s , 任务类型不匹配【%s】\r\n", fIndex, taskPlan.getTaskType()));
                continue;
            }
            //校验圈次ID
            if (null == taskPlan.getTelemetryPlanId()) {
                info.append(String.format("序号：%s , 圈次ID错误【%s】\r\n", fIndex, taskPlan.getTelemetryPlanId()));
                continue;
            }
            List<StationDetailInfoVo> stationDetailList = stationService.getStationDetailInfo(taskPlan.getStationId());
            HashSet<String> functions = new HashSet<>();
            stationDetailList.forEach(detail -> {
                functions.addAll(Arrays.asList(detail.getFunction().split("\\|")));
            });
            if (!functions.contains(taskTypeEnum.getDesc())) {
                info.append(String.format("序号：%s , 当前地面不支持【%s】\r\n", fIndex, taskTypeEnum.getDesc()));
                continue;
            }
            if (null == taskPlan.getTemplateId()) {
                info.append(String.format("序号：%s , 模板指令ID不能为空\n", fIndex));
                continue;
            }
            if(ObjectUtils.isNotEmpty(taskPlan.getCaretakerUserId())
                && null == userMap.get(taskPlan.getCaretakerUserId())) {
                info.append(String.format("序号：%s , 运管人员id错误【%s】\r\n", fIndex, taskPlan.getCaretakerUserId()));
                continue;
            }
            BSatellite satellite = JacksonUtil.parseObject(satelliteObj.toString(), BSatellite.class);
            String msg = saveDataTransmission(taskPlan, satellite, stationDetailList.get(0), curUserId);
            if (StringUtils.isNotBlank(msg)) {
                info.append(String.format("序号：%s , %s", fIndex, msg));
            }
        }
        if (info.length() == 0) {
            return CommonResponse.success();
        }
        return CommonResponse.error(info.toString());
    }
    
    /**
     * 获取圈次名称
     *
     * @param enName 卫星英文名
     * @param time   时间
     * @return
     */
    private String getCode(String enName, LocalDateTime time) {
        return enName.toUpperCase() + "_" + DateUtil.format(time, "yyMMddHHmm");
    }
    
    private String saveDataTransmission(TaskPlanVo taskPlan, BSatellite satellite, StationDetailInfoVo stationDetailInfoVo, Long curUserId) {
        BDataTransmissionTask ety = new BDataTransmissionTask();
        BeanUtils.copyProperties(taskPlan, ety);
        ety.setStationId(stationDetailInfoVo.getId());
        ety.setCode(getCode(satellite.getEnName(), ety.getScheduledStartTime()));
        ety.setSatelliteId(satellite.getId());
        String startTime = DateUtil.formatByDefault(ety.getScheduledStartTime()),
                endTime = DateUtil.formatByDefault(ety.getScheduledEndTime());
        //指令数据库获取
        Map<String, Object> paramMap = new HashMap<>();
        paramMap.put("satelliteId", satellite.getId());
        paramMap.put("templateId", taskPlan.getTemplateId());
        paramMap.put("configMap", taskPlan.getTemplateConfig());
        paramMap.put("startTime", startTime);
        paramMap.put("endTime", endTime);
        ety.setTemplateConfig(JacksonUtil.toJsonString(taskPlan.getTemplateConfig()));
        try {
             CommonResponse<String> generateRet= satInstructionFeignService.generateInstructionBlock(paramMap);
                if(!generateRet.isStatus()) {
                    return generateRet.getMsg();
                }
                ety.setDataBlock(generateRet.getInfo());
         }catch (Exception e) {
            log.error(e.getMessage(),e);
            return "指令模板错误！！！";
        }
        ety.setReceiveStatus(1); // 默认为未接收
        ety.setScheduledPlanId(taskPlan.getTelemetryPlanId());
        dataTransmissionTaskService.saveOrUpdate(ety);
        //手动指定运管人员
        if(ObjectUtils.isNotEmpty(taskPlan.getCaretakerUserId())) {
            BCaretakerPlanManaage addPlanMag = new BCaretakerPlanManaage();
            addPlanMag.setCaretakerUserId(taskPlan.getCaretakerUserId());
            addPlanMag.setPlanType(TaskTypeEnum.DATA_TRANSMISSION_TASK.getType());
            addPlanMag.setPlanId(taskPlan.getId());
            addPlanMag.setSatelliteId(taskPlan.getSatelliteId());
            caretakerPlanManaageService.manuallyAssignToCaretakerUser(addPlanMag);
        }
        
        DataTransmissionTypeEnum typeEnum = DataTransmissionTypeEnum.getEnumByType(taskPlan.getMode());
        RTelemetryPlanInstruction planInstruction = new RTelemetryPlanInstruction();
        planInstruction.setInstructionType(InstructionTypeEnum.PROGRAM_CONTROL_INSTRUCTION_BLOCK.getType());
        String descFormat = "程控指令块(%s数传-%s,起始时间：%s)";

        String description = String.format(descFormat, typeEnum.getDescription(), stationDetailInfoVo.getName(), startTime);
        /* 读取出圈次所有指令并排序 */
        Integer insCount = planInstructionService.lambdaQuery()
                .eq(RTelemetryPlanInstruction::getTelemetryPlanId, ety.getScheduledPlanId()).count();
        //数传的数据快放在后面
        planInstruction =  generateTelemetryPlanInstruction(description, ety.getDataBlock(),
            4,TaskTypeEnum.DATA_TRANSMISSION_TASK,insCount + 1,null, ety.getScheduledPlanId(), ety.getId(), curUserId, satellite.getId());
        /* 删除原指令并插入新指令 */
        planInstructionService.save(planInstruction);
        return StringUtils.EMPTY;
    }
    
    
    private RTelemetryPlanInstruction generateTelemetryPlanInstruction(String content,String description, Integer insType,
        TaskTypeEnum taskTypeEnum, Integer sort, Long insId, Long taskId, Long telemetryPlanId,Long curUserId,Long satelliteId) {
        RTelemetryPlanInstruction addTelPlanIns = new RTelemetryPlanInstruction();
        addTelPlanIns.setDescription(description);
        addTelPlanIns.setInstructionType(insType);
        addTelPlanIns.setInstructionSendType(1);
        addTelPlanIns.setInstructionId(insId);
        addTelPlanIns.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
        addTelPlanIns.setTaskType(taskTypeEnum.getType());
        addTelPlanIns.setSendType(1);//1-自动上注
        addTelPlanIns.setSort(sort);
        addTelPlanIns.setTaskId(taskId);
        addTelPlanIns.setTelemetryPlanId(telemetryPlanId);
        addTelPlanIns.setInsertUserId(curUserId);
        addTelPlanIns.setInsertTime(LocalDateTime.now());
        addTelPlanIns.setContent(content);
        //指令包装
        CommonResponse<String> generateRet = satInstructionFeignService.generateInstruction(satelliteId, content, addTelPlanIns.getInstructionType());
        if (generateRet.isStatus()) {
            addTelPlanIns.setContentBlock(generateRet.getInfo());
        }
        return addTelPlanIns;
    }
    
    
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
                || !tempTask.getTemplateId().equals(oldTask.getTemplateId())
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
            planInstructionService.lambdaUpdate()
            .eq(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.DATA_TRANSMISSION_TASK.getType())
            .eq(RTelemetryPlanInstruction::getTelemetryPlanId, newPlanId).remove();

            
            planInstructionService.saveBatch(newPlanInsList);
        }
        //重新手动指定运管人员
        if(!oldTask.getCaretakerUserId().equals(tempTask.getCaretakerUserId())) {
            caretakerPlanManaageService.lambdaUpdate().eq(BCaretakerPlanManaage::getPlanId, oldTask.getId())
                .eq(BCaretakerPlanManaage::getPlanType, TaskTypeEnum.DATA_TRANSMISSION_TASK.getType())
                .eq(BCaretakerPlanManaage::getSatelliteId, oldTask.getSatelliteId())
                .eq(BCaretakerPlanManaage::getCaretakerUserId, oldTask.getCaretakerUserId()).remove();
            if(null != tempTask.getCaretakerUserId()) {
                BCaretakerPlanManaage addPlanMag = new BCaretakerPlanManaage();
                addPlanMag.setCaretakerUserId(tempTask.getCaretakerUserId());
                addPlanMag.setPlanType(TaskTypeEnum.DATA_TRANSMISSION_TASK.getType());
                addPlanMag.setPlanId(oldTask.getId());
                addPlanMag.setSatelliteId(oldTask.getSatelliteId());
                caretakerPlanManaageService.manuallyAssignToCaretakerUser(addPlanMag);
            }
        }
        
        /* 修改原数传任务数据 */
        Integer taskMode = typeEnum.getType();
        dataTransmissionTaskService.lambdaUpdate().eq(BDataTransmissionTask::getId, taskId)
                .set(needGenNewIns, BDataTransmissionTask::getMode, taskMode)
                .set(needGenNewIns, BDataTransmissionTask::getTransmissionRate, tempTask.getTransmissionRate())
                .set(needGenNewIns, BDataTransmissionTask::getScheduledPlanId, newPlanId)
                .set(needGenNewIns, BDataTransmissionTask::getDataBlock, dataBlock)
                .set(!tempTask.getTemplateId().equals(oldTask.getTemplateId()), BDataTransmissionTask::getTemplateId, tempTask.getTemplateId())
                .set(!tempTask.getTemplateId().equals(oldTask.getTemplateId()), BDataTransmissionTask::getTemplateConfig, tempTask.getTemplateConfig())
                .set(!tempTask.getCaretakerUserId().equals(oldTask.getCaretakerUserId()), BDataTransmissionTask::getCaretakerUserId, tempTask.getTemplateId())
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
    @RequestMapping("/batchRemove")
    public CommonResponse<Object> batchRemove(@RequestParam("ids") LinkedList<Long> ids) {
        /* 先找到对应指令 */
        List<RTelemetryPlanInstruction> insList = planInstructionService.lambdaQuery()
                .select(RTelemetryPlanInstruction::getId)
                .eq(RTelemetryPlanInstruction::getInstructionType, InstructionTypeEnum.PROGRAM_CONTROL_INSTRUCTION_BLOCK.getType())
                .eq(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.DATA_TRANSMISSION_TASK.getType())
                .in(RTelemetryPlanInstruction::getTelemetryPlanId, ids)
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
        dataTransmissionTaskService.removeByIds(ids);
        return CommonResponse.success();
    }
    
}
