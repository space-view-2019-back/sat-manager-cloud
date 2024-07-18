package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.ObjectUtil;
import com.alibaba.druid.util.StringUtils;
import com.alibaba.nacos.client.naming.utils.CollectionUtils;
import com.baomidou.mybatisplus.core.incrementer.DefaultIdentifierGenerator;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.HttpMessage;
import com.ht.cloud.model.dto.SaveAutoJobDto;
import com.ht.cloud.model.dto.task.BatchSaveTelemetryInsDTO;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.*;
import com.ht.cloud.model.enums.hy.HuanYuApiEnum;
import com.ht.cloud.model.vo.*;
import com.ht.cloud.model.vo.hy.ReqEmergencyApplyDetailVO;
import com.ht.cloud.model.vo.hy.ReqEmergencyApplyHeaderVO;
import com.ht.cloud.model.vo.hy.ReqEmergencyApplyVO;
import com.ht.cloud.service.*;
import com.ht.cloud.service.feign.SatInstructionFeignService;
import com.ht.cloud.utils.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.Streams.ArrayCollector;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 测控计划Controller
 */

@RestController
@RequestMapping("/telemetryPlan")
public class TelemetryPlanController {

    @Autowired
    private ISUserService userService;

    @Autowired
    private UserController userController;

    @Autowired
    private SatelliteController satelliteController;

    @Autowired
    private RocketMQService rocketMQService;

    @Autowired
    private IBStationService stationService;

    @Autowired
    private IBProviderService providerService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IDEnumerateService enumerateService;

    @Autowired
    private IBInstructionService instructionService;

    @Autowired
    private ISScheduleJobService scheduleJobService;

    @Autowired
    private IBTelemetryPlanService telemetryPlanService;

    @Autowired
    private SatInstructionFeignService satInstructionFeignService;

    @Autowired
    private IBProviderServiceNotifyService providerServiceNotifyService;

    @Autowired
    private IRTelemetryPlanInstructionService planInstructionService;

    @Autowired
    private ISTelemetryPlanInstructionLogService planInstructionLogService;

    @Autowired
    private IRTelemetryPlanInstructionService telemetryPlanInstructionService;

    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;

    @Autowired
    private IBImagingTaskService imagingTaskService;


    @Autowired
    private IRedisService redisService;

    private final DefaultIdentifierGenerator orderlyIdGenerator = new DefaultIdentifierGenerator();


    @RequestMapping(value = "/saveBatch", method = RequestMethod.POST)
    @SaCheckPermission(value = "taskManagement:manage")
    public CommonResponse<Object> saveBatch(HttpServletRequest request, String task) {
        //###寰宇自动化通知
        LinkedList<TaskPlanVO> taskPlanList = JacksonUtil.parseObject(task, new TypeReference<LinkedList<TaskPlanVO>>() {
        });
        if (CollectionUtils.isEmpty(taskPlanList)) {
            return CommonResponse.error("任务规划列表不能为空！！");
        }

        taskPlanList.sort(Comparator.comparing(TaskPlanVO::getScheduledStartTime));

        Long mergeId = orderlyIdGenerator.nextId(this);
        Map<Long, Long> mergeIdMap = new HashMap<>();
        for (int index = 0; index < taskPlanList.size(); index++) {
            TaskPlanVO item = taskPlanList.get(index);
            // 手动合并，直接替换ID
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
        Long curUserId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        // 先找出所有运管人员
        Long satelliteId = taskPlanList.get(0).getSatelliteId();
        List<SUser> userList = userService.getUserByRoleName("运管人员", satelliteId);
        BSatellite satellite = satelliteService.getById(satelliteId);
        if (ObjectUtil.isNull(satellite)) {
            info.append(String.format("序号：%s , 卫星ID错误【%s】\r\n", 0, satelliteId));
            return CommonResponse.error(info.toString());
        }
        Map<Long, SUser> userMap = userList.stream().collect(Collectors.toMap(SUser::getId, e -> e));
        /*校验参数准确性*/
        for (int index = 0; index < taskPlanList.size(); index++) {
            TaskPlanVO taskPlan = taskPlanList.get(index);
            final int fIndex = index + 1;
            if (!taskPlan.getSatelliteId().equals(satelliteId)) {
                info.append(String.format("序号：%s , 卫星ID错误【%s】\r\n", fIndex, taskPlan.getSatelliteId()));
                continue;
            }
            TaskTypeEnum taskTypeEnum = TaskTypeEnum.getEnumByType(taskPlan.getTaskType());
            if (null == taskTypeEnum) {
                info.append(String.format("序号：%s , 任务类型不匹配【%s】\r\n", fIndex, taskPlan.getTaskType()));
                continue;
            }
            List<StationDetailInfoVO> stationDetailList = stationService.getStationDetailInfo(taskPlan.getReceiveStationId());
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
    @SaCheckPermission(value = "taskManagement:display")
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

    @SuppressWarnings("unchecked")
    private BTelemetryPlan saveTelemetryPlan(TaskPlanVO taskPlan, BSatellite satellite, StationDetailInfoVO StationDetailInfoVO, Long curUserId) {
        BTelemetryPlan ety = new BTelemetryPlan();
        /* 设置任务圈号 */
        Integer periodNumOffset = satellite.getPeriodNumOffset();
        if (ObjectUtil.isNotNull(periodNumOffset)) {
            String backendUrl = String.format("%s/sat-space-dynamics/propagate/propagatePeriodNumber", enumerateService.getValue("BACKEND_URL"));
            Map<String, String> paramsMap = new HashMap<>() {{
                put("satelliteId", satellite.getId().toString());
                put("taskStartTime", DateUtil.formatByDefault(taskPlan.getScheduledStartTime()));
            }};
            CommonResponse<Object> response = (CommonResponse<Object>) HttpUtil.requestByGateway(
                    HttpUtil.RequestType.POST_FORM,
                    backendUrl,
                    JacksonUtil.toJsonString(paramsMap),
                    null);
            ety.setPeriodNum(Integer.parseInt(response.getInfo().toString()));
        }

        /* 设置圈次信息 */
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
        providerServiceNotifyService.pushPlanServiceNotify(ety);
        removeScheduleJobByPlanId(ety.getId());
        saveScheduleJob(satellite, curUserId, ety);

        if (!CollectionUtils.isEmpty(taskPlan.getDetailList())) {
            List<Long> unRemoveInsId = new ArrayList<>();
            RTelemetryPlanInstruction lastIns = telemetryPlanInstructionService.lambdaQuery()
                    .eq(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.TELEMETRY_PLAN.getType())
                    .eq(RTelemetryPlanInstruction::getTelemetryPlanId, ety.getId()).orderByDesc(RTelemetryPlanInstruction::getSort).last("limit 1 offset 0").one();
            int sortIndex = null == lastIns ? 1 : lastIns.getSort();
            List<RTelemetryPlanInstruction> telInsList = new ArrayList<>();
            for (TaskPlanDetailVO detail : taskPlan.getDetailList()) {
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

    private void saveCustomRTelemetryPlanInfo(List<RTelemetryPlanInstruction> telInsList, TaskPlanDetailVO detail,
                                              BTelemetryPlan ety, Long curUserId, Long satelliteId, Integer sortIndex) {
        // 如果包含指令
        if (null != detail.getDataBlock()) {
            TaskPlanCustomBlockVO customBlock = detail.getDataBlock();
            telInsList.add(generateTelemetryPlanInstruction(detail.getInstructionSendType(), customBlock.getContent(), customBlock.getDescription(),
                    detail.getInsType(), TaskTypeEnum.TELEMETRY_PLAN, sortIndex + 1, null, ety.getId(), ety.getId(), curUserId, satelliteId));
        }
    }

    /**
     * 通过telemetryPlanId获取对应的ScheduleJob
     */
    @SaCheckPermission(value = "内部调用")
    @RequestMapping("/saveScheduleJob")
    private CommonResponse<?> saveScheduleJob(@RequestBody SaveAutoJobDto saveAutoJobDto) {
        if (!saveAutoJobDto.isRemove()) {
            List<Long> removeJobIdList = new ArrayList<>();
            saveAutoJobDto.getPlanDataMap().values().stream().forEach(bTelemetryPlans -> {
                removeJobIdList.addAll(bTelemetryPlans.stream().map(item -> item.getId()).collect(Collectors.toList()));
            });
            Long[] removeJobId = removeJobIdList.toArray(new Long[]{});
            removeScheduleJobByPlanId(removeJobId);
        }
        Map<Long, BSatellite> satelliteMap = satelliteService.lambdaQuery().in(BSatellite::getId, saveAutoJobDto.getPlanDataMap().keySet()).list().stream().collect(Collectors.toMap(BSatellite::getId, e -> e));
        satelliteMap.forEach((satKey, satellite) -> {
            saveAutoJobDto.getPlanDataMap().values().stream().forEach(bTelemetryPlans -> {
                saveScheduleJob(satellite, saveAutoJobDto.getCurUserId(), saveAutoJobDto.getPlanDataMap().get(satKey).toArray(new BTelemetryPlan[]{}));
            });
        });
        return CommonResponse.success();
    }

    private void saveScheduleJob(BSatellite satellite, Long curUserId, BTelemetryPlan... planList) {
        for (BTelemetryPlan ety : planList) {
            // 新建对应圈次quartz任务
            SScheduleJob tempScheduleJob = new SScheduleJob();
            LocalDateTime startTime = ety.getScheduledStartTime();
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

    }

    private RTelemetryPlanInstruction generateTelemetryPlanInstruction(Integer instructionSendType, String content, String description, InstructionTypeEnum insType,
                                                                       TaskTypeEnum taskTypeEnum, Integer sort, Long insId, Long taskId, Long telemetryPlanId, Long curUserId, Long satelliteId) {
        RTelemetryPlanInstruction addTelPlanIns = new RTelemetryPlanInstruction();
        addTelPlanIns.setDescription(description);
        addTelPlanIns.setInstructionType(insType);
        addTelPlanIns.setInstructionId(insId);
        addTelPlanIns.setInstructionSendType(instructionSendType);
        addTelPlanIns.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
        addTelPlanIns.setTaskType(taskTypeEnum.getType());
        addTelPlanIns.setSendType(1);// 1-自动上注
        addTelPlanIns.setSort(sort);
        addTelPlanIns.setTaskId(taskId);
        addTelPlanIns.setTelemetryPlanId(telemetryPlanId);
        addTelPlanIns.setInsertUserId(curUserId);
        addTelPlanIns.setInsertTime(LocalDateTime.now());
        addTelPlanIns.setContent(content);
        // 指令包装
        CommonResponse<String> generateRet = satInstructionFeignService.generateInstruction(satelliteId, content, addTelPlanIns.getInstructionType().getType());
        if (generateRet.isStatus()) {
            addTelPlanIns.setContentBlock(generateRet.getInfo());
        }
        return addTelPlanIns;
    }

    private void saveInsFormatRTelemetryPlanInfo(List<RTelemetryPlanInstruction> telInsList, TaskPlanDetailVO detail,
                                                 BTelemetryPlan ety, Long curUserId, Long satelliteId, Integer sortIndex) {
        // 如果包含指令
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
    @SaCheckPermission(value = "taskManagement:manage")
    public CommonResponse<Object> update(HttpServletRequest request, @RequestBody TaskPlanVO taskPlan) {
        // 从缓存中拿取所有的卫星缓存
        Long curUserId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        BSatellite satellite = satelliteService.getById(taskPlan.getSatelliteId());
        /*校验参数准确性*/
        if (null == satellite) {
            return CommonResponse.error((String.format("卫星ID错误【%s】", taskPlan.getSatelliteId())));
        }
        TaskTypeEnum taskTypeEnum = TaskTypeEnum.getEnumByType(taskPlan.getTaskType());
        if (null == taskTypeEnum) {
            return CommonResponse.error(String.format("任务类型不匹配【%s】", taskPlan.getTaskType()));
        }
        // 先找出所有运管人员
        List<SUser> userList = userService.getUserByRoleName("运管人员", taskPlan.getSatelliteId());
        Map<Long, SUser> userMap = userList.stream().collect(Collectors.toMap(SUser::getId, e -> e));

        List<StationDetailInfoVO> stationDetailList = stationService.getStationDetailInfo(taskPlan.getReceiveStationId());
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
    @SaCheckPermission(value = "taskManagement:manage")
    public CommonResponse<Object> merge(HttpServletRequest request,
                                        @RequestParam Long receiveStationId, @RequestParam Long sendStationId,
                                        Long[] mergeIds, Long combineId) {
        if (null == receiveStationId
                || null == sendStationId) {
            return CommonResponse.error("测控接收/指令发送 地面站必须填写！！");
        }
        if (null == mergeIds
                || mergeIds.length <= 1) {
            return CommonResponse.error("合并圈次最低为2圈！！");
        }
        List<BTelemetryPlan> planList = telemetryPlanService.lambdaQuery().in(BTelemetryPlan::getId, (Object[]) mergeIds)
                .isNull(BTelemetryPlan::getMergeDetail)
                .isNull(BTelemetryPlan::getActualStartTime)
                .orderByAsc(BTelemetryPlan::getScheduledStartTime).list();
        if (planList.size() != mergeIds.length) {
            return CommonResponse.error("合并圈次ID错误！！");
        }
        BTelemetryPlan firstEty = planList.get(0);
        BTelemetryPlan ety = new BTelemetryPlan();
        if (ObjectUtil.isNotNull(combineId)) {
            ety.setId(combineId);
        }
        planList.forEach(item -> {
            item.setReceiveStation(stationService.getById(item.getReceiveStationId()));
            item.setSendStation(stationService.getById(item.getSendStationId()));
            item.setSatellite(satelliteService.getById(item.getSatelliteId()));
        });

        planList.sort((item1, item2) -> Double.valueOf(item2.getMaxElevation()).compareTo(Double.valueOf(item1.getMaxElevation())));
        // 最大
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
        // 移除旧过境通报任务
        removeScheduleJobByPlanId(planIds);

        String token = ExtendedStpUtil.getToken(request);
        Long curUserId = null;
        if (StrUtil.isNotEmpty(token)) {
            curUserId = userController.getUserInfo(token).getId();
        }
        BSatellite satellite = satelliteService.getById(ety.getSatelliteId());
        saveScheduleJob(satellite, curUserId, ety);
        List<RTelemetryPlanInstruction> planIns = telemetryPlanInstructionService.lambdaQuery()
                .eq(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.TELEMETRY_PLAN.getType())
                .in(RTelemetryPlanInstruction::getTelemetryPlanId, (Object[]) planIds).orderByAsc(RTelemetryPlanInstruction::getTelemetryPlanId).list();
        if (CollectionUtil.isNotEmpty(planIns)) {
            for (int index = 0; index < planIns.size(); index++) {
                RTelemetryPlanInstruction ins = planIns.get(index);
                ins.setTelemetryPlanId(ety.getId());
                ins.setSort(index + 1);
            }
            Long[] insIds = planIns.stream().map(RTelemetryPlanInstruction::getId).collect(new ArrayCollector<>(Long.class));
            telemetryPlanInstructionService.lambdaUpdate().in(RTelemetryPlanInstruction::getId, (Object[]) insIds).remove();
            telemetryPlanInstructionService.saveBatch(planIns);
        }
        telemetryPlanService.lambdaUpdate().in(BTelemetryPlan::getId, (Object[]) mergeIds).remove();
        return CommonResponse.success();
    }

    /**
     * 合并拆分
     */
    @RequestMapping("/separateTasks")
    @SaCheckPermission(value = "taskManagement:manage")
    public CommonResponse<Object> separateTasks(@RequestParam Long combineId) {
        BTelemetryPlan telemetryPlan = telemetryPlanService.lambdaQuery()
                .eq(BTelemetryPlan::getId, combineId)
                .isNull(BTelemetryPlan::getActualStartTime)
                .isNotNull(BTelemetryPlan::getMergeDetail).last(SystemGlobalConstant.LAST_ONE).one();
        if (ObjectUtil.isEmpty(telemetryPlan)) {
            return CommonResponse.error("【测控】圈次存在错误ID");
        }
        List<BTelemetryPlan> planList = JacksonUtil.parseObject(telemetryPlan.getMergeDetail(), new TypeReference<List<BTelemetryPlan>>() {
        });
        telemetryPlanService.saveBatch(planList);
        telemetryPlanService.lambdaUpdate().eq(BTelemetryPlan::getId, combineId).remove();
        return CommonResponse.success();
    }


    /**
     * 圈次应急
     */
    @RequestMapping("/emergency")
    @SaCheckPermission(value = "taskManagement:manage")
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

        ReqEmergencyApplyVO reqVo = new ReqEmergencyApplyVO();
        reqVo.setSatelliteCatlogNum(satellite.getStationCatalogNumber());
        reqVo.setToken(plan.getId().toString());

        ReqEmergencyApplyDetailVO reqDtlVo = new ReqEmergencyApplyDetailVO();
        reqDtlVo.setStart(plan.getScheduledStartTime());
        reqDtlVo.setEnd(plan.getScheduledEndTime());
        reqVo.setTtc(reqDtlVo);

        ReqEmergencyApplyHeaderVO reqHeader = new ReqEmergencyApplyHeaderVO();
        List<ReqEmergencyApplyVO> reqVoList = new ArrayList<>();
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
    @SaCheckPermission(value = "taskManagement:manage")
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
    public void removeScheduleJobByPlanId(Long... telemetryPlanId) {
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
    @SaCheckPermission(value = "taskManagement:manage")
    public CommonResponse<Object> batchRemove(@RequestParam("ids") LinkedList<Long> ids, HttpServletRequest request) {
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

        SUser user = userController.getUserInfo(ExtendedStpUtil.getToken(request));
        ids.forEach(planId -> {
            // 记录日志
            SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.BASIC_TELEMETRY_PLAN_REMOVE, user.getUsername() + "删除圈次", planId, user.getId());
            ServiceUtil.util.rocketMQTemplate.syncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, JacksonUtil.toJsonString(log));
        });
        telemetryPlanService.removeByIds(ids);
        return CommonResponse.success();
    }

    @RequestMapping(value = "/getTelemetryPlanIns", method = RequestMethod.POST)
    @SaCheckPermission(value = "taskManagement:display")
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
    @SaCheckPermission(value = "taskManagement:display")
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
        return CommonResponse.success(dataList);
    }

    /**
     * 添加/编辑圈次指令
     *
     * @param planInstruction 圈次指令对象
     */
    @RequestMapping("/saveOrUpdatePlanIns")
    @SaCheckPermission(value = "taskManagement:manage")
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
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        planInstruction.setInsertUserId(userId);

        if (isCreate) {
            /* 创建圈次指令case */
            // 自动添加指令到末尾
            List<RTelemetryPlanInstruction> planInstructions = this.planInstructionService.lambdaQuery()
                    .select(RTelemetryPlanInstruction::getSort)
                    .eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlanId)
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
     * 批量添加/编辑圈次指令
     */
    @RequestMapping("/batchSavePlanIns")
    @SaCheckPermission(value = "taskManagement:manage")
    public CommonResponse<?> batchSavePlanIns(HttpServletRequest request, @Valid @RequestBody BatchSaveTelemetryInsDTO savePlanInsDTO) {
        Long telemetryPlanId = savePlanInsDTO.getTelemetryPlanId();
        BTelemetryPlan telemetryPlan = this.telemetryPlanService.getById(telemetryPlanId);
        if (ObjectUtil.isNull(telemetryPlan)) {
            return CommonResponse.error("测控圈次不存在！");
        }
        LocalDateTime actualEndTime = telemetryPlan.getActualEndTime();
        if (ObjectUtil.isNotNull(actualEndTime)) {
            return CommonResponse.error("测控圈次已过境！");
        }
        AtomicBoolean isError = new AtomicBoolean(false);
        savePlanInsDTO.getInstructionList().forEach(item -> {
            if (StrUtil.isEmpty(item.getContent())
                    || StrUtil.isEmpty(item.getDescription())) {
                isError.set(true);
            }
        });
        if (isError.get()) {
            return CommonResponse.error("存在描述或者内容为空的指令，请检查！");
        }
        // 自动添加指令到末尾
        RTelemetryPlanInstruction lastIns = this.planInstructionService.lambdaQuery()
                .select(RTelemetryPlanInstruction::getSort)
                .eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlanId)
                .orderByDesc(RTelemetryPlanInstruction::getSort)
                .last(SystemGlobalConstant.LAST_ONE).one();

        AtomicInteger lastSort = new AtomicInteger(0);
        if (ObjectUtil.isNotEmpty(lastIns)) {
            lastSort.set(lastIns.getSort());
        }
        /* 设置指令操作人 */
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        List<RTelemetryPlanInstruction> saveInsList = new ArrayList<>();
        savePlanInsDTO.getInstructionList().forEach(planInstruction -> {
            planInstruction.setInsertTime(LocalDateTime.now());
            planInstruction.setSendType(1); // 自动上注
            planInstruction.setInstructionSendType(1); // 自动发送
            planInstruction.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
            planInstruction.setResendCount(0);
            planInstruction.setInsertUserId(userId);
            planInstruction.setTelemetryPlanId(telemetryPlanId);
            planInstruction.setSort(lastSort.incrementAndGet());
            planInstruction.setTaskId(telemetryPlanId);
            saveInsList.add(planInstruction);
        });
        this.planInstructionService.saveBatch(saveInsList);

        List<RTelemetryPlanInstruction> appList = saveInsList.stream().filter(item -> ObjectUtil.isNotNull(item.getApplicationId())).collect(Collectors.toList());
        if (CollectionUtil.isNotEmpty(appList)) {
            Long applicationId = appList.get(0).getApplicationId();
            planInstructionService.updateApplicationInfo(applicationId, String.format("上注圈次：[%s],计划时间：%s", telemetryPlan.getCode(), LocalDateTimeUtil.formatNormal(telemetryPlan.getScheduledStartTime())));
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                satInstructionFeignService.acceptResult(applicationId, Boolean.TRUE);
            });
        }
        return CommonResponse.success();
    }

    /**
     * 保存数据上注指令
     *
     * @param request
     * @param planInstruction
     * @return
     */
    @RequestMapping("/saveUploadInstruction")
    @SaCheckPermission(value = "taskManagement:manage")
    public CommonResponse<?> saveUploadInstructions(HttpServletRequest request, @RequestBody RTelemetryPlanInstruction planInstruction) {
        if (ObjectUtil.isEmpty(planInstruction.getSatelliteId())) {
            return CommonResponse.error("卫星ID必传");
        }
        if (ObjectUtil.isEmpty(planInstruction.getInstructionId())) {
            return CommonResponse.error("指令ID必传");
        }
        BInstruction instruction = instructionService.getById(planInstruction.getInstructionId());
        if (ObjectUtil.isEmpty(instruction)) {
            return CommonResponse.error("指令不存在：" + planInstruction.getInstructionId());
        }
        /* 设置指令操作人 */
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        planInstruction.setInsertUserId(userId);
        // 自动添加指令到头部
        RTelemetryPlanInstruction lastIns = this.planInstructionService.lambdaQuery()
                .select(RTelemetryPlanInstruction::getSort)
                .eq(RTelemetryPlanInstruction::getSatelliteId, planInstruction.getSatelliteId())
                .eq(RTelemetryPlanInstruction::getInstructionSendType, InsSendTypeEnum.UPLOAD_SEND.getType())
                .eq(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.HANDLE_WAITING.getStatus())
                .orderByAsc(RTelemetryPlanInstruction::getSort)
                .last("limit 1 offset 0")
                .one();
        int lastSort;
        if (ObjectUtil.isNotEmpty(lastIns)) {
            lastSort = lastIns.getSort();
        } else {
            lastSort = planInstructionService.lambdaQuery()
                    .eq(RTelemetryPlanInstruction::getInstructionSendType, InsSendTypeEnum.UPLOAD_SEND.getType())
                    .eq(RTelemetryPlanInstruction::getSatelliteId, planInstruction.getSatelliteId())
                    .count()
                    .intValue();
        }
        planInstruction.setInstructionType(instruction.getType());
        planInstruction.setDescription(instruction.getName());
        planInstruction.setContent(instruction.getContent());
        planInstruction.setInstructionId(instruction.getId());
        this.planInstructionService.updateUploadInstructionSort(planInstruction.getSatelliteId(), lastSort);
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
    @SaCheckPermission(value = "taskManagement:manage")
    public CommonResponse<?> removePlanIns(Long planInsId) {
        /* 获取原指令信息 */
        RTelemetryPlanInstruction planInstruction = this.planInstructionService.getById(planInsId);
        if (ObjectUtil.isEmpty(planInstruction)) {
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

    /**
     * 值班人员列表
     */
    @RequestMapping("/getSendDirectlyUser")
    @SaCheckPermission(value = {"taskManagement:display", "screen:showDutyStaff"}, mode = SaMode.OR)
    public CommonResponse<?> getSendDirectlyUser() {
        Map<Long, List<BTelemetryPlan>> planGroup = telemetryPlanService.lambdaQuery().ge(BTelemetryPlan::getScheduledStartTime, LocalDateTimeUtil.beginOfDay(LocalDateTime.now()))
                .isNotNull(BTelemetryPlan::getCaretakerUserId).list()
                .stream().collect(Collectors.groupingBy(BTelemetryPlan::getCaretakerUserId));
        if (CollectionUtil.isNotEmpty(planGroup)) {
            List<SUser> userList = userService.lambdaQuery().select(SUser::getId, SUser::getPosition, SUser::getNickname, SUser::getAvatar, SUser::getMobile).in(SUser::getId, planGroup.keySet()).orderByDesc(SUser::getId).list();
            userList.forEach(item -> {
                List<BTelemetryPlan> planList = planGroup.get(item.getId());
                Collections.sort(planList, Comparator.comparing(BTelemetryPlan::getScheduledEndTime));
                item.setCaretakerTime(planList.get(0).getScheduledEndTime());
            });
            Collections.sort(userList, Comparator.comparing(SUser::getCaretakerTime));
            return CommonResponse.success(userList);
        }
        return CommonResponse.error("未配置值班人员");
    }

    /**
     * 圈次钉钉日志
     *
     * @return
     */
    @RequestMapping("/getDingLog")
    @SaCheckPermission(value = {"transitInformation:display"}, mode = SaMode.OR)
    public CommonResponse<List<SDingTalkLog>> getDingLog(@RequestParam Long telemetryPlanId) {
        BTelemetryPlan plan = telemetryPlanService.getById(telemetryPlanId);
        if (ObjectUtil.isNull(plan)
                || ObjectUtil.isNull(plan.getActualStartTime())) {
            return CommonResponse.success();
        }

        if (ObjectUtil.isNull(plan.getActualEndTime())) {
            plan.setActualEndTime(plan.getActualStartTime().plusMinutes(10));
        }
        return CommonResponse.success(telemetryPlanService.getDingLog(plan));
    }

    /**
     * 圈次统计
     */
    @RequestMapping("/getTelemetryPlanCount")
    public CommonResponse<?> getTelemetryPlanCount() {
        Map<TaskTypeEnum, Long> countMap = new HashMap<>();
        countMap.put(TaskTypeEnum.TELEMETRY_PLAN, telemetryPlanService.count());
        countMap.put(TaskTypeEnum.DATA_TRANSMISSION_TASK, dataTransmissionTaskService.count());
        countMap.put(TaskTypeEnum.IMAGING_TASK, imagingTaskService.count());
        return CommonResponse.success(countMap);
    }


    /**
     * 根据地面站获取正在过境家的圈次信息
     */
    @PostMapping("/getReceiveTelemetry")
    public CommonResponse<?> getReceiveTelemetry(@RequestParam Long stationId) {
        List<BTelemetryPlan> telemetryPlanList = telemetryPlanService.lambdaQuery().select(BTelemetryPlan::getSatelliteId, BTelemetryPlan::getScheduledEndTime, BTelemetryPlan::getScheduledStartTime, BTelemetryPlan::getActualStartTime)
                .eq(BTelemetryPlan::getReceiveStationId, stationId).isNotNull(BTelemetryPlan::getActualStartTime)
                .isNull(BTelemetryPlan::getActualEndTime)
                .orderByDesc(BTelemetryPlan::getActualStartTime)
                .list();
        if (CollectionUtil.isNotEmpty(telemetryPlanList)) {
            return CommonResponse.success(telemetryPlanList.get(0));
        }
        return CommonResponse.success();
    }


    /**
     * 时间分组统计信息，起始时间，卫星ID
     */
    @RequestMapping("/getTimeGroupTotal")
    public CommonResponse<?> getGroupTotal() {
        Map<TaskTypeEnum, Long> countMap = new HashMap<>();
        countMap.put(TaskTypeEnum.TELEMETRY_PLAN, telemetryPlanService.count());
        countMap.put(TaskTypeEnum.DATA_TRANSMISSION_TASK, dataTransmissionTaskService.count());
        countMap.put(TaskTypeEnum.IMAGING_TASK, imagingTaskService.count());
        return CommonResponse.success(countMap);
    }

    /**
     * 圈次信息统计
     */
    @RequestMapping("/getTelemetryPlanTotal")
    @SaCheckPermission(value = {"transitInformation:display", "screen:screen"}, mode = SaMode.OR)
    public CommonResponse<?> getTelemetryPlanTotal(boolean queryStation, Long satelliteId) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime startTime = LocalDateTimeUtil.beginOfDay(now.minusDays(1)), endTime = LocalDateTimeUtil.endOfDay(now.plusDays(1));

        Set<Long> satelliteSet = satelliteController.getAuthSatelliteId("screen").getInfo();
        if (CollectionUtil.isEmpty(satelliteSet)) {
            return CommonResponse.success(TelemetryTotalVo.builder().build());
        }
        if (ObjectUtil.isNotNull(satelliteId)) {
            if (!satelliteSet.contains(satelliteId)) {
                return CommonResponse.error("无此卫星权限");
            }
            satelliteSet.clear();
            satelliteSet.add(satelliteId);
        }
        List<BTelemetryPlan> planList = telemetryPlanService.lambdaQuery()
                .in(BTelemetryPlan::getSatelliteId, satelliteSet)
                .between(BTelemetryPlan::getScheduledStartTime, startTime, endTime).orderByDesc(BTelemetryPlan::getActualEndTime).list();
        if (CollectionUtil.isEmpty(planList)) {
            return CommonResponse.success(TelemetryTotalVo.builder().build());
        }

        Map<Long, BSatellite> satelliteMap = satelliteService.lambdaQuery().select(BSatellite::getId, BSatellite::getCnName).in(BSatellite::getId, planList.stream().map(item -> item.getSatelliteId()).collect(Collectors.toSet()))
                .list().stream().collect(Collectors.toMap(BSatellite::getId, e -> e));
        Map<Long, String> stationMap = new HashMap<>();

        if (queryStation) {
            Set<Long> stationIdSet = planList.stream().map(item -> item.getReceiveStationId()).collect(Collectors.toSet());
            if (CollectionUtil.isNotEmpty(stationIdSet)) {
                List<BStation> stationList = stationService.lambdaQuery().in(BStation::getId, stationIdSet).list();
                Map<Long, String> providerMap = providerService.lambdaQuery().in(BProvider::getId, stationList.stream().map(item -> item.getProviderId()).collect(Collectors.toSet())).list().stream().collect(Collectors.toMap(e -> e.getId(), e -> e.getName()));
                stationList.forEach(bStation -> {
                    stationMap.put(bStation.getId(), bStation.getName() + "-" + providerMap.getOrDefault(bStation.getProviderId(), "未知"));
                });
            }
        }

        AtomicInteger endCount = new AtomicInteger(0),
                startCount = new AtomicInteger(0),
                soonStartCount = new AtomicInteger(0),
                unStartCount = new AtomicInteger(0);
        int threshold = 10;
        Set<Long> userIdSet = planList.stream().filter(item -> ObjectUtil.isNotNull(item.getCaretakerUserId())).map(item -> item.getCaretakerUserId()).collect(Collectors.toSet());
        Map<Long, SUser> userMap = new HashMap<>();
        if (CollectionUtil.isNotEmpty(userIdSet)) {
            userMap = userService.lambdaQuery().select(SUser::getId, SUser::getMobile, SUser::getNickname, SUser::getAvatar, SUser::getPosition).in(SUser::getId, userIdSet)
                    .list().stream().collect(Collectors.toMap(SUser::getId, Function.identity()));
            userMap.forEach((userId, userInfo) -> {
                userInfo.setMobile(userInfo.getMobile().substring(0, 8) + "****");
            });
        }
        for (BTelemetryPlan item : planList) {
            item.setStationInfo(stationMap.getOrDefault(item.getReceiveStationId(), "未知-未知"));
            item.setHasError(redisService.hasKey(String.format(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_TELEMETRY_PLAN_ERROR, item.getId())));
            item.setSatellite(satelliteMap.get(item.getSatelliteId()));
            if (ObjectUtil.isNotNull(item.getCaretakerUserId())) {
                item.setCaretakerUser(userMap.get(item.getCaretakerUserId()));
            }
            long betweenMinutes = LocalDateTimeUtil.between(now, item.getScheduledStartTime(), ChronoUnit.MINUTES);
            item.setBetweenMinutes(betweenMinutes);
            if (ObjectUtil.isNotNull(item.getActualStartTime())) {
                if (ObjectUtil.isNotNull(item.getActualEndTime())) {
                    item.setBetweenMinutes(LocalDateTimeUtil.between(item.getActualEndTime(), now, ChronoUnit.MINUTES));
                    endCount.getAndIncrement();
                } else {
                    startCount.getAndIncrement();
                    item.setBetweenMinutes(-betweenMinutes);
                }
            } else {
                if (betweenMinutes > 0 && betweenMinutes <= threshold) {
                    soonStartCount.getAndIncrement();
                } else {
                    unStartCount.getAndIncrement();
                }
            }
        }

        Collections.sort(planList, Comparator.comparing(BTelemetryPlan::getActualEndTime, Comparator.nullsLast(LocalDateTime::compareTo))
                .thenComparing(BTelemetryPlan::getBetweenMinutes));
        return CommonResponse.success(TelemetryTotalVo.builder()
                .planList(planList)
                .unStartCount(unStartCount.getAndIncrement())
                .startCount(startCount.getAndIncrement())
                .soonStartCount(soonStartCount.getAndIncrement())
                .endCount(endCount.getAndIncrement())
                .build());
    }


}
