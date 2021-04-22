package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.dao.mapper.BInstructionRuleMapper;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.InstructionJudgeRulesUtils;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.thread.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * <p>
 * 指令状态判读实现类
 * </p>
 *
 * @author LJH
 * @since 2021-04-16
 */
@Slf4j
@Service
public class BInstructionRuleServiceImpl extends ServiceImpl<BInstructionRuleMapper, BInstructionRule> implements IBInstructionRuleService {
    //思路
    //1.mq传过来 temeletryPlanId  根据id 去t_temeletry_plan_instruction表里根据 telemetry_plan_id 查出对应数据
    //2.解析数据,拿到type,1.2不仅要进行公共前后判,还要进行私有判断,而3.4仅需进行公共前后判
    //3.如果为1.2  那么先进入私判的方法内,方法第一行即先进行公共前后判,执行完毕后再进入私判的逻辑
    @Autowired
    IBInstructionRuleService instructionRuleService;
    @Autowired
    IRTelemetryPlanInstructionService irTelemetryPlanInstructionService;
    @Autowired
    IBInstructionService instructionService;
    @Autowired
    IBSatelliteService satelliteService;
    @Autowired
    IBParamRuleService paramRuleService;
    @Autowired
    IBParamService paramService;
    @Autowired
    IBParamDataService paramDataService;
    @Autowired
    private IRedisService redisService;

    private ConcurrentHashMap<Long, Boolean> satelliteTheradFlagMap = new ConcurrentHashMap<>();
    private ConcurrentHashMap<Long, Boolean> satelliteTheradFlagMap2 = new ConcurrentHashMap<>();
    private ConcurrentHashMap<Long, Boolean> satelliteTheradFlagMap3 = new ConcurrentHashMap<>();
    private ConcurrentHashMap<Long, Boolean> satelliteTheradFlagMap4 = new ConcurrentHashMap<>();

    // private LinkedList<RTelemetryPlanInstruction> instructionPlanList = new LinkedList<>();  //这里吗  对,方法开始前就初始化了   估计是后面执行方法时候,里面会累积数据
    private final int pollingTime = 10;
    private int resendCount = 0; // 错误重发次数

    public static Boolean isSent = false; // 指令是否发送成功
    public static Boolean isPreJudged = false; // 指令已前判
    Integer isAwait = null;
    private LocalDateTime afterJudgeBeginTime; // 后判开始时间
    private BSatellite satellite;
    private List<BInstructionRule> instructionRules;

    //开始前判
    @Override
    public String startPreJudge(BTelemetryPlan telemetryPlan) throws InterruptedException {

        //表示主线程是否正常
        /* 检查是否已有相同线程 若有则先停止之前线程 */
        if (org.apache.commons.lang3.ObjectUtils.isNotEmpty(satelliteTheradFlagMap2.get(telemetryPlan.getSatelliteId()))
                && satelliteTheradFlagMap2.get(telemetryPlan.getSatelliteId())) {
            //this.interruptSendError(getClientDesc()+ "过境，指令上注进程开启,待发指令条数:" + (this.instructionList.size() + 1));
            while (this.satelliteTheradFlagMap2.get(telemetryPlan.getSatelliteId())) {
                ThreadUtil.sleep(this.pollingTime);
            }
        }
        this.satelliteTheradFlagMap2.put(telemetryPlan.getSatelliteId(), true);
        this.satelliteTheradFlagMap.put(telemetryPlan.getSatelliteId(), false);
        this.satelliteTheradFlagMap4.put(telemetryPlan.getSatelliteId(), false);
        this.satelliteTheradFlagMap3.put(telemetryPlan.getSatelliteId(), false);

        /* 获取当前圈次指令 ,获取需要判读的type*/
        if (telemetryPlan != null) {
            List<RTelemetryPlanInstruction> telemeIns = irTelemetryPlanInstructionService.lambdaQuery()
                    .eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlan.getId()).list();
            LinkedList<RTelemetryPlanInstruction> instructionPlanList = new LinkedList<>();
            if (org.apache.commons.lang3.ObjectUtils.isNotEmpty(telemeIns)) {
                instructionPlanList.addAll(telemeIns);
            }
            /* 获取指令前后判规则 */
            List<BInstructionRule> preJudgeRules = new ArrayList<>();
            // 取公共前判
            List<BInstructionRule> commonPreJudges = instructionRuleService.lambdaQuery()
                    .eq(BInstructionRule::getStageType, 3).eq(BInstructionRule::getSatelliteId, telemetryPlan.getSatelliteId()).list();
            preJudgeRules.addAll(commonPreJudges);

            for (RTelemetryPlanInstruction instruction : instructionPlanList) {
                Integer type = instruction.getType();
                if (type.equals(1)) {
                    // 取私有前判
                    List<BInstructionRule> privatePreJudges = instructionRuleService.lambdaQuery()
                            .eq(BInstructionRule::getStageType, 1).eq(BInstructionRule::getSatelliteId, telemetryPlan.getSatelliteId())
                            .eq(BInstructionRule::getAssociatedInstructionId, instruction.getId()).list();
                    preJudgeRules.addAll(privatePreJudges);
                }

                /* 进行指令前后判 */
                String msg = "数据块上注::指令前判\r\n";
                // 推送前判开始MQ
                // WebSocketMessage msgInfo = new WebSocketMessage(backJudgeRules.getSatelliteId(), "参数" + paramData.getParamId() + ":前判开始");
                // ServiceUtil.serviceUtil.rocketMQTemplate.sendOneWay(RocketMQGlobalConstant.TOPIC_INSTRUCTION_PREJUDGE_DATA_MSG, msgInfo);
                AtomicBoolean isSuccess = new AtomicBoolean(false);
                //获得paramData,并将前后判规则转为对象
                ppx:
                for (BInstructionRule preJudgeRule : preJudgeRules) {
                    Long paramId = preJudgeRule.getParamId();
                    BParamData paramData = paramDataService.lambdaQuery().eq(BParamData::getParamId, paramId).one();
                    /* 判断当前方法是否已被中断 */
                    if (this.satelliteTheradFlagMap.get(telemetryPlan.getSatelliteId())) {
                        this.satelliteTheradFlagMap.put(telemetryPlan.getSatelliteId(), false);
                        log.info("中断!!!!!!!!!!!!!!!!!!!!!!");
                        break;
                    }
                    //判断当前方法是否已被暂停
                    if (this.satelliteTheradFlagMap3.get(telemetryPlan.getSatelliteId())) {
                        this.satelliteTheradFlagMap3.put(telemetryPlan.getSatelliteId(), false);
                        log.info("暂停!!!!!!!!!!!!!!!!!!!!!!");
                       // startBackJudge(telemetryPlan).wait(60000);
                        Thread.sleep(60000,1);
                    }
                    //判断当前方法是否已被暂停
                    if (this.satelliteTheradFlagMap4.get(telemetryPlan.getSatelliteId())) {
                        this.satelliteTheradFlagMap4.put(telemetryPlan.getSatelliteId(), true);
                        log.info("继续!!!!!!!!!!!!!!!!!!!!!!");
                        Thread.currentThread().run();
                    }


                    try {
                        Thread.sleep(2000);
                    } catch (Exception e) {
                    }
                    try {
                        //根据paramId去paramData中取value,根据judgeRule中的判读规则进行判读
                        isSuccess.set(InstructionJudgeRulesUtils.healthCheck(paramData, preJudgeRule));
                    } catch (Exception e) {
                        log.info(e.getMessage());
                    }
                    if (!isSuccess.get()) {
                        resendCount++;
                        if (this.resendCount < 3) {
                            String desc = "前判异常，重新判读！";
                            log.info(msg + desc);
                            continue ppx;  //方便逻辑里面调用 高级代码  很6
                            // this.setInstructionStatus(temp, InstructionStatusEnum.PREJUDGE_ERROR, desc);
                        } else {
                            resendCount = 0;
                            // 连发3次指令上注结果都是异常
                            // 停止指令发送
                            String desc = "前判结果异常，且重判超过3次,停止后判！";
                            log.info(msg + desc);
                            //this.setInstructionStatus(temp, InstructionStatusEnum.PREJUDGE_ERROR, desc);
                            ThreadUtil.sleep(this.pollingTime);
                            //this.interruptSendSuccess(msg);
                            break;
                        }
                    }
                }
                try {
                    if (isSuccess.get()) {
                        log.info("前判通过");
                        //判读正确
                        // 推送前判通过MQ

                    } else {
                        //判读错误
                        log.error("前判错误");
                    }

                } catch (Exception e) {
                }
            }
        }
        this.satelliteTheradFlagMap2.put(telemetryPlan.getSatelliteId(), false);
        return null;
    }

    //后判
    @Override
    public String startBackJudge(BTelemetryPlan telemetryPlan) throws InterruptedException {
        startPreJudge(telemetryPlan);
        //表示主线程是否正常
        /* 检查是否已有相同线程 若有则先停止之前线程 */
        if (org.apache.commons.lang3.ObjectUtils.isNotEmpty(satelliteTheradFlagMap2.get(telemetryPlan.getSatelliteId()))
                && satelliteTheradFlagMap2.get(telemetryPlan.getSatelliteId())) {
            //this.interruptSendError(getClientDesc()+ "过境，指令上注进程开启,待发指令条数:" + (this.instructionList.size() + 1));
            while (this.satelliteTheradFlagMap2.get(telemetryPlan.getSatelliteId())) {
                ThreadUtil.sleep(this.pollingTime);
            }
        }
        this.satelliteTheradFlagMap2.put(telemetryPlan.getSatelliteId(), true);
        this.satelliteTheradFlagMap.put(telemetryPlan.getSatelliteId(), false);

        /* 获取当前圈次指令 ,获取需要判读的type*/
        if (telemetryPlan != null) {
            List<RTelemetryPlanInstruction> telemeIns = irTelemetryPlanInstructionService.lambdaQuery()
                    .eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlan.getId()).list();
            LinkedList<RTelemetryPlanInstruction> instructionPlanList = new LinkedList<>();
            if (org.apache.commons.lang3.ObjectUtils.isNotEmpty(telemeIns)) {
                instructionPlanList.addAll(telemeIns);
            }

            /* 获取指令前后判规则 */
            List<BInstructionRule> preJudgeRules = new ArrayList<>();
            List<BInstructionRule> backJudgeRules = new ArrayList<>();
            // 取公共后判
            List<BInstructionRule> commonBackJudges = instructionRuleService.lambdaQuery()
                    .eq(BInstructionRule::getStageType, 4).eq(BInstructionRule::getSatelliteId, telemetryPlan.getSatelliteId()).list();
            preJudgeRules.addAll(commonBackJudges);
            backJudgeRules.addAll(commonBackJudges);

            for (RTelemetryPlanInstruction instruction : instructionPlanList) {
                Integer type = instruction.getType();
                if (type.equals(2)) {
                    // 取私有后判
                    List<BInstructionRule> privateBackJudges = instructionRuleService.lambdaQuery()
                            .eq(BInstructionRule::getStageType, 2).eq(BInstructionRule::getSatelliteId, telemetryPlan.getSatelliteId())
                            .eq(BInstructionRule::getAssociatedInstructionId, instruction.getId()).list();
                    backJudgeRules.addAll(privateBackJudges);
                }
                /* 进行指令前后判 */
                String msg = "数据块上注::指令前判\r\n";
                // 推送后判开始MQ
                // WebSocketMessage msgInfo = new WebSocketMessage(instructionRule.getSatelliteId(), "参数" + paramData.getParamId() + ":前判开始");
                // ServiceUtil.serviceUtil.rocketMQTemplate.sendOneWay(RocketMQGlobalConstant.TOPIC_INSTRUCTION_PREJUDGE_DATA_MSG, msgInfo);
                AtomicBoolean isSuccess = new AtomicBoolean(false);
                //获得paramData,并将前后判规则转为对象
                ppx:
                for (BInstructionRule preJudgeRule : preJudgeRules) {
                    Long paramId = preJudgeRule.getParamId();
                    BParamData paramData = paramDataService.lambdaQuery().eq(BParamData::getParamId, paramId).one();
                    /* 判断当前方法是否已被中断 */
                    if (this.satelliteTheradFlagMap.get(telemetryPlan.getSatelliteId())) {
                        this.satelliteTheradFlagMap.put(telemetryPlan.getSatelliteId(), false);
                        log.info("中断!!!!!!!!!!!!!!!!!!!!!!");
                        break;
                    }
                    try {
                        Thread.sleep(4000);
                    } catch (Exception e) {
                    }
                    try {
                        //根据paramId去paramData中取value,根据judgeRule中的判读规则进行判读
                        isSuccess.set(InstructionJudgeRulesUtils.healthCheck(paramData, preJudgeRule));
                    } catch (Exception e) {
                        log.info(e.getMessage());
                    }
                    if (!isSuccess.get()) {
                        this.startPreJudge(telemetryPlan);
                        resendCount++;
                        if (this.resendCount < 3) {
                            String desc = "后判异常，重新判读！";
                            log.info(msg + desc);
                            continue ppx;
                            // this.setInstructionStatus(temp, InstructionStatusEnum.PREJUDGE_ERROR, desc);
                        } else {
                            resendCount = 0;
                            // 连发3次指令上注结果都是异常
                            // 停止指令发送
                            String desc = "后判结果异常，且重判超过3次,停止后判！";
                            log.info(msg + desc);
                            //this.setInstructionStatus(temp, InstructionStatusEnum.PREJUDGE_ERROR, desc);
                            ThreadUtil.sleep(this.pollingTime);
                            //this.interruptSendSuccess(msg);
                            break;
                        }
                    }
                }
                try {
                    if (isSuccess.get()) {
                        log.info("判断结束!!!!!!!");
                        //判读正确
                        // 推送前判通过MQ
                    } else {
                        //判读错误
                        log.error("0000000000");
                    }

                    //获取指令内容/////
                    // WebSocketMessage msgInfo1 = new WebSocketMessage(telemetryPlan.getSatelliteId(), "参数" + paramData.getParamId() + ":前判通过");
                    // ServiceUtil.serviceUtil.rocketMQTemplate.sendOneWay(RocketMQGlobalConstant.TOPIC_INSTRUCTION_BACKJUDGE_DATA_MSG, msgInfo1);
                } catch (Exception e) {
                }
            }
        }
        this.satelliteTheradFlagMap2.put(telemetryPlan.getSatelliteId(), false);
        return null;
    }

    @Override
    public void paulse(InstructionDataMessage msgInfo) {
        this.satelliteTheradFlagMap3.put(msgInfo.getSatelliteId(), true);
    }

    @Override
    public void goon(InstructionDataMessage msgInfo) {
        this.satelliteTheradFlagMap4.put(msgInfo.getSatelliteId(), true);
    }


    @Override
    public void stopInstruction(InstructionDataMessage msgInfo) {
        this.satelliteTheradFlagMap.put(msgInfo.getSatelliteId(), true);
    }


    /**
     * 设置指令新状态
     */
    public void setInstructionStatus(RTelemetryPlanInstruction instruction, InstructionStatusEnum statusEnum, String desc) {
        Integer newStatus = statusEnum.getStatus();
        Long instructionId = instruction.getId();
        /* 实时固定遥测包星时  key-satelliteId,value-实遥星时*/
        //#### 需从redis获取
        Map<Long, LocalDateTime> currentSatelliteTime = new HashMap<>();
        if (currentSatelliteTime.get(satellite.getId()) != null) {
            /* 获取指令原始状态 */
            RTelemetryPlanInstruction oldInstruction = irTelemetryPlanInstructionService.getById(instructionId);
            Integer oldStatus = oldInstruction.getStatus() == null ? 0 : oldInstruction.getStatus();
            String oldStatusDesc = oldInstruction.getStatusDesc() == null ? "" : oldInstruction.getStatusDesc();
            if (!newStatus.equals(oldStatus)) {
                /* 插入指令变更日志 */
                STelemetryPlanInstructionLog instructionLog = new STelemetryPlanInstructionLog();
                instructionLog.setOldValue(oldStatus);
                instructionLog.setOldDesc(oldStatusDesc);
                instructionLog.setNewValue(newStatus);
                instructionLog.setNewDesc(desc);
                instructionLog.setSatelliteTime(currentSatelliteTime.get(satellite.getId()));
                instructionLog.setInsertTime(LocalDateTime.now());
                instructionLog.setInstructionId(instructionId);
                instructionLog.setSatelliteId(satellite.getId());
                ServiceUtil.util.instructionLogService.saveIntoPartition(instructionLog);
            }
        }
        /* 变更指令表中当前指令状态 */
        ServiceUtil.util.planInstructionService.lambdaUpdate()
                .eq(RTelemetryPlanInstruction::getId, instructionId)
                .set(RTelemetryPlanInstruction::getStatus, newStatus)
                .set(RTelemetryPlanInstruction::getUpdateTime, LocalDateTime.now())
                .set(RTelemetryPlanInstruction::getStatusDesc, desc).update();
    }


    @Override
    public BInstructionRule getEntityByCache(Long id) {
        String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_BINSTRUCTION_RULE_ID, id);
        Object redisObj = redisService.get(redisKey);
        if (ObjectUtils.isEmpty(redisObj)) {
            BInstructionRule ety = lambdaQuery().eq(BInstructionRule::getId, id).one();
            redisService.set(redisKey, JacksonUtil.toJsonString(ety));
            return ety;
        }
        return JacksonUtil.parseObject(redisObj.toString(), BInstructionRule.class);
    }

}
