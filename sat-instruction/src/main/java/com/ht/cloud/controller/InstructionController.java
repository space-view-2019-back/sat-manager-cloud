package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.instruction.InstructionFactory;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BInstruction;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.entity.RUserInstructionSequence;
import com.ht.cloud.entity.RUserSequence;
import com.ht.cloud.enums.ErrorResponseEnum;
import com.ht.cloud.enums.InsInsertTypeEnum;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.InstructionTypeEnum;
import com.ht.cloud.sender.InstructionSendCenter;
import com.ht.cloud.sender.InstructionSendThread;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.vo.InsertInstructionVo;
import com.ht.cloud.vo.InstructionMessageVo;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-25
 **/

@RestController
@RequestMapping("/instruction")
public class InstructionController {

    @Autowired
    private IBInstructionService instructionService;

    @Autowired
    private IRTelemetryPlanInstructionService telemetryPlanInstructionService;

    @Autowired
    public IRedisService redisService;

    @Autowired
    private IRUserInstructionSequenceService instructionSequenceService;

    @Autowired
    private IRUserSequenceService userSequenceService;

    /**
     * 获取指令发送队列
     *
     * @param satelliteId 卫星ID
     */
    @RequestMapping(value = "/getInsList")
    public CommonResponse<Object> getInsList(@RequestParam Long satelliteId) {
        Long telemetryPlanId = validateSatelliteEntry(satelliteId);
        if (ObjectUtils.isNotEmpty(telemetryPlanId)) {
            /* 获取当前圈次指令 */
            List<RTelemetryPlanInstruction> instructionList = ServiceUtil.util.telemetryPlanInstructionService
                    .lambdaQuery().eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlanId)
                    .ne(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.REMOVE.getStatus())
                    .orderByAsc(RTelemetryPlanInstruction::getSort).list();
            Map<String, Object> retMap = new HashMap<>();
            /**
             * queueStatus = 0  中止状态，不能发送指令和操作【开始】和【暂停】按钮
             * queueStatus = 1  暂停状态，可以发送指令和操作【开始】按钮 ，显示【开始】按钮
             * queueStatus = 2  正常状态，不可以发送指令和操作【开始】按钮，显示【暂停】按钮
             */
            retMap.put("queueStatus", 0);
            InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(satelliteId);
            if (null != thread) {
                //暂停状态，可用点击继续还有发送指令按钮
                retMap.put("updateQueue", thread.isSuspend() ? 1 : 2);
            }
            List<InstructionMessageVo> dataList = new ArrayList<>();
            if (!instructionList.isEmpty()) {
                /* 初始化指令队列 */
                instructionList.forEach(instruction -> {
                    InstructionMessageVo sendData = new InstructionMessageVo();
                    //深copy 避免影响当前实体
                    BeanUtils.copyProperties(instruction, sendData);
                    //【前判成功】【上注成功】【中止发送】 三种情况之外需要处理
                    if (!InstructionStatusEnum.PREJUDGE_GOING.getStatus().equals(instruction.getSendStatus())
                            && !InstructionStatusEnum.SEND_WAITING.getStatus().equals(instruction.getSendStatus())
                            && !InstructionStatusEnum.AFTERJUDGE_WAITING.getStatus().equals(instruction.getSendStatus())) {
                        /* 获取缓存的前后判日志并转成对象 */
                        String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INSTRUCTION_TELEMETRY_PLAN_INSTRUCTION_ID, instruction.getId());
                        Map<String, List<InstructionMessageVo>> judgeLogMap = new HashMap<>();
                        ServiceUtil.util.redisService.hGetAll(redisKey).forEach((logType, logList) -> {
                            judgeLogMap.put(logType.toString(), JacksonUtil.parseObject(logList.toString(), new TypeReference<List<InstructionMessageVo>>() {
                            }));
                        });
                        sendData.setJudgeLog(judgeLogMap);
                        /* 获取缓存的前后判参数并转成对象*/
                        String paramKey = String.format(RedisGlobalConstant.HASH_SMC_INSTRUCTION_TELEMETRY_PLAN_INSTRUCTION_ID_PARAM, instruction.getId());
                        List<InstructionMessageVo> paramDataList = new ArrayList<>();
                        ServiceUtil.util.redisService.lRange(paramKey, 0, -1).forEach(item -> {
                            paramDataList.add(JacksonUtil.parseObject(item.toString(), InstructionMessageVo.class));
                        });
                        sendData.setParamData(paramDataList);
                    }
                    dataList.add(sendData);
                });
            }
            retMap.put("queueData", dataList);
            return CommonResponse.success(retMap);
        }
        return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED);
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
    public CommonResponse<Object> suspendInsSending(@RequestParam Long satelliteId) {
        InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(satelliteId);
        /* 指令发送线程存在，且是正常状态 */
        if (ObjectUtils.isNotEmpty(thread)
                && !thread.isStop()
                && !thread.isSuspend()) {
            thread.suspendThread();
            return CommonResponse.success();
        }
        return CommonResponse.error("当前卫星已经出境！！");
    }

    /**
     * 指令发送继续
     *
     * @param satelliteId 卫星ID
     */
    @RequestMapping(value = "/resumeInsSending")
    public CommonResponse<Object> resumeInsSending(@RequestParam Long satelliteId) {
        InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(satelliteId);
        /* 指令发送线程存在，且没有被暂停发送 */
        if (ObjectUtils.isNotEmpty(thread)) {
            if (!thread.isSuspend()) {
                return CommonResponse.error("当前卫星没有暂停，请先暂停！！");
            }
            thread.resumeThread();
            return CommonResponse.success();
        }
        return CommonResponse.error("当前卫星已经出境！！");
    }


    /**
     * 指令发送中止
     *
     * @param satelliteId 卫星ID
     */
    @RequestMapping(value = "/stopInsSending")
    public CommonResponse<Object> stopInsSending(@RequestParam Long satelliteId) {
        InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(satelliteId);
        /* 指令发送线程存在，且没有被中止发送 */
        if (ObjectUtils.isNotEmpty(thread)
                && !thread.isStop()) {
            thread.stopThread();
            return CommonResponse.success();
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
    public CommonResponse<Object> removeIns(@RequestParam("satelliteId") Long satelliteId, @RequestParam("insId") Long insId) {
        /* 校验当前卫星过境圈次 */
        Long telemetryPlanId = validateSatelliteEntry(satelliteId);
        /* 当前卫星有过境，可以做移除指令的操作 */
        if (ObjectUtils.isNotEmpty(telemetryPlanId)) {
            InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(satelliteId);
            /* 队列必须暂停才能插入指令 */
            if (ObjectUtils.isEmpty(thread)
                    || thread.isStop()
                    || !thread.isSuspend()) {
                return CommonResponse.error("请先暂停，再进行指令发送！！！");
            }
            RTelemetryPlanInstruction dbPlanIns = telemetryPlanInstructionService.lambdaQuery().eq(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.HANDLE_WAITING.getStatus())
                    .eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlanId)
                    .eq(RTelemetryPlanInstruction::getId, insId).one();
            if (ObjectUtils.isNotEmpty(dbPlanIns)) {
                telemetryPlanInstructionService.lambdaUpdate().set(RTelemetryPlanInstruction::getSendDesc, dbPlanIns.getSendDesc().concat("--手动移除"))
                        .set(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.REMOVE.getStatus())
                        .set(RTelemetryPlanInstruction::getUpdateTime, LocalDateTime.now())
                        .eq(RTelemetryPlanInstruction::getId, insId).update();
                thread.removeInstruction(dbPlanIns);
            }
        }
        return CommonResponse.error("当前卫星已经出境！！");
    }

    /**
     * 插入指令
     *
     * @param request httpRequest
     * @param insInfo 指令信息
     */
    @RequestMapping(value = "/insertIns")
    public CommonResponse<Object> insertIns(HttpServletRequest request, @RequestBody InsertInstructionVo insInfo) {
        /* 校验当前卫星过境圈次 */
        Long telemetryPlanId = validateSatelliteEntry(insInfo.getSatelliteId());
        /* 当前卫星有过境，可以做插入指令的操作 */
        if (ObjectUtils.isNotEmpty(telemetryPlanId)) {
            InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get(insInfo.getSatelliteId());
            /* 队列必须暂停才能插入指令 */
            if (ObjectUtils.isEmpty(thread)
                    || thread.isStop()
                    || !thread.isSuspend()) {
                return CommonResponse.error("请先暂停，再进行指令发送！！！");
            }

            InsInsertTypeEnum insertType = InsInsertTypeEnum.getEnum(insInfo.getInsertType());
            if (ObjectUtils.isEmpty(insertType)) {
                return CommonResponse.error("插入类型【insertType】不正确！！！");
            }
            RTelemetryPlanInstruction dbPlanIns = thread.getNodeInstruction(insertType);
            /* 插入指令的节点正确，并且含有插入指令 */
            if (ObjectUtils.isNotEmpty(dbPlanIns)
                    && ObjectUtils.isNotEmpty(insInfo.getInsList())) {
                /* 生成指令队列 */
                List<RTelemetryPlanInstruction> addList = new ArrayList<>();
                for (int index = 0; index < insInfo.getInsList().size(); index++) {
                    Long insId = insInfo.getInsList().get(index);
                    BInstruction dbIns = instructionService.lambdaQuery().eq(BInstruction::getId, insId)
                            .eq(BInstruction::getSatelliteId, insInfo.getSatelliteId())
                            .eq(BInstruction::getIsDisable, false).one();
                    /* 校验前台传过来的ID */
                    if (ObjectUtils.isEmpty(dbIns)) {
                        return CommonResponse.error("指令错误！！请检查指令！！");
                    }
                    /* 实体生成 */
                    RTelemetryPlanInstruction ety = new RTelemetryPlanInstruction();
                    ety.setInstructionType(dbIns.getType());
                    ety.setContent(dbIns.getContent());
                    ety.setInstructionId(dbIns.getId());
                    ety.setSort(dbPlanIns.getSort() + index);
                    ety.setDescription(dbIns.getName());
                    ety.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
                    ety.setInsertTime(LocalDateTime.now());
                    ety.setTelemetryPlanId(dbPlanIns.getTelemetryPlanId());
                    ety.setTaskType(dbPlanIns.getTaskType());
                    ety.setTaskId(dbPlanIns.getTaskId());
                    ety.setSendType(2);
                    ety.setInsertUserId(AuthUtil.getUserInfo(request).getId());
                    addList.add(ety);
                }
                /* 更新当前插入节点之后的指令排序 */
                telemetryPlanInstructionService.lambdaUpdate().eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlanId)
                        .ge(RTelemetryPlanInstruction::getSort, dbPlanIns.getSort()).update();
                /* 批量插入 */
                telemetryPlanInstructionService.saveBatch(addList);
                if (insInfo.getInsertType().equals(1)) {
                    thread.addInstructionToFirst(addList);
                } else {
                    thread.addInstructionToLast(addList);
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
    public CommonResponse<Object> queryInstructionGroupBySatelliteId(Long satelliteId) {
        Map<String, List<BInstruction>> insMap = instructionService.lambdaQuery().
                eq(BInstruction::getSatelliteId, satelliteId).
                eq(BInstruction::getIsDisable, false).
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
            default:
                break;
        }
        return CommonResponse.error("generateInstruction 参数错误");
    }

    /**
     * 根据 指令模板包装 生成指令块
     *
     * @return 指令块
     */
    @PostMapping(value = "/generateInstructionBlock")
    public CommonResponse<String> generateInstructionBlock(@RequestBody Map<String, Object> paramMap) {
        String startTime = paramMap.get("startTime").toString(),
                endTime = paramMap.get("endTime").toString();
        Long templateId = Long.valueOf(paramMap.get("templateId").toString()),
                satelliteId = Long.valueOf(paramMap.get("satelliteId").toString());
        Map<Long, String> configMap = (Map<Long, String>) paramMap.get("configMap");
        InstructionFactory susatInstructionFactory = new InstructionFactory(satelliteId);
        try {
            return CommonResponse.success(susatInstructionFactory.generateInstructionBlock(templateId, configMap, startTime, endTime));
        } catch (Exception e) {
            return CommonResponse.error(e.getMessage());
        }
    }

    /**
     * 删除指令
     */
    @RequestMapping("/deleteIntruction")
    public CommonResponse deleteIntruction(Long instructionId) {
        /*删除指令*/
        instructionService.lambdaUpdate().eq(BInstruction::getId, instructionId).remove();
        /*获取指令与队列关联表*/
        List<RUserInstructionSequence> instructionSequences = instructionSequenceService.lambdaQuery().
                eq(RUserInstructionSequence::getInstructionId, instructionId).list();
        for (RUserInstructionSequence userInstructionSequence : instructionSequences) {
            Long sequenceId = userInstructionSequence.getSequenceId();
            RUserSequence userSequences = userSequenceService.lambdaQuery().eq(RUserSequence::getId, sequenceId).one();
            String content = userSequences.getContent();
            List<String> list = Arrays.asList(content.split(","));
            ArrayList arrayList = new ArrayList(list);
            List<String> removeList = new ArrayList<>();
            for (String s : list) {
                Long s1 = Long.parseLong(s);
                if (s1.equals(instructionId)) {
                    removeList.add(s);
                }
            }
            if (removeList.size() > 0) {
                arrayList.removeAll(removeList);
                System.out.println(arrayList);
            }
            //删除指令id后如果为不为空更新快速队列,为空则删除整个快速队列
            if (CollectionUtil.isNotEmpty(arrayList)) {
                String content1 = String.valueOf(arrayList).replaceAll("(?:\\[|null|\\]| +)", "");
                userSequences.setContent(content1);
                userSequenceService.saveOrUpdate(userSequences);
            } else {
                userSequenceService.lambdaUpdate().eq(RUserSequence::getId, sequenceId).remove();
            }
        }
        instructionSequenceService.lambdaUpdate().eq(RUserInstructionSequence::getInstructionId, instructionId).remove();
        return CommonResponse.success();
    }
}