package com.ht.cloud.controller;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.Streams.ArrayCollector;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alibaba.druid.util.StringUtils;
import com.alibaba.nacos.client.naming.utils.CollectionUtils;
import com.baomidou.mybatisplus.core.incrementer.DefaultIdentifierGenerator;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.HttpMessage;
import com.ht.cloud.constant.GlobalConstant;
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
import com.ht.cloud.enums.InsSendTypeEnum;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.enums.TaskTypeEnum;
import com.ht.cloud.enums.hy.HuanYuApiEnum;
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
import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.ZipUtil;

/**
 * 测控计划Controller
 */

@RestController
@RequestMapping("/telemetryPlan")
public class TelemetryPlanController {
    @Autowired
    private IBTelemetryPlanService telemetryPlanService;
    @Autowired
    private ISScheduleJobService scheduleJobService;
    @Autowired
    private ISUserService userService;
    @Autowired
    private IBCaretakerPlanManaageService caretakerPlanManageService;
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
    @Autowired
    private IBProviderServiceNotifyService providerServiceNotifyService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private RocketMQService rocketMQService;

    private DefaultIdentifierGenerator orderlyIdGenerator = new DefaultIdentifierGenerator();

    @RequestMapping(value = "/saveBatch", method = RequestMethod.POST)
    public CommonResponse<Object> saveBatch(HttpServletRequest request, String task) {
        LinkedList<TaskPlanVo> taskPlanList = JacksonUtil.parseObject(task, new TypeReference<LinkedList<TaskPlanVo>>() {
        });
        if (CollectionUtils.isEmpty(taskPlanList)) {
            return CommonResponse.error("任务规划列表不能为空！！");
        }

        taskPlanList.sort(Comparator.comparing(TaskPlanVo::getScheduledStartTime));

        Long mergeId = orderlyIdGenerator.nextId(this);
        Map<Long, Long> mergeIdMap = new HashMap<>();
        for (int index = 0; index < taskPlanList.size(); index++) {
            TaskPlanVo item = taskPlanList.get(index);
            //手动合并，直接替换ID
            if (ObjectUtils.isNotEmpty(item.getMergeId())) {
                if (null == mergeIdMap.get(item.getMergeId())) {
                    mergeIdMap.put(item.getMergeId(), mergeId);
                    mergeId = orderlyIdGenerator.nextId(this);
                }
                item.setMergeId(mergeIdMap.get(item.getMergeId()));
            }
        }
        // 从缓存中拿取所有的卫星缓存
        StringBuffer info = new StringBuffer();
        Long curUserId = AuthUtil.getUserInfo(request).getId();
        //先找出所有运管人员
        Long roleId = roleService.getRoleIdByName(GlobalConstant.MAINTAIN_ROLE_NAME);
        List<SUser> userList = userService.getUserByRoleId(roleId);
        Map<Long, SUser> userMap = userList.stream().collect(Collectors.toMap(SUser::getId, e -> e));
        /*校验参数准确性*/
        for (int index = 0; index < taskPlanList.size(); index++) {
            TaskPlanVo taskPlan = taskPlanList.get(index);
            final int fIndex = index + 1;
            BSatellite satellite  = satelliteService.getById(taskPlan.getSatelliteId());
            if (null == satellite) {
                info.append(String.format("序号：%s , 卫星ID错误【%s】\r\n", fIndex, taskPlan.getSatelliteId()));
                continue;
            }
            TaskTypeEnum taskTypeEnum = TaskTypeEnum.getEnumByType(taskPlan.getTaskType());
            if (null == taskTypeEnum) {
                info.append(String.format("序号：%s , 任务类型不匹配【%s】\r\n", fIndex, taskPlan.getTaskType()));
                continue;
            }
            List<StationDetailInfoVo> stationDetailList = stationService.getStationDetailInfo(taskPlan.getReceiveStationId());
            HashSet<String> functions = new HashSet<>();
            stationDetailList.forEach(detail -> {
                functions.addAll(Arrays.asList(detail.getFunction().split("\\|")));
            });
            if (!functions.contains(taskTypeEnum.getDesc())) {
                info.append(String.format("序号：%s , 当前地面不支持【%s】\r\n", fIndex, taskTypeEnum.getDesc()));
                continue;
            }
            if (ObjectUtils.isNotEmpty(taskPlan.getCaretakerUserId())
                    && null == userMap.get(taskPlan.getCaretakerUserId())) {
                info.append(String.format("序号：%s , 运管人员id错误【%s】\r\n", fIndex, taskPlan.getCaretakerUserId()));
                continue;
            }
            saveTelemetryPlan(taskPlan, satellite, stationDetailList.get(0), curUserId);
        }
        if (info.length() == 0) {
            return CommonResponse.success();
        }
        return CommonResponse.error(info.toString());
    }

    @RequestMapping(value = "/queryPlanByParam", method = RequestMethod.POST)
    public CommonResponse<Object> queryPlan(
            @RequestParam("satelliteId") Long satelliteId
            , @RequestParam("stationId") Long stationId
            , @RequestParam("scheduledStartTime") LocalDateTime scheduledStartTime
            , @RequestParam("scheduledEndTime") LocalDateTime scheduledEndTime) {

        List<BTelemetryPlan> queryList = telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getReceiveStationId, stationId)
                .eq(BTelemetryPlan::getSatelliteId, satelliteId)
                .eq(BTelemetryPlan::getScheduledStartTime, scheduledStartTime)
                .eq(BTelemetryPlan::getScheduledEndTime, scheduledEndTime).list();
        if (CollectionUtils.isEmpty(queryList)) {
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
        ety.setSendStationId(taskPlan.getReceiveStationId());
        ety.setUpdateTime(DateUtil.nowWithoutMillisecond());
        if (null == taskPlan.getId()) {
            BeanUtils.copyProperties(taskPlan, ety, "actualStartTime", "actualEndTime");
            ety.setIsAutoAdd(false);
            // 设置圈次名称
            ety.setCode(getCode(satellite.getEnName(), taskPlan.getScheduledStartTime()));
        } else {
            BeanUtils.copyProperties(taskPlan, ety);
        }
        telemetryPlanService.saveOrUpdate(ety);
        removeScheduleJobByPlanId(ety.getId());
        saveScheduleJob(ety, satellite, curUserId);
        //手动指定运管人员
        if (ObjectUtils.isNotEmpty(taskPlan.getCaretakerUserId())) {
            BCaretakerPlanManaage addPlanMag = new BCaretakerPlanManaage();
            addPlanMag.setCaretakerUserId(taskPlan.getCaretakerUserId());
            addPlanMag.setPlanType(TaskTypeEnum.TELEMETRY_PLAN.getType());
            addPlanMag.setPlanId(ety.getId());
            addPlanMag.setSatelliteId(ety.getSatelliteId());
            caretakerPlanManageService.manuallyAssignToCaretakerUser(addPlanMag);
        }
        if (!CollectionUtils.isEmpty(taskPlan.getDetailList())) {
            List<Long> unRemoveInsId = new ArrayList<>();
            RTelemetryPlanInstruction lastIns = telemetryPlanInstructionService.lambdaQuery()
                    .eq(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.TELEMETRY_PLAN.getType())
                    .eq(RTelemetryPlanInstruction::getTelemetryPlanId, ety.getId()).orderByDesc(RTelemetryPlanInstruction::getSort).last("limit 1 offset 0").one();
            Integer sortIndex = null == lastIns ? 1 : lastIns.getSort();
            List<RTelemetryPlanInstruction> telInsList = new ArrayList<>();
            for (TaskPlanDetailVo detail : taskPlan.getDetailList()) {
                if (null != detail.getTelemetryPlanInsId()) {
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
                    .notIn(!unRemoveInsId.isEmpty(), RTelemetryPlanInstruction::getId, unRemoveInsId).remove();
            telemetryPlanInstructionService.saveBatch(telInsList);
        } else {
            telemetryPlanInstructionService.lambdaUpdate()
                    .eq(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.TELEMETRY_PLAN.getType())
                    .eq(RTelemetryPlanInstruction::getTelemetryPlanId, ety.getId()).remove();
        }
        return ety;
    }

    private void saveCustomRTelemetryPlanInfo(List<RTelemetryPlanInstruction> telInsList, TaskPlanDetailVo detail,
                                              BTelemetryPlan ety, Long curUserId, Long satelliteId, Integer sortIndex) {
        //如果包含指令
        if (null != detail.getDataBlock()) {
            TaskPlanCustomBlockVo customBlock = detail.getDataBlock();
            telInsList.add(generateTelemetryPlanInstruction(detail.getInstructionSendType(), customBlock.getContent(), customBlock.getDescription(),
                    detail.getInsType(), TaskTypeEnum.TELEMETRY_PLAN, sortIndex + 1, null, ety.getId(), ety.getId(), curUserId, satelliteId));
        }
    }

    /**
     * 通过telemetryPlanId获取对应的ScheduleJob
     */
    private void saveScheduleJob(BTelemetryPlan ety, BSatellite satellite, Long curUserId) {
        // 新建对应圈次quartz任务
        SScheduleJob tempScheduleJob = new SScheduleJob();
        LocalDateTime startTime = ety.getScheduledStartTime();
//           startTime = LocalDateTime.now().plusMinutes(10);
        startTime = startTime.minusMinutes(SystemGlobalConstant.MIN_AHEAD_OF_SCHEDULE);
        tempScheduleJob.setJobName(satellite.getCnName() + "入境提示消息" + startTime + "tid:" + ety.getId());
        tempScheduleJob.setCronExpression(DateUtil.toCorn(startTime));
        tempScheduleJob.setBeanName("quartzJob");
        tempScheduleJob.setMethodName("sendTelemetryPlanToDingTalk");
        tempScheduleJob.setStatus(1);
        tempScheduleJob.setDeleteFlag(0);
        tempScheduleJob.setCreatedTime(LocalDateTime.now());
        tempScheduleJob.setCreatorId(curUserId);
        tempScheduleJob.setInvokeParam("{\"id\":" + ety.getId() + "}");
        scheduleJobService.add(tempScheduleJob);
    }

    private RTelemetryPlanInstruction generateTelemetryPlanInstruction(Integer instructionSendType, String content, String description, Integer insType,
                                                                       TaskTypeEnum taskTypeEnum, Integer sort, Long insId, Long taskId, Long telemetryPlanId, Long curUserId, Long satelliteId) {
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
                                                 BTelemetryPlan ety, Long curUserId, Long satelliteId, Integer sortIndex) {
        //如果包含指令
        if (null != detail.getInsId()) {
            BInstruction ins = instructionService.lambdaQuery()
                    .eq(BInstruction::getSatelliteId, satelliteId)
                    .eq(BInstruction::getIsDisable, false)
                    .eq(BInstruction::getId, detail.getInsId()).one();
            telInsList.add(generateTelemetryPlanInstruction(detail.getInstructionSendType(), ins.getContent(), ins.getName(),
                    ins.getType(), TaskTypeEnum.TELEMETRY_PLAN, sortIndex + 1, ins.getId(), ety.getId(), ety.getId(), curUserId, satelliteId));
        }
    }


    /**
     * 创建或更新测控圈次
     */
    @RequestMapping("/update")
    public CommonResponse<Object> update(HttpServletRequest request, @RequestBody TaskPlanVo taskPlan) {
        // 从缓存中拿取所有的卫星缓存
        Long curUserId = AuthUtil.getUserInfo(request).getId();
        //先找出所有运管人员
        Long roleId = roleService.getRoleIdByName(GlobalConstant.MAINTAIN_ROLE_NAME);
        List<SUser> userList = userService.getUserByRoleId(roleId);
        Map<Long, SUser> userMap = userList.stream().collect(Collectors.toMap(SUser::getId, e -> e));
        BSatellite satellite  = satelliteService.getById(taskPlan.getSatelliteId());
        /*校验参数准确性*/
        if (null == satellite) {
            return CommonResponse.error((String.format("卫星ID错误【%s】", taskPlan.getSatelliteId())));
        }
        TaskTypeEnum taskTypeEnum = TaskTypeEnum.getEnumByType(taskPlan.getTaskType());
        if (null == taskTypeEnum) {
            return CommonResponse.error(String.format("任务类型不匹配【%s】", taskPlan.getTaskType()));
        }
        List<StationDetailInfoVo> stationDetailList = stationService.getStationDetailInfo(taskPlan.getReceiveStationId());
        HashSet<String> functions = new HashSet<>();
        stationDetailList.forEach(detail -> {
            functions.addAll(Arrays.asList(detail.getFunction().split("\\|")));
        });
        if (!functions.contains(taskTypeEnum.getDesc())) {
            return CommonResponse.error(String.format("当前地面不支持【%s】", taskTypeEnum.getDesc()));

        }
        if (ObjectUtils.isNotEmpty(taskPlan.getCaretakerUserId())
                && null == userMap.get(taskPlan.getCaretakerUserId())) {
            return CommonResponse.error(String.format("运管人员id错误【%s】", taskPlan.getCaretakerUserId()));
        }
        saveTelemetryPlan(taskPlan, satellite, stationDetailList.get(0), curUserId);
        return CommonResponse.success();
    }


    /**
     * 合并圈次
     */
    @RequestMapping("/merge")
    public CommonResponse<Object> merge(HttpServletRequest request, @RequestParam Long receiveStationId, @RequestParam Long sendStationId, Long[] mergeIds) {
        if (null == receiveStationId
                || null == sendStationId) {
            return CommonResponse.error("测控接收/指令发送 地面站必须填写！！");
        }

        if (null == mergeIds
                || mergeIds.length <= 1) {
            return CommonResponse.error("合并圈次最低为2圈！！");
        }
        List<BTelemetryPlan> planList = telemetryPlanService.lambdaQuery().in(BTelemetryPlan::getId, mergeIds)
                .isNull(BTelemetryPlan::getMergeDetail)
                .isNull(BTelemetryPlan::getActualStartTime)
                .orderByAsc(BTelemetryPlan::getScheduledStartTime).list();
        if (planList.size() != mergeIds.length) {
            return CommonResponse.error("合并圈次ID错误！！");
        }
        BTelemetryPlan firstEty = planList.get(0);
        BTelemetryPlan ety = new BTelemetryPlan();
        planList.forEach(item -> {
            item.setReceiveStation(stationService.getById(item.getReceiveStationId()));
            item.setSendStation(stationService.getById(item.getSendStationId()));
            item.setSatellite(satelliteService.getById(item.getSatelliteId()));
        });

        planList.sort((item1, item2) -> Double.valueOf(item2.getMaxElevation()).compareTo(Double.valueOf(item1.getMaxElevation())));
        //最大
        ety.setMaxElevation(planList.get(0).getMaxElevation());

        planList.sort(Comparator.comparing(item -> Double.valueOf(item.getMinElevation())));
        ety.setMinElevation(planList.get(0).getMinElevation());

        planList.sort((item1, item2) -> {
            return item2.getScheduledEndTime().compareTo(item1.getScheduledEndTime());
        });
        ety.setScheduledEndTime(planList.get(0).getScheduledEndTime());
        ety.setScheduledStartTime(firstEty.getScheduledStartTime());
        ety.setSatelliteId(firstEty.getSatelliteId());
        ety.setStatus(1);
        ety.setReceiveStationId(receiveStationId);
        ety.setSendStationId(sendStationId);
        ety.setPlanType(1);
        planList.sort(Comparator.comparing(BTelemetryPlan::getScheduledStartTime));
        ety.setMergeDetail(JacksonUtil.toJsonString(planList));
        ety.setUpdateTime(DateUtil.nowWithoutMillisecond());
        ety.setIsAutoAdd(false);
        ety.setCode(firstEty.getCode());
        ety.setCaretakerUserId(firstEty.getCaretakerUserId());
        telemetryPlanService.saveOrUpdate(ety);

        Long[] planIds = planList.stream().map(BTelemetryPlan::getId).collect(new ArrayCollector<Long>(Long.class));
        //移除旧过境通报任务
        removeScheduleJobByPlanId(planIds);
        Long curUserId = AuthUtil.getUserInfo(request).getId();
        BSatellite satellite = satelliteService.getById(ety.getSatelliteId());
        saveScheduleJob(ety, satellite, curUserId);

        List<RTelemetryPlanInstruction> planIns = telemetryPlanInstructionService.lambdaQuery()
                .eq(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.TELEMETRY_PLAN.getType())
                .in(RTelemetryPlanInstruction::getTelemetryPlanId, planIds).orderByAsc(RTelemetryPlanInstruction::getTelemetryPlanId).list();
        if (CollectionUtil.isNotEmpty(planIns)) {
            for (int index = 0; index < planIns.size(); index++) {
                RTelemetryPlanInstruction ins = planIns.get(index);
                ins.setTelemetryPlanId(ety.getId());
                ins.setSort(index + 1);
            }
            Long[] insIds = planIns.stream().map(RTelemetryPlanInstruction::getId).collect(new ArrayCollector<Long>(Long.class));
            telemetryPlanInstructionService.lambdaUpdate().in(RTelemetryPlanInstruction::getId, insIds).remove();
            telemetryPlanInstructionService.saveBatch(planIns);
        }
        telemetryPlanService.lambdaUpdate().in(BTelemetryPlan::getId, mergeIds).remove();
        return CommonResponse.success();
    }


    /**
     * 圈次应急
     */
    @RequestMapping("/emergency")
    public CommonResponse<Object> emergency(Long telemetryPlanId) {
        BTelemetryPlan plan = telemetryPlanService.lambdaQuery()
                .eq(BTelemetryPlan::getId, telemetryPlanId).one();
        if (telemetryPlanId == null) {
            return CommonResponse.validateError("传入的测控圈次id不能为空!");
        }

        BStation station = stationService.lambdaQuery().eq(BStation::getId, plan.getReceiveStationId()).one();
        BProviderServiceNotify service = providerServiceNotifyService.lambdaQuery().eq(BProviderServiceNotify::getProviderId, station.getProviderId())
                .eq(BProviderServiceNotify::getFunCode, HuanYuApiEnum.EMERGENCY_APPLY.getFunCode()).one();
        BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, plan.getSatelliteId()).one();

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
        plan.setDescription(StringUtils.isEmpty(plan.getDescription()) ? desc : plan.getDescription().concat(desc));
        telemetryPlanService.updateById(plan);
        Object result = SatHttpUtil.execute(service, reqHeader, null);
        rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.INFORMATION_API_PUSH, new HttpMessage(service, reqHeader, result), 0L, plan.getSatelliteId()));
        return CommonResponse.success();
    }

    /**
     * 添加或修改圈次描述
     */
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
    private void removeScheduleJobByPlanId(Long... telemetryPlanId) {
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
    private List<SScheduleJob> getScheduleJobByPlanId(Long... telemetryPlanId) {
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
     *
     * @param ids
     * @return
     */
    @RequestMapping("/batchRemove")
    public CommonResponse<Object> batchRemove(@RequestParam("ids") LinkedList<Long> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return CommonResponse.error("请填写需要移除的圈次ID");
        }
        /* 先找到对应指令 */
        List<RTelemetryPlanInstruction> insList = planInstructionService.lambdaQuery()
                .select(RTelemetryPlanInstruction::getId)
                .in(RTelemetryPlanInstruction::getTelemetryPlanId, ids)
                .list();
        if (!CollectionUtils.isEmpty(insList)) {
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
        removeScheduleJobByPlanId(ids.toArray(new Long[]{}));
        telemetryPlanService.removeByIds(ids);
        return CommonResponse.success();
    }

    @RequestMapping(value = "/getTelemetryPlanIns", method = RequestMethod.POST)
    public CommonResponse<Object> getTelemetryPlanIns(@RequestParam Long id) {
        if (id == null) {
            return CommonResponse.validateError("传入的测控圈次id不能为空!");
        }
        List<RTelemetryPlanInstruction> dataList = telemetryPlanInstructionService.lambdaQuery()
                .eq(RTelemetryPlanInstruction::getTelemetryPlanId, id)
                .orderByAsc(RTelemetryPlanInstruction::getSort).list();
        return CommonResponse.success(dataList);
    }
    
    @RequestMapping(value = "/getUploadInstructions", method = RequestMethod.POST)
    public CommonResponse<Object> getUploadInstructions(@RequestParam(required = true) Long satelliteId) {
        List<RTelemetryPlanInstruction> dataList = telemetryPlanInstructionService.lambdaQuery()
                .select(RTelemetryPlanInstruction::getId,
                    RTelemetryPlanInstruction::getDescription,
                    RTelemetryPlanInstruction::getContent,
                    RTelemetryPlanInstruction::getSendStatus,
                    RTelemetryPlanInstruction::getSendDesc)
                .eq(RTelemetryPlanInstruction::getSatelliteId, satelliteId)
                .eq(RTelemetryPlanInstruction::getInstructionSendType, InsSendTypeEnum.UPLOAD_SEND.getType())
                .orderByAsc(RTelemetryPlanInstruction::getSort).list();
        return CommonResponse.success(ZipUtil.gzip(JacksonUtil.toJsonString(dataList), StandardCharsets.UTF_8.displayName()));
    }

    /**
     * 添加/编辑圈次指令
     *
     * @param planInstruction 圈次指令对象
     */
    @RequestMapping("/saveOrUpdatePlanIns")
    public CommonResponse<?> saveOrUpdatePlanIns(HttpServletRequest request, @RequestBody RTelemetryPlanInstruction planInstruction) {
        Long telemetryPlanId = planInstruction.getTelemetryPlanId();
        BTelemetryPlan telemetryPlan = this.telemetryPlanService.getById(telemetryPlanId);
        if (ObjectUtil.isNull(telemetryPlan)) {
            return CommonResponse.error("测控圈次不存在！");
        }

        LocalDateTime actualEndTime = telemetryPlan.getActualEndTime();
        if (ObjectUtil.isNotNull(actualEndTime)) {
            return CommonResponse.error("测控圈次已过境！");
        }

        Long planInsId = planInstruction.getId();
        /* 是否为创建圈次指令 */
        boolean isCreate = ObjectUtil.isNull(planInsId);

        /* 设置指令操作人 */
        Long userId = AuthUtil.getUserInfo(request).getId();
        planInstruction.setInsertUserId(userId);

        if (isCreate) {
            /* 创建圈次指令case */
            // 自动添加指令到末尾
            List<RTelemetryPlanInstruction> planInstructions = this.planInstructionService.lambdaQuery()
                    .select(RTelemetryPlanInstruction::getSort)
                    .orderByDesc(RTelemetryPlanInstruction::getSort)
                    .list();

            int lastSort = 0;
            if (CollectionUtil.isNotEmpty(planInstructions)) {
                lastSort = planInstructions.get(0).getSort();
            }
            planInstruction.setSort(++lastSort);
            planInstruction.setInsertTime(LocalDateTime.now());
        } else {
            /* 编辑圈次指令case */
            /* 获取原圈次指令 */
            RTelemetryPlanInstruction originPlanIns = this.planInstructionService.getById(planInsId);
            boolean isHandled = !InstructionStatusEnum.HANDLE_WAITING.getStatus().equals(originPlanIns.getSendStatus());

            /* 判断指令是否可被删除 */
            if (isHandled) {
                return CommonResponse.error("对应圈次指令已处理，无法编辑！");
            }
            /* 删除原圈次指令 */
            this.planInstructionService.removeById(planInsId);
            planInstruction.setSort(originPlanIns.getSort());
            planInstruction.setUpdateTime(LocalDateTime.now());
        }

        /* 创建圈次指令 */
        planInstruction.setSendType(1); // 自动上注
        planInstruction.setInstructionSendType(1); // 自动发送
        planInstruction.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
        planInstruction.setResendCount(0);
        this.planInstructionService.save(planInstruction);
        return CommonResponse.success();
    }

    /**
     * 保存数据上注指令
     * @param request
     * @param planInstruction
     * @return
     */
    @RequestMapping("/saveUploadInstruction")
    public CommonResponse<?> saveUploadInstructions(HttpServletRequest request, @RequestBody RTelemetryPlanInstruction planInstruction) {
        if(ObjectUtil.isEmpty(planInstruction.getSatelliteId())) {
            return CommonResponse.error("卫星ID必传");
        }
        if(ObjectUtil.isEmpty(planInstruction.getInstructionId())) {
            return CommonResponse.error("指令ID必传");
        }
        BInstruction instruction = instructionService.getById(planInstruction.getInstructionId());
        if(ObjectUtil.isEmpty(instruction)) {
            return CommonResponse.error("指令不存在："+planInstruction.getInstructionId());
        }
        /* 设置指令操作人 */
        Long userId = AuthUtil.getUserInfo(request).getId();
        planInstruction.setInsertUserId(userId);
        // 自动添加指令到头部
        RTelemetryPlanInstruction lastIns  = this.planInstructionService.lambdaQuery()
                .select(RTelemetryPlanInstruction::getSort)
                .eq(RTelemetryPlanInstruction::getSatelliteId,planInstruction.getSatelliteId())
                .eq(RTelemetryPlanInstruction::getInstructionSendType,InsSendTypeEnum.UPLOAD_SEND.getType())
                .eq(RTelemetryPlanInstruction::getSendStatus,InstructionStatusEnum.HANDLE_WAITING.getStatus())
                .orderByAsc(RTelemetryPlanInstruction::getSort)
                .last("limit 1 offset 0")
                .one();
        int lastSort = 0;
        if (ObjectUtil.isNotEmpty(lastIns)) {
            lastSort =lastIns.getSort();
        }else {
            lastSort = planInstructionService.lambdaQuery()
                .eq(RTelemetryPlanInstruction::getInstructionSendType,InsSendTypeEnum.UPLOAD_SEND.getType())
                .eq(RTelemetryPlanInstruction::getSatelliteId,planInstruction.getSatelliteId())
                .count();
        }
        planInstruction.setInstructionType(instruction.getType());
        planInstruction.setDescription(instruction.getName());
        planInstruction.setContent(instruction.getContent());
        planInstruction.setInstructionId(instruction.getId());
        this.planInstructionService.updateUploadInstructionSort(planInstruction.getSatelliteId(),lastSort);
        planInstruction.setSort(lastSort);
        planInstruction.setInsertTime(LocalDateTime.now());
        /* 创建圈次指令 */
        planInstruction.setSendType(1); // 自动上注
        planInstruction.setInstructionSendType(InsSendTypeEnum.UPLOAD_SEND.getType()); // 软件上注
        planInstruction.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
        planInstruction.setResendCount(0);
        this.planInstructionService.save(planInstruction);
        return CommonResponse.success();
    }
    
    /**
     * 删除圈次指令
     *
     * @param planInsId 圈次指令id
     */
    @RequestMapping("/removePlanIns")
    public CommonResponse<?> removePlanIns(Long planInsId) {
        /* 获取原指令信息 */
        RTelemetryPlanInstruction planInstruction = this.planInstructionService.getById(planInsId);
        if(ObjectUtil.isEmpty(planInstruction)) {
            return CommonResponse.error("圈次指令不存在");
        }
        Integer sendStatus = planInstruction.getSendStatus();
        boolean isHandled = !InstructionStatusEnum.HANDLE_WAITING.getStatus().equals(sendStatus);
        /* 判断指令是否可被删除 */
        if (isHandled) {
            return CommonResponse.error("对应圈次指令已处理，无法删除！");
        }

        boolean isRemoved = this.planInstructionService.removeById(planInsId);
        if (!isRemoved) {
            return CommonResponse.error("圈次指令删除失败！");
        }
        return CommonResponse.success();
    }
}
