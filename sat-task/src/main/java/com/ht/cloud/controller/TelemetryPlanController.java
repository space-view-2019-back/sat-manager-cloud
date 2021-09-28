package com.ht.cloud.controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.alibaba.druid.util.StringUtils;
import com.alibaba.nacos.client.naming.utils.CollectionUtils;
import com.baomidou.mybatisplus.core.incrementer.DefaultIdentifierGenerator;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.HttpMessage;
import com.ht.cloud.constant.GlobalConstant;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.entity.BCaretakerPlanManaage;
import com.ht.cloud.entity.BInstruction;
import com.ht.cloud.entity.BProviderServiceNotify;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.entity.SScheduleJob;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.enums.TaskTypeEnum;
import com.ht.cloud.enums.hy.HuanYuApiEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBCaretakerPlanManaageService;
import com.ht.cloud.service.IBInstructionService;
import com.ht.cloud.service.IBProviderServiceNotifyService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISRoleService;
import com.ht.cloud.service.ISScheduleJobService;
import com.ht.cloud.service.ISTelemetryPlanInstructionLogService;
import com.ht.cloud.service.ISUserService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.service.feign.SatInstructionFeignService;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.SatHttpUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.vo.StationDetailInfoVo;
import com.ht.cloud.vo.TaskPlanCustomBlockVo;
import com.ht.cloud.vo.TaskPlanDetailVo;
import com.ht.cloud.vo.TaskPlanVo;
import com.ht.cloud.vo.hy.ReqEmergencyApplyDetailVo;
import com.ht.cloud.vo.hy.ReqEmergencyApplyHeaderVo;
import com.ht.cloud.vo.hy.ReqEmergencyApplyVo;

import cn.hutool.core.collection.CollectionUtil;

/**
 * 测控计划Controller
 */

@Controller
@RequestMapping("/telemetryPlan")
public class TelemetryPlanController {
    @Autowired
    private IBTelemetryPlanService telemetryPlanService;
    @Autowired
    private ISScheduleJobService scheduleJobService;
    @Autowired
    private ISUserService userService;
    @Autowired
    private IBCaretakerPlanManaageService caretakerPlanManaageService;
    @Autowired
    private IRedisService redisService;
    @Autowired
    private SatInstructionFeignService satInstructionFeignService;
    @Autowired
    private IBStationService stationService;
    @Autowired
    private IRTelemetryPlanInstructionService telemetryPlanInstructionService;
    @Autowired
    private IBInstructionService instructionService;
    @Autowired
    private ISTelemetryPlanInstructionLogService planInstructionLogService;
    @Autowired
    private IRTelemetryPlanInstructionService planInstructionService;
    @Autowired
    private ISRoleService roleService;
    @Resource
    private IBProviderServiceNotifyService providerServiceNotifyService;
    @Autowired
    private IBSatelliteService  satelliteService;
    @Autowired
    private RocketMQService rocketMQService;
    
    private DefaultIdentifierGenerator orderlyIdGenerator = new DefaultIdentifierGenerator();
    
    @ResponseBody
    @RequestMapping(value = "/saveBatch", method = RequestMethod.POST)
    public CommonResponse<Object> saveBatch(HttpServletRequest request,String task) {
        LinkedList<TaskPlanVo> taskPlanList  = JacksonUtil.parseObject(task, new TypeReference<LinkedList<TaskPlanVo>>() {});
        if (CollectionUtils.isEmpty(taskPlanList)) {
            return CommonResponse.error("任务规划列表不能为空！！");
        }
        
        taskPlanList.sort((a,b)->{
            return a.getScheduledStartTime().compareTo(b.getScheduledStartTime());
        });
        
        TaskPlanVo firstVO = taskPlanList.get(0);
        Long mergeId = orderlyIdGenerator.nextId(this);
        Map<Long,Long> mergeIdMap = new HashMap<>();
        for (int index = 1; index < taskPlanList.size(); index++) {
            TaskPlanVo item = taskPlanList.get(index);
            //手动合并，直接替换ID
            if(ObjectUtils.isNotEmpty(item.getMergeId())) {
                if(null == mergeIdMap.get(item.getMergeId())) {
                    mergeIdMap.put(item.getMergeId(), mergeId);
                    mergeId = orderlyIdGenerator.nextId(this);
                }
                item.setMergeId(mergeIdMap.get(item.getMergeId()));
            }else {
                //自动合并,包含时间，直接标记
                if(firstVO.getScheduledStartTime().isBefore(item.getScheduledStartTime())
                   && item.getScheduledStartTime().isBefore(firstVO.getScheduledEndTime())) {
                    //标记为同一圈次接收计划
                    item.setMergeId(mergeId);
                    firstVO.setMergeId(mergeId);
                }else {
                    //生成新标记，为下次合并准备
                    mergeId = orderlyIdGenerator.nextId(this);
                }
            }
            firstVO = item;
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
            List<StationDetailInfoVo> stationDetailList = stationService.getStationDetailInfo(taskPlan.getStationId());
            HashSet<String> functions = new HashSet<>();
            stationDetailList.forEach(detail -> {
                functions.addAll(Arrays.asList(detail.getFunction().split("\\|")));
            });
            if (!functions.contains(taskTypeEnum.getDesc())) {
                info.append(String.format("序号：%s , 当前地面不支持【%s】\r\n", fIndex, taskTypeEnum.getDesc()));
                continue;
            }
            if(ObjectUtils.isNotEmpty(taskPlan.getCaretakerUserId())
                && null == userMap.get(taskPlan.getCaretakerUserId())) {
                info.append(String.format("序号：%s , 运管人员id错误【%s】\r\n", fIndex, taskPlan.getCaretakerUserId()));
                continue;
            }
            BSatellite satellite = JacksonUtil.parseObject(satelliteObj.toString(), BSatellite.class);
            saveTelemetryPlan(taskPlan, satellite, stationDetailList.get(0), curUserId);
        }
        if (info.length() == 0) {
            return CommonResponse.success();
        }
        return CommonResponse.error(info.toString());
    }
    
    @ResponseBody
    @RequestMapping(value = "/queryPlanByParam", method = RequestMethod.POST)
    public CommonResponse<Object> queryPlan(@RequestParam("satelliteId") Long satelliteId
        ,@RequestParam("stationId") Long stationId,
        @RequestParam("scheduledStartTime") LocalDateTime scheduledStartTime,@RequestParam("scheduledEndTime") LocalDateTime scheduledEndTime) {
       
        List<BTelemetryPlan> queryList = telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getStationId, stationId)
            .eq(BTelemetryPlan::getSatelliteId, satelliteId)
            .eq(BTelemetryPlan::getScheduledStartTime, scheduledStartTime)
            .eq(BTelemetryPlan::getScheduledEndTime, scheduledEndTime).list();
        if(CollectionUtils.isEmpty(queryList)) {
            return CommonResponse.error("未匹配到对应圈次");
        }
        return CommonResponse.success(queryList.get(0));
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
    
    private BTelemetryPlan saveTelemetryPlan(TaskPlanVo taskPlan, BSatellite satellite, StationDetailInfoVo stationDetailInfoVo, Long curUserId) {
        // 设置圈次名称
        BTelemetryPlan ety = new BTelemetryPlan();
        ety.setUpdateTime(DateUtil.nowWithoutMillisecond());
        if(null == taskPlan.getId()) {
            BeanUtils.copyProperties(taskPlan, ety,"actualStartTime","actualEndTime");
            ety.setIsAutoAdd(false);
            // 设置圈次名称
            ety.setCode(getCode(satellite.getEnName(), taskPlan.getScheduledStartTime()));
        }else {
            BeanUtils.copyProperties(taskPlan, ety);
        }
        ety.setStation(stationDetailInfoVo.getName());
        telemetryPlanService.saveOrUpdate(ety);
        
        removeScheduleJobByPlanId(ety.getId());
        saveScheduleJob(ety, satellite,curUserId);
        //手动指定运管人员
        if(ObjectUtils.isNotEmpty(taskPlan.getCaretakerUserId())) {
            BCaretakerPlanManaage addPlanMag = new BCaretakerPlanManaage();
            addPlanMag.setCaretakerUserId(taskPlan.getCaretakerUserId());
            addPlanMag.setPlanType(TaskTypeEnum.TELEMETRY_PLAN.getType());
            addPlanMag.setPlanId(ety.getId());
            addPlanMag.setSatelliteId(ety.getSatelliteId());
            caretakerPlanManaageService.manuallyAssignToCaretakerUser(addPlanMag);
        }
       
        if (!CollectionUtils.isEmpty(taskPlan.getDetailList())) {
            List<Long> unRemoveInsId = new ArrayList<>();
            RTelemetryPlanInstruction lastIns =  telemetryPlanInstructionService.lambdaQuery()
                .eq(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.TELEMETRY_PLAN.getType())
                .eq(RTelemetryPlanInstruction::getTelemetryPlanId, ety.getId()).orderByDesc(RTelemetryPlanInstruction::getSort).last("limit 1 offset 0").one();
            Integer sortIndex = null == lastIns ? 1: lastIns.getSort();
            List<RTelemetryPlanInstruction> telInsList = new ArrayList<>();
            for (TaskPlanDetailVo detail : taskPlan.getDetailList()) {
                if(null != detail.getTelemetryPlanInsId()) {
                    unRemoveInsId.add(detail.getTelemetryPlanInsId());
                    continue;
                }
                if (null == detail.getInsId()) {
                    saveCustomRTelemetryPlanInfo(telInsList, detail, ety, curUserId, taskPlan.getSatelliteId(),
                        sortIndex);
                } else {
                    saveInsFormatRTelemetryPlanInfo(telInsList, detail, ety, curUserId, taskPlan.getSatelliteId(),
                        sortIndex);
                }
                sortIndex += 1;
            }
            telemetryPlanInstructionService.lambdaUpdate()
                .eq(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.TELEMETRY_PLAN.getType())
                .eq(RTelemetryPlanInstruction::getTelemetryPlanId, ety.getId())
                .notIn(!unRemoveInsId.isEmpty(), RTelemetryPlanInstruction::getId,unRemoveInsId).remove();
            telemetryPlanInstructionService.saveBatch(telInsList);
        }else {
            telemetryPlanInstructionService.lambdaUpdate()
            .eq(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.TELEMETRY_PLAN.getType())
            .eq(RTelemetryPlanInstruction::getTelemetryPlanId, ety.getId()).remove();
        }
        return ety;
    }
    
    private void saveCustomRTelemetryPlanInfo(List<RTelemetryPlanInstruction> telInsList, TaskPlanDetailVo detail,
        BTelemetryPlan ety, Long curUserId, Long satelliteId,Integer sortIndex) {
        //如果包含指令
        if (null !=  detail.getDataBlock()) {
            TaskPlanCustomBlockVo customBlock = detail.getDataBlock();
            telInsList.add(generateTelemetryPlanInstruction(detail.getInstructionSendType(),customBlock.getContent(), customBlock.getDescription(),
                detail.getInsType(),TaskTypeEnum.TELEMETRY_PLAN,sortIndex + 1,null, ety.getId(), ety.getId(), curUserId, satelliteId));
        }
    }
    
    /**
     * 通过telemetryPlanId获取对应的ScheduleJob
     */
    private void saveScheduleJob(BTelemetryPlan ety,BSatellite satellite,Long curUserId) {
        // 新建对应圈次quartz任务
           SScheduleJob tempScheduleJob = new SScheduleJob();
           LocalDateTime startTime = ety.getScheduledStartTime();
//           startTime = LocalDateTime.now().plusMinutes(10);
           startTime = startTime.minusMinutes(SystemGlobalConstant.MIN_AHEAD_OF_SCHEDULE);
           tempScheduleJob.setJobName(satellite.getCnName() + "入境提示消息" + startTime+"tid:"+ety.getId());
           tempScheduleJob.setCronExpression(DateUtil.toCorn(startTime));
           tempScheduleJob.setBeanName("quartzJob");
           tempScheduleJob.setMethodName("sendTelemetryPlanToDingTalk");
           tempScheduleJob.setStatus(1);
           tempScheduleJob.setDeleteFlag(0);
           tempScheduleJob.setCreatedTime(LocalDateTime.now());
           tempScheduleJob.setCreatorId(curUserId);;
           tempScheduleJob.setInvokeParam("{\"id\":" + ety.getId() + "}");
           scheduleJobService.add(tempScheduleJob);
    }
    
    private RTelemetryPlanInstruction generateTelemetryPlanInstruction(Integer instructionSendType,String content,String description, Integer insType,
        TaskTypeEnum taskTypeEnum, Integer sort, Long insId, Long taskId, Long telemetryPlanId,Long curUserId,Long satelliteId) {
        RTelemetryPlanInstruction addTelPlanIns = new RTelemetryPlanInstruction();
        addTelPlanIns.setDescription(description);
        addTelPlanIns.setInstructionType(insType);
        addTelPlanIns.setInstructionId(insId);
        addTelPlanIns.setInstructionSendType(instructionSendType);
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
    
    private void saveInsFormatRTelemetryPlanInfo(List<RTelemetryPlanInstruction> telInsList, TaskPlanDetailVo detail,
        BTelemetryPlan ety, Long curUserId, Long satelliteId,Integer sortIndex) {
        //如果包含指令
        if (null != detail.getInsId()) {
            BInstruction ins =  instructionService.lambdaQuery()
                .eq(BInstruction::getSatelliteId, satelliteId)
                .eq(BInstruction::getIsDisable, false)
                .eq(BInstruction::getId, detail.getInsId()).one();
            telInsList.add(generateTelemetryPlanInstruction(detail.getInstructionSendType(), ins.getContent() ,ins.getName(),
                ins.getType(),TaskTypeEnum.TELEMETRY_PLAN,sortIndex + 1,ins.getId(), ety.getId(), ety.getId(), curUserId, satelliteId));
        }
    }
    
    
    /**
     * 创建或更新测控圈次
     */
    @ResponseBody
    @RequestMapping("/update")
    public CommonResponse<Object> update(HttpServletRequest request,@RequestParam("task") String task) {
        TaskPlanVo taskPlan  = JacksonUtil.parseObject(task, TaskPlanVo.class);
        if (null == taskPlan) {
            return CommonResponse.error("任务不能为空！！");
        }
        // 从缓存中拿取所有的卫星缓存
        Map<Object, Object> satelliteMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_BSATELLITE);
        Long curUserId = AuthUtil.getUserInfo(request).getId();
        //先找出所有运管人员
        Long roleId = roleService.getRoleIdByName(GlobalConstant.MAINTAIN_ROLE_NAME);
        List<SUser> userList = userService.getUserByRoleId(roleId);
        Map<Long, SUser> userMap  =  userList.stream().collect(Collectors.toMap(SUser::getId, e -> e));
        
        /*校验参数准确性*/
        Object satelliteObj = satelliteMap.get(String.valueOf(taskPlan.getSatelliteId()));
        if (null == satelliteObj) {
            return CommonResponse.error((String.format("卫星ID错误【%s】",taskPlan.getSatelliteId())));
        }
        TaskTypeEnum taskTypeEnum = TaskTypeEnum.getEnumByType(taskPlan.getTaskType());
        if (null == taskTypeEnum) {
           return CommonResponse.error(String.format("任务类型不匹配【%s】",taskPlan.getTaskType()));
        }
        List<StationDetailInfoVo> stationDetailList = stationService.getStationDetailInfo(taskPlan.getStationId());
        HashSet<String> functions = new HashSet<>();
        stationDetailList.forEach(detail -> {
            functions.addAll(Arrays.asList(detail.getFunction().split("\\|")));
        });
        if (!functions.contains(taskTypeEnum.getDesc())) {
            return CommonResponse.error(String.format("当前地面不支持【%s】", taskTypeEnum.getDesc()));
            
        }
        if(ObjectUtils.isNotEmpty(taskPlan.getCaretakerUserId())
            && null == userMap.get(taskPlan.getCaretakerUserId())) {
            return CommonResponse.error(String.format("运管人员id错误【%s】",taskPlan.getCaretakerUserId()));
        }
        BSatellite satellite = JacksonUtil.parseObject(satelliteObj.toString(), BSatellite.class);
        saveTelemetryPlan(taskPlan, satellite, stationDetailList.get(0), curUserId);
        return CommonResponse.success();
    }
   
    /**
     * 圈次计划详情
     */
    @ResponseBody
    @RequestMapping("/detail")
    public CommonResponse<Object> detail(Long id) {
        if (id == null) {
        	return CommonResponse.validateError("传入的测控圈次id不能为空!");
        }
       List<RTelemetryPlanInstruction> daaList =  telemetryPlanInstructionService.lambdaQuery()
        .eq(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.TELEMETRY_PLAN.getType())
        .eq(RTelemetryPlanInstruction::getTelemetryPlanId, id)
        .orderByAsc(RTelemetryPlanInstruction::getSort).list();
        return CommonResponse.success(daaList);
    }
    
    
    /**
     * 圈次应急
     */
    @ResponseBody
    @RequestMapping("/emergency")
    public CommonResponse<Object> emergency(Long telemetryPlanId) {
        BTelemetryPlan plan =  telemetryPlanService.lambdaQuery()
            .eq(BTelemetryPlan::getId, telemetryPlanId).one();
        if (telemetryPlanId == null) {
            return CommonResponse.validateError("传入的测控圈次id不能为空!");
        }
        
        BStation statcion  = stationService.lambdaQuery().eq(BStation::getId, plan.getStationId()).one();
        BProviderServiceNotify service = providerServiceNotifyService.lambdaQuery().eq(BProviderServiceNotify::getProviderId, statcion.getProviderId())
            .eq(BProviderServiceNotify::getFunCode, HuanYuApiEnum.EMERGENCY_APPLY.getFunCode()).one();
        BSatellite satellite  = satelliteService.lambdaQuery().eq(BSatellite::getId, plan.getSatelliteId()).one();
        
        ReqEmergencyApplyVo reqVo = new ReqEmergencyApplyVo();
        reqVo.setSatelliteCatlogNum(satellite.getStationCatalogNumber());
        reqVo.setToken(plan.getId().toString());
        
        ReqEmergencyApplyDetailVo reqDtlVo = new ReqEmergencyApplyDetailVo();
        reqDtlVo.setStart(plan.getScheduledStartTime());
        reqDtlVo.setEnd(plan.getScheduledEndTime());
        reqVo.setTtc(reqDtlVo);
        
        ReqEmergencyApplyHeaderVo reqHeader = new ReqEmergencyApplyHeaderVo();
        List<ReqEmergencyApplyVo> reqVoList = new ArrayList<>();
        reqVoList.add(reqVo);
        reqHeader.setApplications(reqVoList);
        String desc = "申请使用应急设备";
        plan.setDescription(StringUtils.isEmpty(plan.getDescription())?desc:plan.getDescription().concat(desc));
        telemetryPlanService.updateById(plan);
        Object result =  SatHttpUtil.execute(service, reqHeader, null);
        rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.INFORMATION_API_PUSH, new HttpMessage(service, reqHeader, result), 0L,plan.getSatelliteId()));
        return CommonResponse.success();
    }

    /**
     * 添加或修改圈次描述
     */
    @ResponseBody
    @RequestMapping("/saveOrUpdatePlanDescription")
    public CommonResponse<Object> saveOrUpdatePlanDescription(BTelemetryPlan plan) {
        Long id = plan.getId();
        if (id == null) {
            return CommonResponse.validateError("测控圈次ID不能为空！");
        }
        String description = plan.getDescription();

        telemetryPlanService.lambdaUpdate()
                .set(BTelemetryPlan::getDescription, description)
                .eq(BTelemetryPlan::getId, id).update();

        return CommonResponse.success();
    }

    /**
     * 通过telemetryPlanId获取对应的ScheduleJob
     */
    private void removeScheduleJobByPlanId(Long ... telemetryPlanId) {
        List<SScheduleJob> scheduleJob = this.getScheduleJobByPlanId(telemetryPlanId);
        if (CollectionUtil.isNotEmpty(scheduleJob)) {
            for (SScheduleJob jbo : scheduleJob) {
                scheduleJobService.delete(jbo.getId());
            }
        }
    }

    /**
     * 通过telemetryPlanId获取对应的ScheduleJob
     */
    private List<SScheduleJob> getScheduleJobByPlanId(Long ... telemetryPlanId) {
        List<String> paramList = new ArrayList<>();
        String paramFmt = "{\"id\":%s}";
        for (Long id : telemetryPlanId) {
            paramList.add(String.format(paramFmt, id));
        }
        return scheduleJobService.lambdaQuery()
                .eq(SScheduleJob::getMethodName, "sendTelemetryPlanToDingTalk")
                .in(SScheduleJob::getInvokeParam, paramList).list();
    }
    
    /**
     * 移除数传任务
     * @param id
     * @return
     */
    @ResponseBody
    @RequestMapping("/batchRemove")
    public CommonResponse<Object> batchRemove(@RequestParam("ids") LinkedList<Long> ids) {
        if(CollectionUtils.isEmpty(ids)) {
            return CommonResponse.error("请填写需要移除的圈次ID");
        }
        /* 先找到对应指令 */
        List<RTelemetryPlanInstruction> insList = planInstructionService.lambdaQuery()
                .select(RTelemetryPlanInstruction::getId)
                .in(RTelemetryPlanInstruction::getTelemetryPlanId, ids)
                .list();
        if(!CollectionUtils.isEmpty(insList)) {
            List<Long> insIdList = insList.stream().map(RTelemetryPlanInstruction::getId).collect(Collectors.toList());
            /* 删除数传任务指令日志，否则关联查询会报错 */
            planInstructionLogService.lambdaUpdate()
                    .in(STelemetryPlanInstructionLog::getInstructionId, insIdList)
                    .remove();
            /* 删除对应遥测圈次中数传任务指令 */
            planInstructionService.lambdaUpdate()
                    .in(RTelemetryPlanInstruction::getId, insIdList)
                    .remove();
        }
        removeScheduleJobByPlanId(ids.toArray(new Long[] {}));
        telemetryPlanService.removeByIds(ids);
        return CommonResponse.success();
    }
    
    @ResponseBody
    @RequestMapping(value = "/getTelemetryPlanIns", method = RequestMethod.POST)
    public CommonResponse<Object> listPage(@RequestParam Long telemetryPlanId ) {
        return CommonResponse
            .success(telemetryPlanInstructionService.lambdaQuery().eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlanId)
                .orderByDesc(RTelemetryPlanInstruction::getSort).list());
    }
}
