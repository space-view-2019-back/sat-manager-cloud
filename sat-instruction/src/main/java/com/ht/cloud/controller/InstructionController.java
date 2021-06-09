package com.ht.cloud.controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alibaba.nacos.client.naming.utils.CollectionUtils;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.bo.instruction.InstructionFactory;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BInstruction;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.entity.STelemetryPlanQueueLog;
import com.ht.cloud.enums.InsInsertTypeEnum;
import com.ht.cloud.enums.InsSendTypeEnum;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.InstructionTypeEnum;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.sender.InstructionSendCenter;
import com.ht.cloud.sender.InstructionSendThread;
import com.ht.cloud.service.IBInstructionService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISTelemetryPlanQueueLogService;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.vo.InsertInstructionVo;

import lombok.extern.slf4j.Slf4j;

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
    private IBInstructionService instructionService;

    @Autowired
    private IBTelemetryPlanService telemetryPlanService;

    @Autowired
    private IRTelemetryPlanInstructionService telemetryPlanInstructionService;

    @Autowired
    public ISTelemetryPlanQueueLogService telemetryPlanQueueLogService;

    @Autowired
    public IRedisService redisService;

    /**
     * 获取指令发送队列
     *
     * @param satelliteId 卫星ID
     */
    @RequestMapping(value = "/getInsList")
    public CommonResponse<Object> getInsList(@RequestParam Long telemetryPlanId) {
        BTelemetryPlan telemetryPlan = telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getId, telemetryPlanId).one();
        if (null == telemetryPlan) {
            return CommonResponse.error("圈次ID错误");
        }
        Long validateTelemetryPlanId = validateSatelliteEntry(telemetryPlan.getSatelliteId());
        InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(telemetryPlanId);

        if (ObjectUtils.isNotEmpty(validateTelemetryPlanId) && null != thread) {
            thread.pushCurrentQueueMessage();
            return CommonResponse.success();
        } else {
            List<STelemetryPlanQueueLog> logList = telemetryPlanQueueLogService.lambdaQuery().eq(STelemetryPlanQueueLog::getTelemetryPlanId, telemetryPlanId).list();
            if (!CollectionUtils.isEmpty(logList)) {
                //推送当前队列信息
                WebSocketMessage webSocketMsg =
                        new WebSocketMessage(WebSocketPushEnum.INSTRUCTION, telemetryPlanId.toString(), logList.get(0).getQueueLog());
                ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, webSocketMsg);
            } else {
                InstructionDataMessage data = new InstructionDataMessage();
                data.setSatelliteName(telemetryPlan.getSatelliteId().toString());
                data.setTelemetryPlanId(telemetryPlanId);
                InstructionSendThread newThread = new InstructionSendThread(data);
                newThread.init(false);
                newThread.pushCurrentQueueMessage();
            }
        }
        return CommonResponse.success();
    }

    /**
     * 校验当前卫星过境圈次
     *
     * @return 过境返回具体的圈次，否则为null
     */
    private Long validateSatelliteEntry(Long satelliteId) {
        String redisKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_ID_TELEMETRY_PLAN, satelliteId);
        Object objData = redisService.get(redisKey);
        if (ObjectUtils.isNotEmpty(objData)) {
            return Long.valueOf(objData.toString());
        }
        return null;
    }

    /**
     * 暂停指令发送
     *
     * @param satelliteId 卫星ID
     */
    @RequestMapping(value = "/suspendInsSending")
    public CommonResponse<Object> suspendInsSending(@RequestParam Long telemetryPlanId, HttpServletRequest request) {
        // 获取当前登录用户的参数权限
        BTelemetryPlan telemetryPlan = telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getId, telemetryPlanId).one();
        if (null == telemetryPlan) {
            return CommonResponse.error("圈次ID错误");
        }
        /* 校验当前卫星过境圈次 */
        Long validateTelemetryPlanId = validateSatelliteEntry(telemetryPlan.getSatelliteId());
        /* 当前卫星有过境，可以做操作 */
        if (ObjectUtils.isNotEmpty(validateTelemetryPlanId)) {
            InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(telemetryPlanId);
            /* 指令发送线程存在，且是正常状态 */
            if (ObjectUtils.isNotEmpty(thread)) {
                if (thread.isStop()) {
                    return CommonResponse.error("当前队列已经停止，无法暂停！");
                } else if (thread.isSuspend()) {
                    return CommonResponse.success();
                }
                thread.suspendThread("用户【" + AuthUtil.getUserInfo(request).getUsername() + "】手动暂停");
                return CommonResponse.success();
            }
        }
        return CommonResponse.error("当前卫星已经出境！！");
    }

    /**
     * 指令发送继续
     *
     * @param satelliteId 卫星ID
     */
    @RequestMapping(value = "/resumeInsSending")
    public CommonResponse<Object> resumeInsSending(@RequestParam Long telemetryPlanId, HttpServletRequest request) {
        BTelemetryPlan telemetryPlan = telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getId, telemetryPlanId).one();
        if (null == telemetryPlan) {
            return CommonResponse.error("圈次ID错误");
        }
        /* 校验当前卫星过境圈次 */
        Long validateTelemetryPlanId = validateSatelliteEntry(telemetryPlan.getSatelliteId());
        /* 当前卫星有过境，可以做操作 */
        if (ObjectUtils.isNotEmpty(validateTelemetryPlanId)) {
            InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(telemetryPlanId);
            /* 指令发送线程存在，且没有被暂停发送 */
            if (ObjectUtils.isNotEmpty(thread)) {
                if (thread.isStop()) {
                    return CommonResponse.error("当前队列已经停止，无法继续发送指令！");
                } else if (!thread.isSuspend()) {
                    return CommonResponse.error("当前卫星没有暂停，请先暂停！！");
                }
                thread.resumeThread("用户【[" + AuthUtil.getUserInfo(request).getUsername() + "】手动继续发送指令！！");
                return CommonResponse.success();
            }
        }
        return CommonResponse.error("当前卫星已经出境！！");
    }


    /**
     * 指令发送中止
     *
     * @param satelliteId 卫星ID
     */
    @RequestMapping(value = "/stopInsSending")
    public CommonResponse<Object> stopInsSending(@RequestParam Long telemetryPlanId, HttpServletRequest request) {
        BTelemetryPlan telemetryPlan = telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getId, telemetryPlanId).one();
        if (null == telemetryPlan) {
            return CommonResponse.error("圈次ID错误");
        }
        /* 校验当前卫星过境圈次 */
        Long validateTelemetryPlanId = validateSatelliteEntry(telemetryPlan.getSatelliteId());
        /* 当前卫星有过境，可以做移除指令的操作 */
        if (ObjectUtils.isNotEmpty(validateTelemetryPlanId)) {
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
                thread.stopThread("用户【["+ AuthUtil.getUserInfo(request).getUsername()+"】手动中止发送指令！！");
                return CommonResponse.success();
            }
        }
        return CommonResponse.error("当前卫星已经出境！！");
    }

    /**
     * 移除指令队列中的指令
     *
     * @param satelliteId 卫星ID
     * @param insId       指令ID
     * @return 移除状态
     */
    @RequestMapping(value = "/removeIns")
    public CommonResponse<Object> removeIns(@RequestParam("telemetryPlanId") Long telemetryPlanId, @RequestParam("insId") Long insId) {
        BTelemetryPlan telemetryPlan = telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getId, telemetryPlanId).one();
        if (null == telemetryPlan) {
            return CommonResponse.error("圈次ID错误");
        }
        RTelemetryPlanInstruction dbPlanIns = telemetryPlanInstructionService.lambdaQuery().eq(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.HANDLE_WAITING.getStatus())
                .eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlanId)
                .eq(RTelemetryPlanInstruction::getId, insId).one();
        if (ObjectUtils.isEmpty(dbPlanIns)) {
            return CommonResponse.error("圈次指令ID错误");
        }
        /* 校验当前卫星过境圈次 */
        Long validateTelemetryPlanId = validateSatelliteEntry(telemetryPlan.getSatelliteId());
        /* 当前卫星有过境，可以做移除指令的操作 */
        if (ObjectUtils.isNotEmpty(validateTelemetryPlanId)) {
            InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(telemetryPlanId);
            /* 队列必须暂停才能插入指令 */
            if (ObjectUtils.isEmpty(thread)
                    || thread.isStop()
                    || !thread.isSuspend()) {
                return CommonResponse.error("请先暂停，再进行指令发送！！！");
            }
            //没有过境直接移除
            telemetryPlanInstructionService.lambdaUpdate().set(RTelemetryPlanInstruction::getSendDesc, "手动移除-"+dbPlanIns.getSendDesc())
            .set(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.REMOVE.getStatus())
            .set(RTelemetryPlanInstruction::getUpdateTime, LocalDateTime.now()) 
            .eq(RTelemetryPlanInstruction::getId, insId).update();
            thread.removeInstruction(dbPlanIns);
            return CommonResponse.success();
        }
        return CommonResponse.error("当前卫星已经出境！！");
    }


    /**
     * 插入指令
     *
     * @param request         httpRequest
     * @param satelliteId     卫星ID
     * @param insertType      插入类型
     * @param insInfo.insList 指令list
     * @return
     */
    @RequestMapping(value = "/insertIns")
    public CommonResponse<Object> insertIns(HttpServletRequest request, @RequestParam("telemetryPlanId") Long telemetryPlanId
            , @RequestParam("insertType") Integer insertType
            , @RequestParam("insList") String insList) {
        BTelemetryPlan telemetryPlan = telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getId, telemetryPlanId).one();
        if (null == telemetryPlan) {
            return CommonResponse.error("圈次ID错误");
        }
        /* 校验当前卫星过境圈次 */
        Long validateTelemetryPlanId = validateSatelliteEntry(telemetryPlan.getSatelliteId());
        InsInsertTypeEnum insertTypeEnum = InsInsertTypeEnum.getEnum(insertType);
        /* 当前卫星有过境，可以做插入指令的操作 */
        if (ObjectUtils.isNotEmpty(validateTelemetryPlanId)) {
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
            List<InsertInstructionVo> insLists = JacksonUtil.parseObject(insList, new TypeReference<List<InsertInstructionVo>>() {
            });
            /* 插入指令的节点正确，并且含有插入指令 */
            if (ObjectUtils.isNotEmpty(insLists)) {
                /* 生成指令队列 */
                List<RTelemetryPlanInstruction> addList = new ArrayList<>();
                for (int index = 0; index < insLists.size(); index++) {
                    InsertInstructionVo insVo = insLists.get(index);
                    Long insId = insVo.getId();
                    BInstruction dbIns = instructionService.lambdaQuery().eq(BInstruction::getId, insId)
                            .eq(BInstruction::getSatelliteId, telemetryPlan.getSatelliteId())
                            .eq(BInstruction::getIsDisable, false).one();
                    /* 校验前台传过来的ID */
                    if (ObjectUtils.isEmpty(dbIns)
                            || null == InsSendTypeEnum.getEnum(insVo.getSendType())) {
                        return CommonResponse.error("指令错误！！请检查指令！！");
                    }
                    /* 实体生成 */
                    RTelemetryPlanInstruction ety = new RTelemetryPlanInstruction();
                    try {
                        CommonResponse<String> generateRet= generateInstruction(dbIns.getSatelliteId(), dbIns.getContent(), dbIns.getType());
                        if(!generateRet.isStatus()) {
                            return CommonResponse.error(generateRet.getMsg());
                        }
                        ety.setContentBlock(generateRet.getInfo());
                    }catch (Exception e) {
                       log.error(e.getMessage(),e);
                    }
                    ety.setInstructionType(dbIns.getType());
                    ety.setContent(dbIns.getContent());
                    ety.setInstructionId(dbIns.getId());
                    ety.setDescription(dbIns.getName());
                    ety.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
                    ety.setInsertTime(LocalDateTime.now());
                    ety.setInstructionSendType(insVo.getSendType());
                    if(null != dbPlanIns) {
                        ety.setSort(dbPlanIns.getSort()+index+1);
                        ety.setTelemetryPlanId(dbPlanIns.getTelemetryPlanId());
                        ety.setTaskType(dbPlanIns.getTaskType());
                        ety.setTaskId(dbPlanIns.getTaskId());
                    }else {
                        ety.setSort(index+1);
                        ety.setTelemetryPlanId(validateTelemetryPlanId);
                        ety.setTaskType(1);
                        ety.setTaskId(validateTelemetryPlanId);
                    }
                    ety.setSendType(2);
                    ety.setInsertUserId(AuthUtil.getUserInfo(request).getId());
                    addList.add(ety);
                }
                if(dbPlanIns != null) {
                    /* 更新当前插入节点之后的指令排序 */
                    telemetryPlanInstructionService.updateTelemetryPlanInstruction(dbPlanIns.getSort(), insLists.size(), telemetryPlanId);
                }
                /* 批量插入 */
                telemetryPlanInstructionService.saveBatch(addList);
                /*可执行指令队列为空，或者用户选择插入首节点，都按照插入首节点的方式来处理*/
                if (dbPlanIns == null 
                    || insertTypeEnum.equals(InsInsertTypeEnum.FIRST_NODE)) {
                    thread.addInstructionToFirst(addList);
                } else {
                    thread.addInstructionToLast(addList);
                }
                if(!InsSendTypeEnum.WAIT_INS.equals(InsSendTypeEnum.getEnum(addList.get(0).getInstructionSendType()))) {
                    thread.resumeThread("插入指令，系统自动继续");
                }
                return CommonResponse.success();
            }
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
    @SuppressWarnings("unchecked")
    public CommonResponse<Object> queryInstructionGroupBySatelliteId(Long satelliteId) {
        Map<String, List<BInstruction>> insMap = instructionService.lambdaQuery().
                eq(BInstruction::getSatelliteId, satelliteId).
                orderByAsc(BInstruction::getCategory, BInstruction::getCode).
                list().stream().collect(Collectors.groupingBy(BInstruction::getCategory));
        return CommonResponse.success(insMap);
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
    public CommonResponse<String> generateInstruction(Long satelliteId, String content, Integer insType) {
        InstructionFactory instructionFactory = new InstructionFactory(satelliteId);
        InstructionTypeEnum insTypeEnum = InstructionTypeEnum.getEnum(insType);
        switch (insTypeEnum) {
            //直接指令
            case DIRECT_INSTRUCTION:
                return CommonResponse.success(instructionFactory.generateDirectInstruction(content));
            //间接指令
            case INDIRECT_INSTRUCTION:
                return CommonResponse.success(instructionFactory.generateIndirectInstruction(content));
              //程控数据块  程控指令块
            case PROGRAM_CONTROL_INSTRUCTION_BLOCK:
            case PROGRAM_CONTROL_DATA_BLOCK:
                return CommonResponse.success(instructionFactory.generateInstructionFrame(content));
            default:
                break;
        }
        return CommonResponse.error("generateInstruction 参数错误");
    }

    /**
     * 根据 指令模板包装 生成指令块
     *
     * @param satelliteId 卫星id
     * @param templateId  指令模板ID
     * @param configMap   模板配置
     * @param startTime   任务开始时间
     * @param endTime     任务结束时间
     * @return 指令块
     */
    @PostMapping(value = "/generateInstructionBlock")
    public CommonResponse<String> generateInstructionBlock(@RequestBody Map<String, Object> paramMap) {
        String startTime = paramMap.get("startTime").toString(),
                endTime = paramMap.get("endTime").toString();
        Long templateId = Long.valueOf(paramMap.get("templateId").toString()),
                satelliteId = Long.valueOf(paramMap.get("satelliteId").toString());
        @SuppressWarnings("unchecked")
        Map<Long, String> configMap = (Map<Long, String>) paramMap.get("configMap");
        InstructionFactory susatInstructionFactory = new InstructionFactory(satelliteId);
        try {
            return CommonResponse.success(susatInstructionFactory.generateInstructionBlock(templateId, configMap, startTime, endTime));
        } catch (Exception e) {
            return CommonResponse.error(e.getMessage());
        }
    }

}