package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.poi.excel.ExcelReader;
import cn.hutool.poi.excel.ExcelUtil;
import com.alibaba.nacos.client.naming.utils.CollectionUtils;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.CheckSubscribe;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.InstructionDataMessage;
import com.ht.cloud.model.bo.WebSocketMessage;
import com.ht.cloud.model.bo.instruction.InstructionFactory;
import com.ht.cloud.model.bo.instruction.UploadInstruction;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.*;
import com.ht.cloud.model.vo.InsertInsCustomBlockVo;
import com.ht.cloud.model.vo.InsertInstructionVo;
import com.ht.cloud.model.vo.TmInsertInsVo;
import com.ht.cloud.sender.InstructionSendCenter;
import com.ht.cloud.sender.InstructionSendThread;
import com.ht.cloud.service.*;
import com.ht.cloud.service.feign.SatBasicFeignService;
import com.ht.cloud.service.feign.SatTelemetryConsumerFeignService;
import com.ht.cloud.utils.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-25
 **/

@RestController
@Slf4j
@RequestMapping("/instruction")
public class InstructionController {
    @Autowired
    public ISTelemetryPlanQueueLogService telemetryPlanQueueLogService;
    @Autowired
    public IRedisService redisService;
    @Autowired
    public SatTelemetryConsumerFeignService satTelemetryConsumerFeignService;
    @Autowired
    private SatBasicFeignService satBasicFeignService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IBInstructionService instructionService;
    @Autowired
    private IBInstructionGroupService instructionGroupService;
    @Autowired
    private IBStationService stationService;
    @Autowired
    private IBTelemetryPlanService telemetryPlanService;
    @Autowired
    private IRTelemetryPlanInstructionService telemetryPlanInstructionService;
    @Autowired
    private RocketMQService rocketMQService;

    /**
     * 获取指令发送队列
     */
    @RequestMapping(value = "/getInsList")
    @SaCheckPermission(value = "instructionSend:display")
    public CommonResponse<Object> getInsList(@RequestParam Long telemetryPlanId) {
        CommonResponse<Object> valRet = validateTelemetryPlanId(telemetryPlanId);
        InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(telemetryPlanId);
        if ((valRet.isStatus() && null != thread)
                || (!valRet.isStatus() && "圈次未过境".equals(valRet.getMsg()) && null != thread)) {
            thread.pushCurrentQueueMessage();
            return CommonResponse.success();
        } else {
            if (!valRet.isStatus() && valRet.getMsg().contains("ID")) {
                return valRet;
            }
            List<STelemetryPlanQueueLog> logList = telemetryPlanQueueLogService.lambdaQuery()
                    .eq(STelemetryPlanQueueLog::getTelemetryPlanId, telemetryPlanId)
                    .orderByDesc(STelemetryPlanQueueLog::getInsertTime)
                    .list();
            if (!CollectionUtils.isEmpty(logList)) {
                // 推送当前队列信息
                WebSocketMessage webSocketMsg = new WebSocketMessage(WebSocketPushEnum.INSTRUCTION, telemetryPlanId.toString(), logList.get(0).getQueueLog());
                ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, webSocketMsg);
            } else {
                BTelemetryPlan planInfo = (BTelemetryPlan) valRet.getInfo();
                InstructionDataMessage data = new InstructionDataMessage();
                data.setSatelliteName(telemetryPlanId.toString());
                data.setSatelliteId(planInfo.getSatelliteId());
                data.setTelemetryPlanId(telemetryPlanId);
                InstructionSendThread newThread = new InstructionSendThread(data);
                newThread.init(false);
            }
        }
        return CommonResponse.success();
    }

    private CommonResponse<Object> validateTelemetryPlanId(Long telemetryPlanId) {
        return validateTelemetryPlanId(telemetryPlanId, null, false);
    }

    /**
     * 校验当前卫星过境圈次
     *
     * @return 错误返回message
     */
    private CommonResponse<Object> validateTelemetryPlanId(Long telemetryPlanId, Long stationId, boolean checkSta) {
        CommonResponse<Object> ret = CommonResponse.error("圈次未过境");
        BTelemetryPlan telemetryPlan = telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getId, telemetryPlanId).one();
        if (null == telemetryPlan) {
            return CommonResponse.error("圈次ID错误");
        }
        ret.setInfo(telemetryPlan);
        stationId = checkSta ? stationId : telemetryPlan.getSendStationId();
        BStation station =
                stationService.lambdaQuery().eq(BStation::getId, stationId).isNotNull(BStation::getBitMark).one();
        if (null == station) {
            ret.setMsg("地面站不存在或标识配置错误，请检查");
            return ret;
        }
        telemetryPlan.setSendStation(station);
        String telemetryKey =
                String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, telemetryPlan.getSatelliteId());
        Object objData = redisService.get(telemetryKey);
        if (ObjectUtils.isEmpty(objData)) {
            return ret;
        }
        return CommonResponse.success(telemetryPlan);
    }

    /**
     * 暂停指令发送
     */
    @RequestMapping(value = "/suspendInsSending")
    @SaCheckPermission(value = "instructionSend:manage")
    public CommonResponse<Object> suspendInsSending(@RequestParam Long telemetryPlanId, HttpServletRequest request) {
        SUser user = satBasicFeignService.getUserInfo(ExtendedStpUtil.getToken(request));
        return suspendInsSending(telemetryPlanId, user);
    }

    public CommonResponse<Object> suspendInsSending(@RequestParam Long telemetryPlanId, SUser user) {
        /* 校验当前卫星过境圈次 */
        CommonResponse<Object> valRet = validateTelemetryPlanId(telemetryPlanId);
        if (!valRet.isStatus()) {
            if ("圈次未过境".equals(valRet.getMsg())) {
                log.info("用户{} 手动暂停 , 圈次 {} 没有过境，禁止响应遥测，自动发送队列", user.getUsername(), telemetryPlanId);
                redisService.hSet(RedisGlobalConstant.HASH_SMC_INSTRUCTION_TELEMETRY_PLAN_SUSPEND, telemetryPlanId.toString(), telemetryPlanId);
            } else {
                return valRet;
            }
        }
        InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(telemetryPlanId);
        /* 指令发送线程存在，且是正常状态 */
        if (ObjectUtils.isNotEmpty(thread)) {
            if (thread.isStop()) {
                return CommonResponse.error("当前队列已经停止，无法暂停！");
            } else if (thread.isSuspend()) {
                log.info("当前队列已经暂停，不需再次暂停！");
                return CommonResponse.success();
            }
            thread.suspendThread("用户【" + user.getUsername() + "】手动暂停");
            // 移除订阅
            if (thread.getIsUploadFlag()) {
                String subscribeKey = String.format(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_TELEMETRY_SUBSCRIBE, telemetryPlanId);
                Map<Object, Object> subscribeMap = redisService.hGetAll(subscribeKey);
                if (CollectionUtil.isNotEmpty(subscribeMap)) {
                    subscribeMap.values().forEach(item -> {
                        satTelemetryConsumerFeignService.cancelSubscribe(Long.valueOf(item.toString()));
                    });
                    redisService.del(subscribeKey);
                }
            }
            return CommonResponse.success();
        }
        return CommonResponse.error("当前卫星已经出境！！");
    }

    @RequestMapping(value = "/skipJudge")
    @SaCheckPermission(value = "instructionSend:manage")
    public CommonResponse<Object> skipJudge(@RequestParam Long telemetryPlanId, HttpServletRequest request) {
        /* 校验当前卫星过境圈次 */
        CommonResponse<Object> valRet = validateTelemetryPlanId(telemetryPlanId);
        if (!valRet.isStatus()) {
            return valRet;
        }
        InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(telemetryPlanId);
        /* 指令发送线程存在，且是正常状态 */
        if (ObjectUtils.isNotEmpty(thread)) {
            if (thread.isStop()) {
                return CommonResponse.error("当前队列已经停止，无法跳过！");
            } else if (!thread.isSuspend()) {
                thread.skipJudge();
            }
            return CommonResponse.success();
        }
        return CommonResponse.error("当前卫星已经出境！！");
    }


    /**
     * 指令发送继续
     */
    @RequestMapping(value = "/resumeInsSending")
    @SaCheckPermission(value = "instructionSend:manage")
    public CommonResponse<Object> resumeInsSending(@RequestParam Long telemetryPlanId, HttpServletRequest request) {
        SUser user = satBasicFeignService.getUserInfo(ExtendedStpUtil.getToken(request));
        return resumeInsSending(telemetryPlanId, user);
    }

    public CommonResponse<Object> resumeInsSending(Long telemetryPlanId, SUser user) {
        /* 校验当前卫星过境圈次 */
        CommonResponse<Object> valRet = validateTelemetryPlanId(telemetryPlanId);
        if (!valRet.isStatus()) {
            if ("圈次未过境".equals(valRet.getMsg())) {
                log.info("{} 圈次没有过境，运行圈次自动发送指令", telemetryPlanId);
            } else {
                return valRet;
            }
        }
        redisService.hDel(RedisGlobalConstant.HASH_SMC_INSTRUCTION_TELEMETRY_PLAN_SUSPEND, telemetryPlanId.toString());
        InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(telemetryPlanId);
        /* 指令发送线程存在，且没有被暂停发送 */
        if (ObjectUtils.isNotEmpty(thread)) {
            if (thread.isStop()) {
                return CommonResponse.error("当前队列已经停止，无法继续发送指令！");
            } else if (!thread.isSuspend()) {
                return CommonResponse.success("当前卫星没有暂停，请先暂停！！");
            }
            String redisKey = String.format(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_TELEMETRY_SUBSCRIBE, telemetryPlanId);
            String desc = "用户【[" + user.getUsername() + "】手动继续发送指令！！";
            // 由订阅确定是否继续发送给指令
            if (thread.getIsUploadFlag()) {
                InstructionDataMessage sendData = new InstructionDataMessage();
                sendData.setProviderId(thread.getInstructionData().getProviderId());
                sendData.setSatelliteId(thread.getSatellite().getId());
                sendData.setTelemetryPlanId(telemetryPlanId);
                sendData.setSatelliteName(thread.getSatellite().getCnName());
                sendData.setDescription(desc);
                BSatellite satellite = thread.getSatellite();
                sendData.setSendStatus(InstructionStatusEnum.PREJUDGE_GOING.getStatus());
                Object checkObj = redisService.hGet(redisKey, Boolean.TRUE.toString());
                if (ObjectUtil.isEmpty(checkObj)) {
                    String exp = ServiceUtil.util.instructionRuleService.getCommonBeforExp(thread.getSatellite().getId());
                    CheckSubscribe startSub = CheckSubscribe.makeSubscribe(satellite.getCnName() + "@指令前判【开始】", exp, true, CheckSubscribe.CallbackTypeEnum.JSON, "/sat-instruction/instruction/operIns", JacksonUtil.toJsonString(sendData));
                    sendData.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
                    CheckSubscribe suspendSub = CheckSubscribe.makeSubscribe(satellite.getCnName() + "@指令前判【暂停】", exp, false, CheckSubscribe.CallbackTypeEnum.JSON, "/sat-instruction/instruction/operIns", JacksonUtil.toJsonString(sendData));
                    CommonResponse<Long> startRet = satTelemetryConsumerFeignService.subscribe(startSub);
                    CommonResponse<Long> suspendRet = satTelemetryConsumerFeignService.subscribe(suspendSub);
                    redisService.hSet(redisKey, Boolean.TRUE.toString(), startRet.getInfo());
                    redisService.hSet(redisKey, Boolean.FALSE.toString(), suspendRet.getInfo());
                }
            } else {
                thread.resumeThread(desc);
            }
            return CommonResponse.success();
        }
        return CommonResponse.error("当前卫星已经出境！！");
    }


    /**
     * 指令发送中止
     */
    @RequestMapping(value = "/stopInsSending")
    @SaCheckPermission(value = "instructionSend:manage")
    public CommonResponse<Object> stopInsSending(@RequestParam Long telemetryPlanId, HttpServletRequest request) {
        /* 校验当前卫星过境圈次 */
        CommonResponse<Object> valRet = validateTelemetryPlanId(telemetryPlanId);
        if (!valRet.isStatus()) {
            return valRet;
        }
        InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(telemetryPlanId);
        /* 指令发送线程存在，且没有被中止发送 */
        if (ObjectUtils.isNotEmpty(thread)) {
            if (thread.isStop()) {
                return CommonResponse.success();
            }
            telemetryPlanInstructionService.lambdaUpdate().set(RTelemetryPlanInstruction::getSendDesc, "--手动中止")
                    .set(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.STOP_SEND.getStatus())
                    .set(RTelemetryPlanInstruction::getUpdateTime, LocalDateTime.now())
                    .eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlanId)
                    .notIn(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.HANDLE_SUCCESS.getStatus(), InstructionStatusEnum.REMOVE.getStatus()).update();
            thread.stopThread("用户【[" + satBasicFeignService.getUserInfo(ExtendedStpUtil.getToken(request)).getUsername() + "】手动中止发送指令！！");
            return CommonResponse.success();
        }
        return CommonResponse.error("当前卫星已经出境！！");
    }

    @RequestMapping(value = "/operIns")
    @SaCheckPermission(value = "instructionSend:manage")
    public CommonResponse<Object> operIns(@RequestBody InstructionDataMessage message) {
        // 获取对应线程
        InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(message.getTelemetryPlanId());
        InstructionStatusEnum instructionStatus = InstructionStatusEnum.getEnum(message.getSendStatus());
        switch (instructionStatus) {
            case PREJUDGE_GOING:
                /*如果队列是发送暂停状态，继续发送*/
                if (ObjectUtils.isNotEmpty(thread)) {
                    if (!thread.getAutoStart()) {
                        try {
                            thread.autoStart(message);
                        } catch (Exception e) {
                            log.error(e.getMessage(), e);
                        }
                    } else if (thread.isSuspend() && !thread.isStop()) {
                        try {
                            thread.resumeThreadForMq(message.getQueueDesc());
                        } catch (Exception e) {
                            log.error(e.getMessage(), e);
                        }
                    }
                } else if (ObjectUtils.isEmpty(thread)) {
                    thread = new InstructionSendThread(message);
                    // 放入map ,线程启动
                    InstructionSendCenter.satIdSendThreadMap.put(message.getTelemetryPlanId(), thread);
                    try {
                        thread.init(true);
                    } catch (Exception e) {
                        log.error(e.getMessage(), e);
                    }
                }
                return CommonResponse.success();
            case HANDLE_WAITING:
                // 如果是暂停指令
                if (ObjectUtils.isNotEmpty(thread)) {
                    log.info("尝试暂停{}", thread.getName());
                    // 是否已经停止
                    if (thread.isSuspend() || thread.isStop()) {
                        log.info("{} 暂停失败，当前线程 暂停{} ,中止{}", thread.getName(), thread.isSuspend(),
                                thread.isStop());
                    } else {
                        try {
                            thread.suspendThread(message.getQueueDesc());
                        } catch (Exception e) {
                            log.error(e.getMessage(), e);
                        }
                        log.info("{}已暂停", thread.getName());
                    }
                }
                return CommonResponse.success();
            case STOP_SEND:
                // 如果是中止指令
                if (ObjectUtils.isNotEmpty(thread)) {
                    log.info("尝试停止{}", thread.getName());
                    // 是否已经停止
                    if (thread.isStop()) {
                        log.info("{} 已经停止，无须再次停止！！", thread.getName());
                    } else {
                        try {
                            thread.stopThread(message.getQueueDesc());
                        } catch (Exception e) {
                            log.error(e.getMessage(), e);
                        }
                        log.info("{}已停止", thread.getName());
                    }
                    InstructionSendCenter.satIdSendThreadMap.remove(message.getTelemetryPlanId());
                }
                return CommonResponse.success();
            default:
                return CommonResponse.success();
        }
    }

    /**
     * 移除指令队列中的指令
     */
    @RequestMapping(value = "/removeIns")
    @SaCheckPermission(value = "instructionSend:manage")
    public CommonResponse<Object> removeIns(@RequestParam("telemetryPlanId") Long telemetryPlanId, @RequestParam("insId") Long insId) {
        /* 校验当前卫星过境圈次 */
        CommonResponse<Object> valRet = validateTelemetryPlanId(telemetryPlanId);
        if (!valRet.isStatus()) {
            return valRet;
        }
        RTelemetryPlanInstruction dbPlanIns = telemetryPlanInstructionService.lambdaQuery().eq(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.HANDLE_WAITING.getStatus())
                .eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlanId)
                .eq(RTelemetryPlanInstruction::getId, insId).one();
        if (ObjectUtils.isEmpty(dbPlanIns)) {
            return CommonResponse.error("圈次指令ID错误");
        }
        /* 当前卫星有过境，可以做移除指令的操作 */
        InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(telemetryPlanId);
        /* 队列必须暂停才能插入指令 */
        if (ObjectUtils.isEmpty(thread)
                || thread.isStop()
                || !thread.isSuspend()) {
            return CommonResponse.error("请先暂停，再进行指令发送！！！");
        }
        // 没有过境直接移除
        telemetryPlanInstructionService.lambdaUpdate().set(RTelemetryPlanInstruction::getSendDesc, "手动移除-" + dbPlanIns.getSendDesc())
                .set(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.REMOVE.getStatus())
                .set(RTelemetryPlanInstruction::getUpdateTime, LocalDateTime.now())
                .eq(RTelemetryPlanInstruction::getId, insId).update();
        thread.removeInstruction(dbPlanIns);
        return CommonResponse.success();
    }

    /**
     * 显示指令ID包装内容
     */
    @RequestMapping(value = "/showInsContent")
    @SaCheckPermission(value = "instructionSend:manage")
    public CommonResponse<Object> showInsContent(@RequestParam("insIds") List<Long> insIds) {
        if (null == insIds || insIds.isEmpty()) {
            return CommonResponse.error("ID集合不能为空");
        }
        Map<Long, BInstruction> dbIns = new HashMap<>();
        instructionService.lambdaQuery().in(BInstruction::getId, insIds)
                .eq(BInstruction::getIsDisable, false).list().forEach(item -> {
                    dbIns.put(item.getId(), item);
                });
        CountDownLatch countDownLatch = new CountDownLatch(insIds.size());
        for (Long insId : insIds) {
            BInstruction ins = dbIns.get(insId);
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                try {
                    if (!InstructionTypeEnum.DIRECT_INSTRUCTION.equals(ins.getType())) {
                        CommonResponse<String> generateRet = generateInstructionBlock(ins.getSatelliteId(), ins.getContent(), ins.getType().getType());
                        ins.setContentBlock(generateRet.getInfo());
                    } else {
                        ins.setContentBlock("直接指令暂不支持查看");
                    }
                } catch (Exception e) {
                    log.error(e.getMessage(), e);
                } finally {
                    countDownLatch.countDown();
                }
            });
        }
        try {
            countDownLatch.await();
        } catch (Exception e) {
            log.error(e.getMessage(), e);
        }
        List<BInstruction> ret = new ArrayList<>();
        for (Long insId : insIds) {
            ret.add(dbIns.get(insId));
        }
        return CommonResponse.success(ret);
    }


    /**
     * 插入指令
     *
     * @param request httpRequest
     */
    @RequestMapping(value = "/insertIns")
    @SaCheckPermission(value = "instructionSend:manage")
    public CommonResponse<Object> insertIns(HttpServletRequest request, @RequestParam("telemetryPlanId") Long telemetryPlanId
            , @RequestParam("insertType") Integer insertType
            , @RequestParam("insList") String insList
            , Long stationId) {
        SUser user = satBasicFeignService.getUserInfo(ExtendedStpUtil.getToken(request));
        return insertIns(telemetryPlanId, insertType, insList, stationId, user);
    }

    public CommonResponse<Object> insertIns(Long telemetryPlanId
            , Integer insertType, String insList, Long stationId, SUser user) {
        /* 校验当前卫星过境圈次 */
        CommonResponse<Object> valRet = validateTelemetryPlanId(telemetryPlanId);
        if (!valRet.isStatus()) {
            return valRet;
        }
        BTelemetryPlan planInfo = (BTelemetryPlan) valRet.getInfo();
        Long satelliteId = planInfo.getSatelliteId();
        InsInsertTypeEnum insertTypeEnum = InsInsertTypeEnum.getEnum(insertType);
        /* 当前卫星有过境，可以做插入指令的操作 */
        InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(telemetryPlanId);
        /* 队列必须暂停才能插入指令 */
        if (ObjectUtils.isEmpty(thread)
                || thread.isStop()
                || !thread.isSuspend()) {
            return CommonResponse.error("请先暂停，再进行指令发送！！！");
        }
        if (ObjectUtils.isEmpty(insertTypeEnum)) {
            return CommonResponse.error("插入类型【insertType】不正确！！！");
        }
        RTelemetryPlanInstruction dbPlanIns = thread.getNodeInstruction(insertTypeEnum);
        int dbSort = 0;
        if (null == dbPlanIns) {
            dbSort = telemetryPlanInstructionService.lambdaQuery()
                    .eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlanId)
                    .count()
                    .intValue();
        }
        List<InsertInstructionVo> insLists = JacksonUtil.parseObject(insList, new TypeReference<>() {
        });
        /* 插入指令的节点正确，并且含有插入指令 */
        if (ObjectUtils.isNotEmpty(insLists)) {
            /* 生成指令队列 */
            List<RTelemetryPlanInstruction> addList = new ArrayList<>();
            for (int index = 0; index < insLists.size(); index++) {
                InsertInstructionVo insVo = insLists.get(index);
                /* 实体生成 */
                RTelemetryPlanInstruction ety = new RTelemetryPlanInstruction();
                String unBlockContent, desc;
                InstructionTypeEnum insType;
                InsertInsCustomBlockVo dataBloc = insVo.getDataBlock();
                if (null != dataBloc) {
                    unBlockContent = dataBloc.getContent();
                    insType = InstructionTypeEnum.getEnum(dataBloc.getInsType());
                    desc = dataBloc.getDescription();
                } else {
                    Long insId = insVo.getId();
                    BInstruction dbIns = instructionService.lambdaQuery().eq(BInstruction::getId, insId)
                            .eq(BInstruction::getSatelliteId, satelliteId)
                            .eq(BInstruction::getIsDisable, false).one();
                    /* 校验前台传过来的ID */
                    if (ObjectUtils.isEmpty(dbIns)
                            || null == InsSendTypeEnum.getEnum(insVo.getSendType())) {
                        return CommonResponse.error("指令错误！！请检查指令！！");
                    }
                    unBlockContent = dbIns.getContent();
                    insType = dbIns.getType();
                    desc = dbIns.getName();
                }
                ety.setInstructionType(insType);
                ety.setContent(unBlockContent);
                ety.setInstructionId(insVo.getId());
                ety.setDescription(desc);
                ety.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
                ety.setInsertTime(LocalDateTime.now());
                ety.setInstructionSendType(insVo.getSendType());
                if (null != dbPlanIns) {
                    ety.setSort(dbPlanIns.getSort() + index + 1);
                    ety.setTelemetryPlanId(dbPlanIns.getTelemetryPlanId());
                    ety.setTaskType(dbPlanIns.getTaskType());
                    ety.setTaskId(dbPlanIns.getTaskId());
                } else {
                    ety.setSort(dbSort + index + 1);
                    ety.setTelemetryPlanId(telemetryPlanId);
                    ety.setTaskType(1);
                    ety.setTaskId(telemetryPlanId);
                }
                ety.setSendType(2);
                ety.setInsertUserId(user.getId());
                addList.add(ety);
            }
            if (dbPlanIns != null) {
                /* 更新当前插入节点之后的指令排序 */
                telemetryPlanInstructionService.updateTelemetryPlanInstruction(dbPlanIns.getSort() + 1, insLists.size(), telemetryPlanId);
            }
            /* 批量插入 */
            telemetryPlanInstructionService.saveBatch(addList);
            thread.updateSort(insLists.size(), false);
            /*可执行指令队列为空，或者用户选择插入首节点，都按照插入首节点的方式来处理*/
            if (dbPlanIns == null
                    || insertTypeEnum.equals(InsInsertTypeEnum.FIRST_NODE)) {
                thread.addInstructionToFirst(addList);
            } else {
                thread.addInstructionToLast(addList);
            }
            if (null != stationId && !planInfo.getSendStationId().equals(stationId)) {
                BStation station = stationService.lambdaQuery().eq(BStation::getId, stationId).isNotNull(BStation::getBitMark).one();
                if (null == station) {
                    return CommonResponse.error("地面站不存在或标识配置错误，请检查");
                }
                thread.setProId(station.getProviderId());
                // 避免接收遥测,影响站点赋值
                // 目标地址
                String statcionKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION, planInfo.getSatelliteId());
                log.info("指定地面站：{}", station.getBitMark());
                planInfo.setSendStationId(stationId);
                redisService.set(statcionKey.concat("lock"), station.getProviderId());
                redisService.set(statcionKey.concat("send"), station.getBitMark());
                telemetryPlanService.lambdaUpdate().set(BTelemetryPlan::getSendStationId, station.getId())
                        .set(BTelemetryPlan::getUpdateTime, LocalDateTime.now())
                        .eq(BTelemetryPlan::getId, planInfo.getId()).update();
                planInfo.setSendStation(station);
            }
            return CommonResponse.success(planInfo);
        }

        return CommonResponse.error("当前卫星已经出境！！");
    }

    /**
     * 根据卫星ID查询可用的指令分组
     *
     * @param satelliteId 卫星id
     * @return 返回key-指令类型 value-指令List的Map
     */
    @RequestMapping(value = "/queryInstructionGroupBySatelliteId")
    @SaCheckPermission(value = "instructionSend:display")
    public CommonResponse<Object> queryInstructionGroupBySatelliteId(Long satelliteId) {
        SUser user = ExtendedStpUtil.getLoginInfo();
        Set<Long> satelliteIdSet = StrUtil.split(user.getSatellites(), ",").stream().map(item -> Long.valueOf(item)).collect(Collectors.toSet());
        if(!satelliteIdSet.contains(satelliteId)){
            return CommonResponse.error("未授权的卫星ID："+satelliteId);
        }
        List<BInstructionGroup> instructionGroupList = instructionGroupService.lambdaQuery().eq(BInstructionGroup::getSatelliteId, satelliteId).orderByDesc(BInstructionGroup::getCode).list();
        CollectionUtil.sort(instructionGroupList, Comparator.comparing(BInstructionGroup::showCode));
        List<BInstruction> instructionList = instructionService.lambdaQuery()
                .select(BInstruction::getId,
                        BInstruction::getCode,
                        BInstruction::getFileCode,
                        BInstruction::getName,
                        BInstruction::getType,
                        BInstruction::getGroupId,
                        BInstruction::getContent)
                .eq(BInstruction::getSatelliteId, satelliteId)
                .eq(BInstruction::getStatus, ApplyStatus.APPLY_SUCCESS)
                .eq(BInstruction::getIsDisable, Boolean.FALSE)
                .orderByAsc(BInstruction::getCode).
                list();
        Map<Long, List<BInstruction>> insMap = instructionList.stream().collect(Collectors.groupingBy(BInstruction::getGroupId));

        instructionList.forEach(item -> {
            item.setGroupId(null);
        });
        /* 对Map进行排序 */
        Map<String, List<BInstruction>> sortedInsMap = new LinkedHashMap<>();
        instructionGroupList.forEach(group -> {
            sortedInsMap.put(group.showCode(), insMap.get(group.getId()));
        });
        return CommonResponse.success(sortedInsMap);
    }

    /**
     * 根据卫星ID包装指令内容
     *
     * @param satelliteId 卫星id
     * @param content     待包装的指令内容
     * @param insType     指令类型
     * @return 包装好的指令内容
     */
    @RequestMapping(value = "/generateInstruction")
    @SaCheckPermission(value = "内部使用")
    public CommonResponse<String> generateInstruction(Long satelliteId, String content, Integer insType) {
        String insInfo = instructionService.generateInstruction(satelliteId, content, insType);
        if (StringUtils.isEmpty(insInfo)) {
            return CommonResponse.error("generateInstruction 参数错误");
        }
        return CommonResponse.success(insInfo);
    }

    public CommonResponse<String> generateInstructionBlock(Long satelliteId, String content, Integer insType) {
        InstructionFactory instructionFactory = new InstructionFactory(satelliteId);
        InstructionTypeEnum insTypeEnum = InstructionTypeEnum.getEnum(insType);
        switch (insTypeEnum) {
            // 直接指令
            case DIRECT_INSTRUCTION -> {
                return CommonResponse.success(instructionFactory.generateDirectInstructionFrame(content));
            }
            // 间接指令
            case INDIRECT_INSTRUCTION -> {
                return CommonResponse.success(instructionFactory.generateIndirectInstructionBlock(content));
            }
            // 程控数据块  程控指令块
            default -> {
            }
        }
        return CommonResponse.error("generateInstructionBlock 参数错误");
    }


    /**
     * 插入指令
     */
    @RequestMapping(value = "/insertBlindIns")
    @SaCheckPermission(value = "instructionSend:sendDirectly")
    public CommonResponse<Object> insertBlindIns(HttpServletRequest request, @RequestParam("telemetryPlanId") Long telemetryPlanId
            , @RequestParam("insId") Long insId, Long stationId, Long satelliteId) {
        String redisKey = "blindAddTelemetryPlanIns" + telemetryPlanId;
        if (redisService.hasKey(redisKey)) {
            return CommonResponse.error(telemetryPlanId + "正在发送指令，请等待处理完成。。");
        }
        boolean needChangeSta, isNew = false;
        BTelemetryPlan telemetryPlan = telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getId, telemetryPlanId).one();
        if (null == telemetryPlan && null == stationId) {
            return CommonResponse.error("圈次ID错误" + telemetryPlanId);
        }
        BStation station = null;
//        List<BProvider> pList  =   providerService.lambdaQuery().eq(BProvider::getIsDisable, false).list();
        String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, satelliteId);
        boolean isIng = ObjectUtils.isNotEmpty(redisService.get(telemetryKey));
        if (!isIng) {
            // 没有过境 ，查询前后30分钟的数据
            LocalDateTime now = DateUtil.nowWithoutMillisecond();
            List<BTelemetryPlan> planList =
                    telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getSatelliteId, satelliteId)
                            .eq(BTelemetryPlan::getStatus, TaskStatusEnum.NORMAL.getStatus())
                            .between(BTelemetryPlan::getScheduledStartTime, now.minusMinutes(30), now.plusMinutes(30))
                            .orderByAsc(BTelemetryPlan::getScheduledStartTime).list();
            if (CollectionUtils.isEmpty(planList)) {
                if (null == stationId) {
                    return CommonResponse.error("未有遥测信息，请选择地面站");
                }
                station = stationService.lambdaQuery().eq(BStation::getId, stationId).isNotNull(BStation::getBitMark).one();
                if (null == station) {
                    return CommonResponse.error("地面站不存在或标识配置错误，请检查");
                }
                BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, satelliteId)
                        .isNotNull(BSatellite::getStationCatalogNumber).one();
                if (null == satellite) {
                    return CommonResponse.error("卫星ID错误，请检查");
                }
                // 自主发送，创建圈次
                telemetryPlan = new BTelemetryPlan();
                telemetryPlan.setScheduledStartTime(now);
                telemetryPlan.setScheduledEndTime(now.plusMinutes(30));
                telemetryPlan.setActualStartTime(now);
                telemetryPlan.setIsAutoAdd(true);
                telemetryPlan.setSatelliteId(satelliteId);
                telemetryPlan.setCode(satellite.getEnName().toUpperCase() + "_" + DateUtil.format(now, "yyMMddHHmm"));
                telemetryPlan.setUpdateTime(now);
                telemetryPlan.setStatus(TaskStatusEnum.NORMAL.getStatus());
                telemetryPlan.setIsAutoAdd(true);
                telemetryPlan.setReceiveStationId(stationId);
                telemetryPlan.setSendStationId(stationId);
                telemetryPlanService.save(telemetryPlan);
                log.info("自动添加圈次：{}", telemetryPlan.getId());
                isNew = true;
            } else {
                telemetryPlan = planList.get(0);
                if (null != stationId) {
                    station = stationService.lambdaQuery().eq(BStation::getId, stationId)
                            .isNotNull(BStation::getBitMark).one();
                    if (null == station) {
                        return CommonResponse.error("地面站不存在或标识配置错误，请检查");
                    }
                }
            }
            telemetryPlan.setSendStation(station);
        } else {
            if (null != stationId) {
                station = stationService.lambdaQuery().eq(BStation::getId, stationId).isNotNull(BStation::getBitMark).one();
                if (null == station) {
                    return CommonResponse.error("地面站不存在或标识配置错误，请检查");
                }
            }
            telemetryPlan.setSendStation(station);
        }
        needChangeSta = null != stationId && !telemetryPlan.getSendStationId().equals(stationId);
        telemetryPlan.setSendStation(station);

        if (telemetryPlan.getSendStation() == null) {
            station = stationService.lambdaQuery().eq(BStation::getId, telemetryPlan.getSendStationId()).one();
            if (null == station) {
                return CommonResponse.error("数据错误，请检查站点");
            }
            telemetryPlan.setSendStation(station);
        }
        telemetryPlanId = telemetryPlan.getId();
        station = telemetryPlan.getSendStation();
        telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, telemetryPlan.getSatelliteId());
        Object objData = redisService.get(telemetryKey);
        int sort = 0;
        if (ObjectUtils.isNotEmpty(objData)) {
            InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(telemetryPlanId);
            if (null != thread) {
                if (!thread.isCanBlindSend() && !thread.isSuspend()) {
                    return CommonResponse.error("请先暂停队列再盲发指令。。");
                }
                RTelemetryPlanInstruction curIns = thread.getNodeInstruction(InsInsertTypeEnum.FIRST_NODE);
                sort = curIns == null ? 0 : curIns.getSort();
            }
        }
        Duration duration = Duration.between(LocalDateTime.now(), telemetryPlan.getScheduledStartTime());
        if (duration.toMinutes() > 30) {
            return CommonResponse.error("计划开始时间： " + DateUtil.formatLocalDateTime(telemetryPlan.getScheduledStartTime()) + " ， 30分钟内可盲发指令");
        } else if (duration.toMinutes() < 0 && null != telemetryPlan.getScheduledEndTime()) {
            Duration duration2 = Duration.between(telemetryPlan.getScheduledEndTime(), LocalDateTime.now());
            if (duration2.toMinutes() > 30) {
                return CommonResponse.error("计划结束时间： " + DateUtil.formatLocalDateTime(telemetryPlan.getScheduledEndTime()) + " ，30分钟内可盲发指令");
            }
        }

        InsertInstructionVo insVo = new InsertInstructionVo();
        insVo.setId(insId);
        insVo.setSendType(InsSendTypeEnum.BLIND_SEND.getType());

        BInstruction dbIns = instructionService.lambdaQuery().eq(BInstruction::getId, insId)
                .eq(BInstruction::getSatelliteId, telemetryPlan.getSatelliteId())
                .eq(BInstruction::getIsDisable, false).one();
        /* 校验前台传过来的ID */
        if (ObjectUtils.isEmpty(dbIns)) {
            return CommonResponse.error("指令ID错误！！请检查指令！！" + insId);
        }
        /* 实体生成 */
        RTelemetryPlanInstruction ety = new RTelemetryPlanInstruction();
        RTelemetryPlanInstruction curIns = telemetryPlanInstructionService.lambdaQuery()
                .eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlanId)
                .ne(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.HANDLE_WAITING.getStatus())
                .orderByDesc(RTelemetryPlanInstruction::getSort).last("limit 1 offset 0").one();
        if (sort == 0 && null == curIns) {
            sort = 1;
        } else if (curIns != null && !curIns.getSort().equals(sort)) {
            sort = curIns.getSort() + 1;
        }

        log.info("{} 数据库圈次指令当前顺序为：{}", telemetryPlanId, sort);
        ety.setInstructionType(dbIns.getType());
        ety.setContent(dbIns.getContent());
        ety.setInstructionId(dbIns.getId());
        ety.setDescription(dbIns.getName());
        ety.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
        ety.setInsertTime(LocalDateTime.now());
        ety.setInsertUserId(satBasicFeignService.getUserInfo(ExtendedStpUtil.getToken(request)).getId());
        ety.setInstructionSendType(insVo.getSendType());
        ety.setSort(sort);
        ety.setTelemetryPlanId(telemetryPlanId);
        ety.setTaskType(telemetryPlan.getTaskType());
        ety.setTaskId(telemetryPlanId);
        ety.setSendType(2);
        /* 更新当前插入节点之后的指令排序 */
        telemetryPlanInstructionService.updateTelemetryPlanInstruction(sort, 1, telemetryPlanId);
        telemetryPlanInstructionService.save(ety);
        InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(telemetryPlanId);
        if (null == thread) {
            InstructionDataMessage data = new InstructionDataMessage();
            data.setSatelliteName(telemetryPlanId.toString());
            data.setTelemetryPlanId(telemetryPlanId);
            data.setSatelliteId(telemetryPlan.getSatelliteId());
            data.setProviderId(station.getProviderId());
            data.setSatelliteName(telemetryPlan.getSatelliteId().toString());
            thread = new InstructionSendThread(data);
            thread.init(false);
            InstructionSendCenter.satIdSendThreadMap.put(telemetryPlanId, thread);
        }
        thread.setProId(station.getProviderId());
        // 目标地址
        String statcionKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION, telemetryPlan.getSatelliteId());
        /*1.没有遥测，没有指定地面站，使用圈次指定的站
         *2.没有/有遥测，指定地面站，使用指定的站
         *3.有遥测，没有指定地面站，使用供应商遥测来源的站点*/
        if (needChangeSta) {
            // 避免接收遥测,影响站点赋值
            if (!isNew) {
                telemetryPlanService.lambdaUpdate().set(BTelemetryPlan::getSendStationId, station.getId())
                        .set(BTelemetryPlan::getUpdateTime, LocalDateTime.now())
                        .eq(BTelemetryPlan::getId, telemetryPlan.getId()).update();
            }
        }
        redisService.set(statcionKey.concat("lock"), station.getProviderId());
        redisService.set(statcionKey.concat("send"), station.getBitMark());
        log.info("插入盲发指令： {},指定地面站：{}", ety.getId(), station.getBitMark());
        final InstructionSendThread exThread = thread;
        final BStation exStation = station;
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            exThread.updateSort(1, true);
            exThread.blindAddTelemetryPlanIns(ety, exStation);
        });
        return CommonResponse.success(telemetryPlan);
    }

    /**
     * 插入指令
     */
    @RequestMapping(value = "/insertBlindBlockIns")
    @SaCheckPermission(value = "instructionSend:sendDirectly")
    public CommonResponse<Object> insertBlindBlockIns(HttpServletRequest request, @RequestParam("telemetryPlanId") Long telemetryPlanId
            , @RequestParam("insInfo") String insInfo, Long stationId, Long satelliteId) {
        String redisKey = "blindAddTelemetryPlanIns" + telemetryPlanId;
        if (redisService.hasKey(redisKey)) {
            return CommonResponse.error(telemetryPlanId + "正在发送指令，请等待处理完成。。");
        }
        InsertInsCustomBlockVo dataBlock = JacksonUtil.parseObject(insInfo, InsertInsCustomBlockVo.class);

        boolean needChangeSta, isNew = false;
        BTelemetryPlan telemetryPlan = telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getId, telemetryPlanId).one();
        if (null == telemetryPlan && null == stationId) {
            return CommonResponse.error("圈次ID错误" + telemetryPlanId);
        }
        BStation station = null;
        // List<BProvider> pList = providerService.lambdaQuery().eq(BProvider::getIsDisable, false).list();
        String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, satelliteId);
        boolean isIng = ObjectUtils.isNotEmpty(redisService.get(telemetryKey));
        if (!isIng) {
            // 没有过境 ，查询前后30分钟的数据
            LocalDateTime now = DateUtil.nowWithoutMillisecond();
            List<BTelemetryPlan> planList =
                    telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getSatelliteId, satelliteId)
                            .eq(BTelemetryPlan::getStatus, TaskStatusEnum.NORMAL.getStatus())
                            .between(BTelemetryPlan::getScheduledStartTime, now.minusMinutes(30), now.plusMinutes(30))
                            .orderByAsc(BTelemetryPlan::getScheduledStartTime).list();
            if (CollectionUtils.isEmpty(planList)) {
                if (null == stationId) {
                    return CommonResponse.error("未有遥测信息，请选择地面站");
                }
                station = stationService.lambdaQuery().eq(BStation::getId, stationId).isNotNull(BStation::getBitMark).one();
                if (null == station) {
                    return CommonResponse.error("地面站不存在或标识配置错误，请检查");
                }
                BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, satelliteId)
                        .isNotNull(BSatellite::getStationCatalogNumber).one();
                if (null == satellite) {
                    return CommonResponse.error("卫星ID错误，请检查");
                }
                // 自主发送，创建圈次
                telemetryPlan = new BTelemetryPlan();
                telemetryPlan.setScheduledStartTime(now);
                telemetryPlan.setScheduledEndTime(now.plusMinutes(30));
                telemetryPlan.setActualStartTime(now);
                telemetryPlan.setIsAutoAdd(true);
                telemetryPlan.setSatelliteId(satelliteId);
                telemetryPlan.setCode(satellite.getEnName().toUpperCase() + "_" + DateUtil.format(now, "yyMMddHHmm"));
                telemetryPlan.setUpdateTime(now);
                telemetryPlan.setStatus(TaskStatusEnum.NORMAL.getStatus());
                telemetryPlan.setIsAutoAdd(true);
                telemetryPlan.setReceiveStationId(stationId);
                telemetryPlan.setSendStationId(stationId);
                telemetryPlanService.save(telemetryPlan);
                log.info("自动添加圈次:{}", telemetryPlan.getId());
                isNew = true;
            } else {
                telemetryPlan = planList.get(0);
                if (null != stationId) {
                    station = stationService.lambdaQuery().eq(BStation::getId, stationId)
                            .isNotNull(BStation::getBitMark).one();
                    if (null == station) {
                        return CommonResponse.error("地面站不存在或标识配置错误，请检查");
                    }
                }
            }
            telemetryPlan.setSendStation(station);
        } else {
            if (null != stationId) {
                station = stationService.lambdaQuery().eq(BStation::getId, stationId).isNotNull(BStation::getBitMark).one();
                if (null == station) {
                    return CommonResponse.error("地面站不存在或标识配置错误，请检查");
                }
            }
            telemetryPlan.setSendStation(station);
        }
        needChangeSta = null != stationId && !telemetryPlan.getSendStationId().equals(stationId);
        telemetryPlan.setSendStation(station);

        if (telemetryPlan.getSendStation() == null) {
            station = stationService.lambdaQuery().eq(BStation::getId, telemetryPlan.getSendStationId()).one();
            if (null == station) {
                return CommonResponse.error("数据错误，请检查站点");
            }
            telemetryPlan.setSendStation(station);
        }
        telemetryPlanId = telemetryPlan.getId();
        station = telemetryPlan.getSendStation();
        telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, telemetryPlan.getSatelliteId());
        Object objData = redisService.get(telemetryKey);
        int sort = 0;
        if (ObjectUtils.isNotEmpty(objData)) {
            InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(telemetryPlanId);
            if (null != thread) {
                if (!thread.isCanBlindSend() && !thread.isSuspend()) {
                    return CommonResponse.error("请先暂停队列再盲发指令。。");
                }
                RTelemetryPlanInstruction curIns = thread.getNodeInstruction(InsInsertTypeEnum.FIRST_NODE);
                sort = curIns == null ? 0 : curIns.getSort();
            }
        }
        Duration duration = Duration.between(LocalDateTime.now(), telemetryPlan.getScheduledStartTime());
        if (duration.toMinutes() > 30) {
            return CommonResponse.error("计划开始时间： " + DateUtil.formatLocalDateTime(telemetryPlan.getScheduledStartTime()) + " ， 30分钟内可盲发指令");
        } else if (duration.toMinutes() < 0 && null != telemetryPlan.getScheduledEndTime()) {
            Duration duration2 = Duration.between(telemetryPlan.getScheduledEndTime(), LocalDateTime.now());
            if (duration2.toMinutes() > 30) {
                return CommonResponse.error("计划结束时间： " + DateUtil.formatLocalDateTime(telemetryPlan.getScheduledEndTime()) + " ，30分钟内可盲发指令");
            }
        }
        /* 实体生成 */
        RTelemetryPlanInstruction ety = new RTelemetryPlanInstruction();
        RTelemetryPlanInstruction curIns = telemetryPlanInstructionService.lambdaQuery()
                .eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlanId)
                .ne(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.HANDLE_WAITING.getStatus())
                .orderByDesc(RTelemetryPlanInstruction::getSort).last("limit 1 offset 0").one();
        if (sort == 0 && null == curIns) {
            sort = 1;
        } else if (curIns != null && !curIns.getSort().equals(sort)) {
            sort = curIns.getSort() + 1;
        }
        log.info("{} 数据库圈次指令当前顺序为：{}", telemetryPlanId, sort);
        ety.setInstructionType(InstructionTypeEnum.getEnum(dataBlock.getInsType()));
        ety.setContent(dataBlock.getContent());
        ety.setInstructionId(null);
        ety.setDescription(dataBlock.getDescription());
        ety.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
        ety.setInsertTime(LocalDateTime.now());
        ety.setInsertUserId(satBasicFeignService.getUserInfo(ExtendedStpUtil.getToken(request)).getId());
        ety.setInstructionSendType(InsSendTypeEnum.BLIND_SEND.getType());
        ety.setSort(sort);
        ety.setTelemetryPlanId(telemetryPlanId);
        ety.setTaskType(telemetryPlan.getTaskType());
        ety.setTaskId(telemetryPlanId);
        ety.setSendType(2);
        /* 更新当前插入节点之后的指令排序 */
        telemetryPlanInstructionService.updateTelemetryPlanInstruction(sort, 1, telemetryPlanId);
        telemetryPlanInstructionService.save(ety);
        InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(telemetryPlanId);
        if (null == thread) {
            InstructionDataMessage data = new InstructionDataMessage();
            data.setSatelliteName(telemetryPlanId.toString());
            data.setTelemetryPlanId(telemetryPlanId);
            data.setSatelliteId(telemetryPlan.getSatelliteId());
            data.setProviderId(station.getProviderId());
            data.setSatelliteName(telemetryPlan.getSatelliteId().toString());
            thread = new InstructionSendThread(data);
            thread.init(false);
            InstructionSendCenter.satIdSendThreadMap.put(telemetryPlanId, thread);
        }
        thread.setProId(station.getProviderId());
        // 目标地址
        String statcionKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION, telemetryPlan.getSatelliteId());
        /*1.没有遥测，没有指定地面站，使用圈次指定的站
         *2.没有/有遥测，指定地面站，使用指定的站
         *3.有遥测，没有指定地面站，使用供应商遥测来源的站点*/
        if (needChangeSta) {
            // 避免接收遥测,影响站点赋值
            redisService.set(statcionKey.concat("lock"), station.getProviderId());
            if (!isNew) {
                telemetryPlanService.lambdaUpdate().set(BTelemetryPlan::getSendStationId, station.getId())
                        .set(BTelemetryPlan::getUpdateTime, LocalDateTime.now())
                        .eq(BTelemetryPlan::getId, telemetryPlan.getId()).update();
            }
        }
        redisService.set(statcionKey.concat("send"), station.getBitMark());
        log.info("插入盲发指令块： {},指定地面站：{}", ety.getId(), station.getBitMark());
        final InstructionSendThread exThread = thread;
        final BStation exStation = station;
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            exThread.updateSort(1, true);
            exThread.blindAddTelemetryPlanIns(ety, exStation);
        });
        return CommonResponse.success(telemetryPlan);
    }

    @RequestMapping(value = "/check")
    @SaCheckPermission(value = "内部使用")
    public CommonResponse<Object> check(Long satelliteId) {
        BSatellite satellite = satelliteService.getById(satelliteId);
        checkStart(satellite, InstructionStageTypeEnum.COMMON_BEFOR_JUDGE, InstructionTypeEnum.INDIRECT_INSTRUCTION);
        checkStart(satellite, InstructionStageTypeEnum.COMMON_BEFOR_JUDGE, InstructionTypeEnum.PROGRAM_CONTROL_INSTRUCTION_BLOCK);
        checkStart(satellite, InstructionStageTypeEnum.COMMON_BEFOR_JUDGE, InstructionTypeEnum.PROGRAM_CONTROL_DATA_BLOCK);
        checkStart(satellite, InstructionStageTypeEnum.COMMON_AFTER_JUDGE, InstructionTypeEnum.INDIRECT_INSTRUCTION);
        checkStart(satellite, InstructionStageTypeEnum.COMMON_AFTER_JUDGE, InstructionTypeEnum.PROGRAM_CONTROL_INSTRUCTION_BLOCK);
        checkStart(satellite, InstructionStageTypeEnum.COMMON_AFTER_JUDGE, InstructionTypeEnum.PROGRAM_CONTROL_DATA_BLOCK);
        return CommonResponse.success("");
    }

    public void checkStart(BSatellite satellite, InstructionStageTypeEnum typeEnum, InstructionTypeEnum instructionTypeEnum) {
        log.info("{}===={}+++++++++++++{}", satellite.getCnName(), typeEnum.getDescription(), instructionTypeEnum.getDesc());
        ServiceUtil.util.instructionRuleService.getEntityByCache(typeEnum, satellite.getId(), null, instructionTypeEnum.getType())
                .forEach(rule -> {
                    if (null != rule.getParamId()) {
                        BParam test = ServiceUtil.util.paramService.lambdaQuery().eq(BParam::getId, rule.getParamId()).eq(BParam::getSatelliteId, satellite.getId()).last(SystemGlobalConstant.LAST_ONE).one();
                        log.info("{} 单个==> {}", test.getParaCode(), rule.getRuleDesc());
                        log.info("=================");
                    } else {
                        String ruleDescCalc = rule.getRuleDesc(), ruleDesc = rule.getRuleDesc();
                        List<Long> paramIdList = new ArrayList<>();
                        StringBuffer calcDesc = new StringBuffer();
                        String[] paramIdArr = RegexUtil.getNumAndLetter(ruleDescCalc);
                        // 表达式ID及运算符替换
                        for (int parIndex = 0; parIndex < paramIdArr.length; parIndex++) {
                            String parId = paramIdArr[parIndex];
                            // 双数为ID
                            if (parIndex % 2 == 0) {
                                Long paramId = Long.valueOf(parId);
                                if (!paramIdList.contains(paramId)) {
                                    paramIdList.add(paramId);
                                }
                                BParam param = ServiceUtil.util.paramService.lambdaQuery().eq(BParam::getId, paramId).eq(BParam::getSatelliteId, satellite.getId()).last(SystemGlobalConstant.LAST_ONE).one();
//                                log.info("{} 表达式==>> {}", paramId, JacksonUtil.toJsonString(param));
                                if (null != param) {
                                    int idIndex = ruleDesc.indexOf(parId) + parId.length();
                                    String apendIdStr = ruleDesc.substring(0, idIndex), parVal = paramIdArr[parIndex + 1];
                                    // ID字符串
                                    calcDesc.append(apendIdStr.replaceFirst(parId, param.getParaCode()));
                                    // 截取ID之后的字符串
                                    ruleDesc = ruleDesc.substring(idIndex);
                                    int valIndex = ruleDesc.indexOf(parVal) + parVal.length();
                                    // value 之前的字符串
                                    String apendValStr = ruleDesc.substring(0, valIndex);
                                    String valStr = apendValStr.substring(apendValStr.indexOf(parVal));
                                    // 解析参数代号描述
                                    String valDesc = StringUtil.parseProcDesc(param.getProcDesc(), valStr);
                                    if (null != valDesc) {
                                        calcDesc.append(apendValStr.replaceFirst(valStr, valDesc));
                                    } else {
                                        calcDesc.append(apendValStr);
                                    }
                                    // 剩余的字符串
                                    ruleDesc = ruleDesc.substring(valIndex);
                                }
                            }
                            ruleDescCalc = ruleDescCalc.replace(parId, "0");
                        }
                        if (StringUtils.isNotEmpty(ruleDesc)) {
                            calcDesc.append(ruleDesc);
                        }
                        // Boolean result = ParamValidateUtil.validateBoolean(ruleDescCalc);
                        // log.info("{} =====表达式计算==={}========={}", ruleDescCalc, calcDesc, result);
                        log.info("表达式计算==={}", calcDesc);
                    }
                });
    }

    /**
     * 获取卫星间接指令
     */
    @RequestMapping(value = "/getIndirectInstruction")
    @SaCheckPermission(value = "instructionSend:manage")
    public CommonResponse<Object> getIndirectInstruction(Long satelliteId) {
        List<BInstruction> indirectInstructions = this.instructionService.lambdaQuery()
                .eq(BInstruction::getSatelliteId, satelliteId)
                .eq(BInstruction::getType, 2)
                .eq(BInstruction::getIsDisable, false)
                .list();
        return CommonResponse.success(indirectInstructions);
    }


    /**
     * 接收软件上注指令excel
     */
    @RequestMapping(value = "/handleUploadInstructionExcel")
    @SaCheckPermission(value = "instructionSend:manage")
    public CommonResponse<?> handleUploadInstructionExcel(@RequestParam MultipartFile file,
                                                          @RequestParam Long satelliteId,
                                                          @RequestParam String category,
                                                          HttpServletRequest request) {
        String tempName = UUID.randomUUID() + ".xlsx";
        String tempPath = System.getProperty("java.io.tmpdir") + File.separator + tempName;
        File excel = new File(tempPath);
        try {
            file.transferTo(excel);
            log.info("已接收到上注指令excel({})，准备将其移动到{}", file.getOriginalFilename(), tempPath);
        } catch (IOException e) {
            log.error("上注指令excel移动失败！", e);
        }

        /* 解析Excel */
        ExcelReader excelReader = ExcelUtil.getReader(tempPath);
        List<UploadInstruction> rawUploadInstructions = excelReader.readAll(UploadInstruction.class);
        List<UploadInstruction> uploadInstructions = new ArrayList<>();

        BSatellite satellite = this.satelliteService.getById(satelliteId);
        String insSatCode = satellite.getInstructionSatelliteCode();
        String header = "0" + insSatCode;
        for (UploadInstruction ins : rawUploadInstructions) {
            String content = StrUtil.deleteWhitespace(ins.getContent()).toUpperCase();
            if (!ObjectUtils.allNotNull(ins.getCode(), ins.getName(), content, ins.getChannelCode())) {
                continue;
            }
            ins.setContent(content);
            if (content.startsWith(header)) {
                excelReader.close();
                excel.delete();
                return CommonResponse.error("上注指令excel中存在已封装好的指令:" + content);
            }
            uploadInstructions.add(ins);
        }
        int uploadInsListSize = uploadInstructions.size();
        if (uploadInsListSize == 0) {
            excelReader.close();
            excel.delete();
            return CommonResponse.error("上传的上注指令excel格式错误或内容为空！");
        }

        /* 入库b_instruction表 */
        List<BInstruction> instructions = new ArrayList<>();
        InstructionFactory instructionFactory = new InstructionFactory(satelliteId);
        uploadInstructions.forEach(uploadInstruction -> {
            String dataBlock = instructionFactory.generateDataBlock(uploadInstruction);
            instructions.add(BInstruction.builder()
                    .id(IdUtil.getSnowflake(0, 0).nextId())
                    .code(uploadInstruction.getCode())
                    .name(uploadInstruction.getName())
                    .type(InstructionTypeEnum.PROGRAM_CONTROL_INSTRUCTION_BLOCK)
                    .content(dataBlock)
                    .isDisable(false)
                    .satelliteId(satelliteId)
                    .category(category)
                    .build());
        });
        this.instructionService.saveBatch(instructions);
        log.info("上注指令excel解析成功，正确数据条数：{}", uploadInsListSize);

        /* 入库r_telemetry_instruction表 */
        List<RTelemetryPlanInstruction> planInstructions = new ArrayList<>();
        LocalDateTime insertTime = LocalDateTime.now();
        Long userId = satBasicFeignService.getUserInfo(ExtendedStpUtil.getToken(request)).getId();

        // 自动添加指令到头部
        RTelemetryPlanInstruction lastIns = this.telemetryPlanInstructionService.lambdaQuery()
                .select(RTelemetryPlanInstruction::getSort)
                .eq(RTelemetryPlanInstruction::getSatelliteId, satelliteId)
                .eq(RTelemetryPlanInstruction::getInstructionSendType, InsSendTypeEnum.UPLOAD_SEND.getType())
                .eq(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.HANDLE_WAITING.getStatus())
                .orderByDesc(RTelemetryPlanInstruction::getSort)
                .last("limit 1 offset 0")
                .one();
        int lastSort = 0;
        if (ObjectUtil.isNotEmpty(lastIns)) {
            lastSort = lastIns.getSort() + 1;
        } else {
            lastSort = telemetryPlanInstructionService.lambdaQuery()
                    .eq(RTelemetryPlanInstruction::getInstructionSendType, InsSendTypeEnum.UPLOAD_SEND.getType())
                    .eq(RTelemetryPlanInstruction::getSatelliteId, satelliteId)
                    .count()
                    .intValue();
        }
        AtomicInteger sortIndex = new AtomicInteger(lastSort);
        instructions.forEach(instruction -> {
            planInstructions.add(RTelemetryPlanInstruction.builder()
                    .instructionType(InstructionTypeEnum.PROGRAM_CONTROL_INSTRUCTION_BLOCK)
                    .content(instruction.getContent())
                    .instructionId(instruction.getId())
                    .sort(sortIndex.getAndIncrement())
                    .description(instruction.getName())
                    .sendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus())
                    .insertTime(insertTime)
                    .sendType(InsJudgeTypeEnum.AUTO.getInsertType())
                    .insertUserId(userId)
                    .instructionSendType(InsSendTypeEnum.UPLOAD_SEND.getType())
                    .satelliteId(satelliteId)
                    .build());
        });
        this.telemetryPlanInstructionService.saveBatch(planInstructions);
        /* 处理完毕后删除文件 */
        excelReader.close();
        excel.delete();

        return CommonResponse.success();
    }

    /**
     * 插入指令-数传
     */
    @RequestMapping(value = "/insertInsByDataTrans")
    @SaCheckPermission(value = "内部使用")
    public CommonResponse<Object> insertInsByDataTrans(@RequestParam("satelliteId") Long satelliteId
            , @RequestParam("insertType") Integer insertType
            , @RequestParam("insList") String insList) {
        SUser user = ServiceUtil.util.getSystemUser();
        BSatellite satellite = satelliteService.getById(satelliteId);
        if (ObjectUtils.isEmpty(satellite)) {
            return CommonResponse.error("卫星ID错误");
        }
        log.info("数传插入指令 {}", satellite.getCnName());
        String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, satelliteId);
        Object objData = redisService.get(telemetryKey);
        if (ObjectUtils.isNotEmpty(objData)) {
            Long telemetryId = Long.parseLong(objData.toString());
            // 这里先写指令日志
            SServiceLog logInfo = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.INSTRUCTION_DATA_TRANS,
                    String.format("telemetryId:%s,insertType:%s,insList:%s", telemetryId, insertType, insList),
                    null, satelliteId);
            rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, logInfo);
            /* 先暂停*/
            CommonResponse<Object> susRet = suspendInsSending(telemetryId, user);
            if (!susRet.isStatus()) {
                log.error("{} 暂停队列失败 原因：{}", telemetryId, susRet.getMsg());
                return susRet;
            }
            /* 再插入指令，这里使用默认站点 */
            CommonResponse<Object> insertRet = insertIns(telemetryId, insertType, insList, null, user);
            if (!insertRet.isStatus()) {
                log.error("{} 插入指令失败 原因：{}", telemetryId, insertRet.getMsg());
                return insertRet;
            }
            /* 继续发送 */
            CommonResponse<Object> resRet = resumeInsSending(telemetryId, user);
            if (!resRet.isStatus()) {
                log.error("{} 继续队列失败 原因：{}", telemetryId, resRet.getMsg());
                return resRet;
            }
            return CommonResponse.success();
        }
        return CommonResponse.error("未匹配到过境圈次，数传没有随路遥测");
    }

    @RequestMapping(value = "/insertInsByTM")
    public CommonResponse<Object> insertInsByTM(@RequestParam("data") String aesData) {
        String data = Sm4Util.decrypt(aesData);
        if (StrUtil.isEmpty(data)) {
            return CommonResponse.error("数据错误");
        }
        TmInsertInsVo tmInsertInsVo = JacksonUtil.parseObject(data, TmInsertInsVo.class);
        tmInsertInsVo.getBlockVo().fromTm();

        List<InsertInstructionVo> insLists = Arrays.asList(new InsertInstructionVo(tmInsertInsVo.getBlockVo()));
        String insList = JacksonUtil.toJsonString(insLists);
        Integer insertType = InsInsertTypeEnum.LAST_NODE.getInsertType();
        Long satelliteId = tmInsertInsVo.getSatelliteId();
        SUser user = ServiceUtil.util.getSystemUser();
        BSatellite satellite = satelliteService.getById(satelliteId);
        log.info("TM【{}】数传插入指令 #{}", satellite.getCnName(), JacksonUtil.toJsonString(tmInsertInsVo));
        String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, satelliteId);
        Object objData = redisService.get(telemetryKey);
        if (ObjectUtils.isNotEmpty(objData)) {
            Long telemetryId = Long.parseLong(objData.toString());
            // 这里先写指令日志
            SServiceLog logInfo = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.INSTRUCTION_DATA_TRANS,
                    String.format("telemetryId:%s,insertType:%s,insList:%s", telemetryId, insertType, insList),
                    telemetryId, satelliteId);
            rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, logInfo);
//            if (ObjectUtil.isNotNull(logInfo)) {
//                return CommonResponse.success("已写入日志");
//            }
            /* 先暂停*/
            CommonResponse<Object> susRet = suspendInsSending(telemetryId, user);
            if (!susRet.isStatus()) {
                log.error("{} 暂停队列失败 原因：{}", telemetryId, susRet.getMsg());
                return susRet;
            }
            /* 再插入指令，这里使用默认站点 */
            CommonResponse<Object> insertRet = insertIns(telemetryId, insertType, insList, null, user);
            if (!insertRet.isStatus()) {
                log.error("{} 插入指令失败 原因：{}", telemetryId, insertRet.getMsg());
                return insertRet;
            }
            /* 继续发送 */
            CommonResponse<Object> resRet = resumeInsSending(telemetryId, user);
            if (!resRet.isStatus()) {
                log.error("{} 继续队列失败 原因：{}", telemetryId, resRet.getMsg());
                return resRet;
            }
            return CommonResponse.success();
        }
        return CommonResponse.error("未匹配到过境圈次，数传没有随路遥测");
    }

    /**
     * 将"遥控注入数据中的数据域"包装为“遥控注入数据”
     *
     * @param satelliteId 卫星id
     * @param channel     虚拟信道识别字(十六进制)
     * @param data        "遥控注入数据"中的数据域（十六进制）
     */
    @RequestMapping(value = "/generateInstructionBlock")
    @SaCheckPermission(value = "内部使用")
    public CommonResponse<?> generateInstructionBlock(Long satelliteId, String channel, String data) {
        InstructionFactory instructionFactory = new InstructionFactory(satelliteId);
        String instructionBlock = instructionFactory.getBaseInstruction().generateInstructionBlock(channel, data);
        return CommonResponse.success(instructionBlock);
    }

    @RequestMapping(value = "/test")
    @SaCheckPermission(value = "内部使用")
    public CommonResponse<?> test(Long satelliteId, String content, Integer insType) {
        return CommonResponse.success(ServiceUtil.util.instructionService.generateInstruction(satelliteId, content, insType));
    }


}