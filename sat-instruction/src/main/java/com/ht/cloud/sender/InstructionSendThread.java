package com.ht.cloud.sender;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.toolkit.SerializationUtils;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.RuleTypeConstant;
import com.ht.cloud.exception.InstructionLockException;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.DingTalkMessage;
import com.ht.cloud.model.bo.InstructionDataMessage;
import com.ht.cloud.model.bo.WebSocketMessage;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.*;
import com.ht.cloud.model.vo.InstructionMessageDetailVo;
import com.ht.cloud.model.vo.InstructionMessageHeaderVo;
import com.ht.cloud.model.vo.InstructionParamVo;
import com.ht.cloud.model.vo.InstructionQueuerVo;
import com.ht.cloud.model.vo.ef.AppSendResultVo;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-25
 **/

@Slf4j
public class InstructionSendThread extends Thread {

    private static final String EVAL_CALC_MSG_FORMAT = "待计算表达式：<br/>%s <br/>预期计算结果：%s";

    /**
     * 发送指令到地面站出现异常情况的休眠时间
     */
    private final Long resendToStationSleepMillis = 1000L;

    /**
     * 后判出现异常情况的休眠时间
     */
    private final Long errorSleepMillis = 300L;

    /**
     * 指令发送间隔
     */
    private Long insSendInterval = 500L;

    private String stationName = "地面站";
    /**
     * 数据体
     */
    private InstructionDataMessage instructionData;
    /**
     * 暂停标志
     */
    private volatile Boolean isSuspend = false;
    /**
     * 中止标志
     */
    private volatile Boolean isStop = false;

    /**
     * 当前圈次指令
     */
    private RTelemetryPlanInstruction currInstruction;
    /**
     * 当前圈次指令的所有规则
     */
    private List<BInstructionRule> currInsRuleList = new ArrayList<>();
    /**
     * 当前圈次指令的所有规则
     */
    private InstructionQueuerVo messageHeader = new InstructionQueuerVo();


    private BSatellite satellite;

    /**
     * 盲法指令List
     */
    private List<InstructionMessageHeaderVo> blindMessageList = new LinkedList<>();
    /**
     * 待发送的指令List
     */
    private volatile LinkedList<RTelemetryPlanInstruction> instructionList = new LinkedList<>();
    private Integer errorSize = 0, errorMaxSize = 3, resendCount = 1;
    private volatile Boolean autoStart = false, skipJudge = false, isUploadFlag = false;


    /**
     * 判据类型排序
     */
    private volatile Map<Integer, Integer> stageTypeSortMap = new HashMap<>();

    public InstructionSendThread(InstructionDataMessage data) {
        this.instructionData = data;
        setName(this.instructionData.getSatelliteName());
        log.info("{}#{}指令发送线程已创建！", data.getProviderId(), getName());
    }

    @Override
    public void run() {
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            log.info("开启实时推送》》》》》");
            while (!this.isStop) {
                /*推送实时遥测参数*/
                try {
                    pushIngMessage();
                } catch (Exception e) {
                    log.info(e.getMessage(), e);
                }
            }
            log.info("{}出境，实时推送关闭《《《《《《", satellite.getCnName());
        });

        /*必须含有星时，队列继续运行*/
        if (!isUploadFlag) {
            while (true) {
                LocalDateTime satelliteTime = ServiceUtil.getSatelliteTime(satellite.getId(), this.instructionData.getTelemetryPlanId(), false);
                if (ObjectUtil.isNotEmpty(satelliteTime)) {
                    log.info("{} 当前星时{}，队列继续运行", this.instructionData.getSatelliteName(), satelliteTime);
                    break;
                }
                /* 中止线程 */
                if (this.isStop) {
                    log.info("{}指令发送线程，已结束！", getName());
                    return;
                }
                log.error("{} 当前星时为NULL，等待星时写入..", this.instructionData.getSatelliteName());
                ThreadUtil.safeSleep(100);
            }
            resendCount = Integer.valueOf(ServiceUtil.util.enumerateService.getEntityByCache("SendDataErrorResendCount").getValue());
        }
        while (true) {
            /* 暂停线程 */
            if (!this.isStop && this.isSuspend) {
                continue;
            }
            /* 中止线程 */
            if (this.isStop) {
                log.info("{}指令发送线程，已结束！", getName());
                break;
            }
            /* 执行线程内容 */
            try {
                this.onRunning();
            } catch (Exception e) {
                log.info(e.getMessage(), e);
            }
            if (insSendInterval > 0) {
                /* 指令发送间隔 */
                ThreadUtil.safeSleep(insSendInterval);
            }
        }
    }

    private void initInstructionList() {
        log.info("{} 初始化上注指令列表", getName());
        if (ObjectUtils.isEmpty(instructionData.getTelemetryPlanId())) {
            log.error("{} 上注指令的遥测圈次id 为空！暂停线程继续运行", getName());
            suspendThread(StringUtils.EMPTY);
            return;
        }
        satellite = ServiceUtil.util.satelliteService.getById(instructionData.getSatelliteId());
        errorMaxSize = Integer.valueOf(ServiceUtil.util.enumerateService.getEntityByCache("InsJudgeErrorResendCount").getValue());
        /* 获取当前圈次指令 */
        List<RTelemetryPlanInstruction> insList = ServiceUtil.util.telemetryPlanInstructionService.lambdaQuery()
                .eq(isUploadFlag, RTelemetryPlanInstruction::getInstructionSendType, InsSendTypeEnum.UPLOAD_SEND.getType())
                .eq(!isUploadFlag, RTelemetryPlanInstruction::getTelemetryPlanId, instructionData.getTelemetryPlanId())
                .notIn(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.HANDLE_SUCCESS.getStatus(), InstructionStatusEnum.REMOVE.getStatus(), InstructionStatusEnum.STOP_SEND.getStatus())
                .notIn(RTelemetryPlanInstruction::getInstructionSendType, InsSendTypeEnum.UN_SEND.getType(), InsSendTypeEnum.BLIND_SEND.getType())
                .last(isUploadFlag, "limit 3000 offset 0")
                .orderByAsc(RTelemetryPlanInstruction::getSort).list();

        if (isUploadFlag) {
            log.info("上注指令圈次，初始化公共判读规则");
            String exp = ServiceUtil.util.instructionRuleService.getCommonBeforExp(satellite.getId());
            List<Long> paramIds = RegexUtil.getSnowflakeIds(exp).stream().map(item -> Long.valueOf(item)).collect(Collectors.toList());
            ServiceUtil.util.paramService.lambdaQuery().in(BParam::getId, paramIds).list().stream().forEach(item -> {
                messageHeader.getParamData().add(new InstructionParamVo(item.getParaCode(), item.getParaCode(),
                        item.getId(), paramIds.indexOf(item.getId()) + 1));
            });
        } else {
            log.info("普通圈次，初始化所有指令公共判读规则");
            initCommonInsParam();
        }

        // 首次初始化需要推送
        if (!insList.isEmpty() && ObjectUtils.isEmpty(instructionList)) {
            messageHeader.setMessageList(getInsMsgList(insList));
            /* 初始化指令队列 */
            this.instructionList = new LinkedList<>(insList);
            return;
        }
        if (this.autoStart) {
            suspendThread(getName() + "##上注指令列表为空！暂停线程继续运行");
        }
        return;
    }

    public void initCommonInsParam() {
        ServiceUtil.util.instructionRuleService.getCommonEntityByCache(instructionData.getSatelliteId())
                .forEach(rule -> {
                    if (null != rule.getParamId()) {
                        generateInsParamVo(rule.getParamId(), rule.getStageType(), null);
                    } else {
                        List<Long> paramIdList = RegexUtil.getSnowflakeIds(rule.getRuleDesc()).stream().map(item -> Long.valueOf(item)).collect(Collectors.toList());
                        paramIdList.forEach(item -> {
                            generateInsParamVo(item, rule.getStageType(), null);
                        });
                    }
                });
    }

    /**
     * 开始初始化队列，让线程准备就绪
     */
    public void init(boolean autoStart) {
        /*判据类型排序初始化*/
        try {
            String stageTypeSortInfo = ServiceUtil.util.enumerateService.getEntityByCache("stageTypeSort").getValue();
            stageTypeSortMap = JacksonUtil.parseObject(stageTypeSortInfo, new TypeReference<Map<Integer, Integer>>() {
            });
        } catch (Exception e) {
            stageTypeSortMap.put(InstructionStageTypeEnum.COMMON_BEFOR_JUDGE.getStageType(), 1);
            stageTypeSortMap.put(InstructionStageTypeEnum.COMMON_AFTER_JUDGE.getStageType(), 2);
            stageTypeSortMap.put(InstructionStageTypeEnum.BEFOR_JUDGE.getStageType(), 3);
            stageTypeSortMap.put(InstructionStageTypeEnum.AFTER_JUDGE.getStageType(), 4);
        }

        this.autoStart = autoStart;
        messageHeader.setQueueStatus(!autoStart ? InstructionQueueStatusEnum.UN_START.getStatus() : InstructionQueueStatusEnum.NORMAL.getStatus());

        /**
         * 根据圈次响应类型,设置不同的指令发送间隔,及其响应方式
         */
        DEnumerate invEnumCfg = ServiceUtil.util.enumerateService.getOneByLabel("INS_SEND_INTERVAL");
        if (ObjectUtil.isNotEmpty(invEnumCfg)) {
            Map<String, Long> invEnumMap =
                    JacksonUtil.parseObject(invEnumCfg.getValue(), new TypeReference<Map<String, Long>>() {
                    });
            BTelemetryPlan currentPlan = ServiceUtil.util.telemetryPlanService.getById(instructionData.getTelemetryPlanId());
            isUploadFlag = currentPlan.getUploadFlag();
            insSendInterval = invEnumMap.get(isUploadFlag.toString());
        }
        /* 初始化指令队列 */
        this.initInstructionList();
        pushCurrentQueueMessage();
        log.info("autoStart {} isAutoAck {} ", autoStart, isUploadFlag);
        if (autoStart) {
            super.start();
            log.info("start end");
        }
    }

    public void pushIngMessage() {
        List<InstructionParamVo> paramList = messageHeader.getParamData();
        if (CollectionUtil.isNotEmpty(paramList)) {
            paramList.forEach(param -> {
                generateInsParamVo(param.getParamId(), null, param.getSort());
            });
            pushCurrentQueueMessage();
        }
        ThreadUtil.safeSleep(1000);
    }

    public void autoStart(InstructionDataMessage instructionData) {
        if (!autoStart && State.NEW.equals(this.getState())) {
            this.instructionData = instructionData;
            // 推送信息，告诉前台，可以正常操作
            notifyInstructionTopic(InstructionQueueStatusEnum.NORMAL, "接收到遥测，指令队列开始处理");
            log.info("存在盲发指令...开始启动线程运行...");
            super.start();
        }
    }


    /**
     * 线程暂停
     */
    public void suspendThread(String desc) {
        log.info(" suspendThread :{}}", desc);
        this.isSuspend = true;
        // 推送信息，告诉前台，当前队列已经暂停
        notifyInstructionTopic(InstructionQueueStatusEnum.SUSPEND, desc);
    }

    /**
     * 是否暂停
     *
     * @return
     */
    public boolean isSuspend() {
        return isSuspend;
    }

    /**
     * 是否停止
     *
     * @return
     */
    public boolean isStop() {
        return isStop;
    }

    public Boolean getAutoStart() {
        return autoStart;
    }


    private void skipIns(String desc) {
        if (null != currInstruction) {
            InstructionMessageHeaderVo curMsgVo = getCurrentInsMsgVo();
            String[] logArray = {StringUtil.BEFOR_JUDGE, StringUtil.AFTER_JUDGE, StringUtil.SEND_STATION};
            for (String logType : logArray) {
                List<InstructionMessageDetailVo> logList = curMsgVo.getJudgeLog().get(logType);
                for (InstructionMessageDetailVo msgVo : logList) {
                    if (InsJudgeStatusEnum.WAIT.getStatus().equals(msgVo.getJudgeStatus())) {
                        msgVo.setJudgeStatus(InsJudgeStatusEnum.FAIL.getStatus());
                    }
                }
            }
            messageHeader.getMessageList().get(getMsgHeaderIndex()).setProcessing(false);
            setInstructionStatus(this.currInstruction, InstructionStatusEnum.SKIP_SEND, desc, false);
            instructionList.poll();
            // 推送信息，告诉前台，可以正常操作
            currInstruction = null;
        }
        errorSize = 0;
    }

    /**
     * 线程继续
     */
    public void resumeThread(String desc) {
        notifyInstructionTopic(InstructionQueueStatusEnum.NORMAL, desc);
        this.isSuspend = false;
    }

    /**
     * 线程继续--MQ
     */
    public void resumeThreadForMq(String desc) {
        Object suspendMark = ServiceUtil.util.redisService.hGet(RedisGlobalConstant.HASH_SMC_INSTRUCTION_TELEMETRY_PLAN_SUSPEND, instructionData.getTelemetryPlanId().toString());
        if (ObjectUtils.isEmpty(suspendMark)) {
            notifyInstructionTopic(InstructionQueueStatusEnum.NORMAL, desc);
            this.isSuspend = false;
        } else {
            notifyInstructionTopic(InstructionQueueStatusEnum.SUSPEND, "接收到遥测，未过境#指定队列暂停,需手动继续");
        }
    }

    private void setStop() {
        this.isStop = true;
        ServiceUtil.util.redisService.hDel(RedisGlobalConstant.HASH_SMC_INSTRUCTION_TELEMETRY_PLAN_SUSPEND, instructionData.getTelemetryPlanId().toString());
        STelemetryPlanQueueLog queueLog = new STelemetryPlanQueueLog();
        queueLog.setTelemetryPlanId(instructionData.getTelemetryPlanId());
        queueLog.setInsertTime(LocalDateTime.now());
        String insMsgListStr;
        if (!blindMessageList.isEmpty()) {
            InstructionQueuerVo copyMsgHeader = SerializationUtils.clone(messageHeader);
            copyMsgHeader.setParamData(messageHeader.getParamData());
            copyMsgHeader.getMessageList().addAll(0, blindMessageList);
            copyMsgHeader.getMessageList().sort((InstructionMessageHeaderVo vo1, InstructionMessageHeaderVo vo2) -> {
                        if (null == vo2.getUpdateTime() && null == vo1.getUpdateTime()) {
                            return 0;
                        }
                        if (null == vo1.getUpdateTime()) {
                            return 1;
                        }
                        if (null == vo2.getUpdateTime()) {
                            return -1;
                        }
                        return vo1.getUpdateTime().compareTo(vo2.getUpdateTime());
                    }
            );
            insMsgListStr = JacksonUtil.toJsonString(copyMsgHeader);
        } else {
            insMsgListStr = JacksonUtil.toJsonString(messageHeader);
        }
        queueLog.setQueueLog(insMsgListStr);
        ServiceUtil.util.telemetryPlanQueueLogService.save(queueLog);

        // 更新对应的任务的上注状态
        ServiceUtil.util.telemetryPlanInstructionService.updateSendFlag(instructionData.getTelemetryPlanId());
    }

    /**
     * 线程中止
     */
    public void stopThread(String desc) {
        // 推送信息，告诉前台，当前队列已经中止
        notifyInstructionTopic(InstructionQueueStatusEnum.STOP, desc);
        setStop();
        notifyEf(instructionData.getTelemetryPlanId());
    }

    /**
     * 推送信息，告诉前台，当前队列的状态
     *
     * @param statusEnum 队列状态 {@link InstructionMessageDetailVo}
     * @param statusDesc 状态描述
     */
    private void notifyInstructionTopic(InstructionQueueStatusEnum statusEnum, String statusDesc) {
        log.info("队列出现【{}】{}，等待通过websocket mq 推送至客户端", statusEnum.getDesc(), statusDesc);
        // 推送信息，告诉前台，当前队列的状态
        messageHeader.setQueueStatus(statusEnum.getStatus());
        messageHeader.setQueueStatusDesc(statusDesc);
        pushCurrentQueueMessage();
    }

    /**
     * 线程工作时执行的内容
     */
    private void onRunning() {
        /* 队列里还有指令未发送 */
        if (ObjectUtils.isNotEmpty(instructionList)) {
            /* 获取当前指令 */
            currInstruction = instructionList.element();
            messageHeader.getMessageList().get(getMsgHeaderIndex()).setProcessing(true);
            this.instructionData.setTelemetryPlanInstructionId(currInstruction.getId());
            if (errorSize >= errorMaxSize) {
                /*超过重试次数，直接跳过当前指令*/
                log.info("{} ## {} 超过重试次数，直接跳过当前指令", currInstruction.getId(), currInstruction.getDescription());
                skipIns("超过重试次数，直接跳过当前指令");
                errorSize = 0;
                return;
            }
            InsSendTypeEnum sendTypeEnum = InsSendTypeEnum.getEnum(currInstruction.getInstructionSendType());
            boolean isSuccess = false;
            try {
                switch (sendTypeEnum) {
                    case UPLOAD_SEND:
                        isSuccess = uploadSendIns();
                        break;
                    case MANUAL_SEND:
                        isSuccess = manualSendIns();
                        break;
                    case AUTO:
                    default:
                        isSuccess = autoSendIns();
                        break;
                }
            } catch (InstructionLockException e) {
                log.info(e.getMessage(), e);
                messageHeader.getMessageList().get(getMsgHeaderIndex()).setProcessing(false);
                isSuspend = true;
                return;
            }
            /* 后判校验成功，移除元素并更新状态 */
            if (isSuccess) {
                messageHeader.getMessageList().get(getMsgHeaderIndex()).setProcessing(false);
                setInstructionStatus(InstructionStatusEnum.HANDLE_SUCCESS, "指令上注成功");
                pushCurrentQueueMessage();
                errorSize = 0;
                instructionList.poll();
                currInstruction = null;
                return;
            }
            errorSize++;
            // 通知信息交互，断线重连
            ServiceUtil.util.informationFeignService.reconnectServer(instructionData);
            ThreadUtil.safeSleep(errorSleepMillis);
            log.info("后判含有异常，已端口重连TCP，重新进行前判，当前累计错误次数{}", errorSize);
        } else {
            suspendThread("指令队列为空，暂停");
            log.info("{}已完成当前圈次{},队列暂停！", getName(), instructionData.getTelemetryPlanId());
        }
    }

    private boolean uploadSendIns() throws InstructionLockException {
        pushJudgeMsg(true);
        // 通知 信息交互微服务， 尝试发送指令到地面站
        setInstructionStatus(InstructionStatusEnum.SEND_WAITING, "待发送至" + stationName);
        boolean isSuccess = notifyInformationSendInstruction();
        if (isSuccess) {
            updateResendCount();
            setInstructionStatus(InstructionStatusEnum.SEND_SUCCESS, "发送至" + stationName + "成功");
        } else {
            setInstructionStatus(InstructionStatusEnum.SEND_ERROR, "发送至" + stationName + "失败");
        }
        return true;
    }

    private void updateResendCount() {
        int afterResendCount = currInstruction.getResendCount() + 1;
        boolean updateSuccess = ServiceUtil.util.telemetryPlanInstructionService.lambdaUpdate()
                .eq(RTelemetryPlanInstruction::getId, currInstruction.getId())
                .eq(RTelemetryPlanInstruction::getResendCount, currInstruction.getResendCount())
                .set(RTelemetryPlanInstruction::getResendCount, afterResendCount).update();
        if (updateSuccess) {
            messageHeader.getMessageList().get(getMsgHeaderIndex()).setResendCount(afterResendCount);
            currInstruction.setResendCount(afterResendCount);
        }
    }

    public void skipJudge() {
        this.skipJudge = true;
    }

    private boolean autoSendIns() throws InstructionLockException {
        pushJudgeMsg(false);
        setInstructionStatus(InstructionStatusEnum.PREJUDGE_GOING, "前判中..");
        queryRuleLink(false, InstructionStageTypeEnum.COMMON_BEFOR_JUDGE,
                InstructionStageTypeEnum.BEFOR_JUDGE, null, 200L);
        boolean isSuccess = false;
        // 判断完成，没有异常，更改指令圈次状态，生成指令日志
        setInstructionStatus(InstructionStatusEnum.PREJUDGE_SUCCESS, "前判完成..");
        pushCurrentQueueMessage();
        // 通知 信息交互微服务， 尝试发送指令到地面站
        setInstructionStatus(InstructionStatusEnum.SEND_WAITING, "待发送至" + stationName);
        isSuccess = notifyInformationSendInstruction();
        // 发送至地面站站失败,标记
        if (!isSuccess) {
            setInstructionStatus(InstructionStatusEnum.SEND_ERROR, "发送至" + stationName + "失败");
            pushCurrentQueueMessage();
            return false;
        }
        updateResendCount();
        setInstructionStatus(InstructionStatusEnum.AFTERJUDGE_GOING, "后判中");
        isSuccess = queryRuleLink(true, InstructionStageTypeEnum.COMMON_AFTER_JUDGE,
                InstructionStageTypeEnum.AFTER_JUDGE, "AfterJudgeErrorResendCount", 400L);
        if (!isSuccess) {
            setInstructionStatus(InstructionStatusEnum.AFTERJUDGE_ERROR, "后判失败");
        }
        return isSuccess;
    }

    private boolean manualSendIns() throws InstructionLockException {
        pushJudgeMsg(true);
        // 通知 信息交互微服务， 尝试发送指令到地面站
        setInstructionStatus(InstructionStatusEnum.SEND_WAITING, "待发送至" + stationName);
        boolean isSuccess = notifyInformationSendInstruction();
        if (isSuccess) {
            updateResendCount();
            setInstructionStatus(InstructionStatusEnum.SEND_SUCCESS, "发送至" + stationName + "成功");
        } else {
            setInstructionStatus(InstructionStatusEnum.SEND_ERROR, "发送至" + stationName + "失败");
        }
        return isSuccess;
    }

    private void pushJudgeMsg(boolean onlyStation) {
        currInsRuleList.clear();
        Map<String, List<InstructionMessageDetailVo>> insJudeLogMap = new HashMap<>(); // 批量放入redis的历史数据
        if (!onlyStation) {
            insJudeLogMap.put(StringUtil.BEFOR_JUDGE, judgeMsgDetail(InstructionStageTypeEnum.COMMON_BEFOR_JUDGE, InstructionStageTypeEnum.BEFOR_JUDGE));
            insJudeLogMap.put(StringUtil.AFTER_JUDGE, judgeMsgDetail(InstructionStageTypeEnum.COMMON_AFTER_JUDGE, InstructionStageTypeEnum.AFTER_JUDGE));
        } else {
            insJudeLogMap.put(StringUtil.BEFOR_JUDGE, new ArrayList<>());
            insJudeLogMap.put(StringUtil.AFTER_JUDGE, new ArrayList<>());
        }
        List<InstructionMessageDetailVo> msgList = new ArrayList<>();
        msgList.add(new InstructionMessageDetailVo(currInstruction.getId(), "指令发往" + stationName, InsJudgeStatusEnum.WAIT.getStatus()));
        insJudeLogMap.put(StringUtil.SEND_STATION, msgList);
        getCurrentInsMsgVo().setJudgeLog(insJudeLogMap);
        pushCurrentQueueMessage();
    }

    private void generateInsParamVo(Long paramId, Integer stageType, Integer sort) {
        if (null == sort) {
            sort = stageTypeSortMap.get(stageType);
        }
        BParamData paramData = null;
        try {
            paramData = ServiceUtil.util.instructionValidateService.getNewParamData(paramId);
        } catch (Exception e) {
            paramData = new BParamData();
            log.error(e.getMessage());
        }
        BParam bParam = ServiceUtil.util.instructionValidateService.getParamByCache(paramId);
        if (null == bParam) {
            log.error("pushCurrentQueueMessage ## 查找param失败，id为{}", paramId);
            return;
        }
        // 实时遥测速览实体生成
        InstructionParamVo paramVo = new InstructionParamVo(bParam.getParaCode(), bParam.getParaName(), bParam.getId(), sort);
        BeanUtils.copyProperties(paramData, paramVo, "paraName", "paraCode", "paramId");
        messageHeader.getParamData().remove(paramVo);
        messageHeader.getParamData().add(paramVo);
    }

    public void pushCurrentQueueMessage() {
        currInsRuleList.forEach(rule -> {
            if (null != rule.getParamId()) {
                generateInsParamVo(rule.getParamId(), rule.getStageType(), null);
            } else if (CollectionUtil.isNotEmpty(rule.getParamIdList())) {
                rule.getParamIdList().forEach(item -> {
                    generateInsParamVo(item, rule.getStageType(), null);
                });
            }
        });
        String insMsgListStr;
        InstructionQueuerVo copyMsgHeader = SerializationUtils.clone(messageHeader);
        for (int index = 0; index < copyMsgHeader.getMessageList().size(); index++) {
            copyMsgHeader.getMessageList().get(index).setSort(index);
        }
        if (!blindMessageList.isEmpty()) {
            copyMsgHeader.getMessageList().addAll(0, blindMessageList);
        }
        copyMsgHeader.getMessageList().sort((InstructionMessageHeaderVo vo1, InstructionMessageHeaderVo vo2) -> {
            if (null == vo2.getUpdateTime() && null == vo1.getUpdateTime()) {
                return vo1.getSort().compareTo(vo2.getSort());
            }
            if (null == vo1.getUpdateTime()) {
                return 1;
            }
            if (null == vo2.getUpdateTime()) {
                return -1;
            }
            return vo1.getUpdateTime().compareTo(vo2.getUpdateTime());
        });

        copyMsgHeader.getParamData().sort(Comparator.comparing(InstructionParamVo::getSort));

        int totalMsgSize = copyMsgHeader.getMessageList().size(),
                maxListSize = 100,
                curProcPos = -1,
                maxStartSize = 50,
                maxEndSize = maxListSize - maxStartSize;
        // 队列长度超过200，进行截取，避免数据量过大
        boolean hasProc = false;
        if (isUploadFlag && totalMsgSize > maxListSize) {
            for (InstructionMessageHeaderVo item : copyMsgHeader.getMessageList()) {
                if (CollectionUtil.isNotEmpty(item.getJudgeLog()) && ObjectUtils.isNotEmpty(item.getJudgeLog().get(StringUtil.SEND_STATION))) {
                    curProcPos++;
                } else {
                    hasProc = true;
                    break;
                }
            }
            curProcPos = hasProc ? curProcPos : 0;
            // 当前处理点之后的数量
            int endCheckIdex = curProcPos + maxEndSize,
                    endIndex = endCheckIdex > totalMsgSize ? totalMsgSize - 1 : endCheckIdex < maxListSize ? maxListSize - 1 : endCheckIdex,
                    startIndex = curProcPos < maxStartSize ? 0 : (curProcPos - maxStartSize - (endCheckIdex - endIndex));
            copyMsgHeader.setMessageList(copyMsgHeader.getMessageList().subList(startIndex, endIndex == totalMsgSize ? totalMsgSize : endIndex + 1));
        }
        insMsgListStr = JacksonUtil.toJsonString(copyMsgHeader);
        // 推送当前队列信息
        WebSocketMessage webSocketMsg = new WebSocketMessage(WebSocketPushEnum.INSTRUCTION, instructionData.getTelemetryPlanId().toString(), insMsgListStr);
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, webSocketMsg);
        // log.info("pushCurrentQueueMessage #{} 已推送至MQ",instructionData.getTelemetryPlanId());
    }

    private InstructionMessageHeaderVo getCurrentInsMsgVo() {
        return messageHeader.getMessageList().get(getMsgHeaderIndex());
    }

    private List<InstructionMessageDetailVo> judgeMsgDetail(InstructionStageTypeEnum common, InstructionStageTypeEnum other) {
        List<InstructionMessageDetailVo> msgList = new ArrayList<>();
        List<BInstructionRule> rules = getInstructionRule(common, other);
        judgeMsgDetail(common, msgList, rules);
        return msgList;
    }

    private void judgeMsgDetail(InstructionStageTypeEnum common, List<InstructionMessageDetailVo> msgList, List<BInstructionRule> rules) {
        rules.forEach(rule -> {
            currInsRuleList.add(rule);
            if (rule.getParamId() == null) {
                InstructionMessageDetailVo msg = new InstructionMessageDetailVo();
                msg.setId(rule.getId());
                String ruleDesc = rule.getRuleDesc();
                StringBuffer calcDesc = new StringBuffer();
                List<Long> paramIdList = new ArrayList<>();
                String[] paramIdArr = RegexUtil.getNumAndLetter(ruleDesc);
                // 表达式ID及运算符替换
                for (int parIndex = 0; parIndex < paramIdArr.length; parIndex++) {
                    String parId = paramIdArr[parIndex];
                    // 双数为ID
                    if (parIndex % 2 == 0) {
                        Long paramId = Long.valueOf(parId);
                        if (!paramIdList.contains(paramId)) {
                            paramIdList.add(paramId);
                        }
                        BParam param = ServiceUtil.util.instructionValidateService.getParamByCache(paramId);
                        if (null != param) {
                            int idIndex = ruleDesc.indexOf(parId) + parId.length();
                            String apendIdStr = ruleDesc.substring(0, idIndex), parVal = paramIdArr[parIndex + 1];
                            // ID字符串
                            calcDesc.append(apendIdStr.replaceFirst(parId, param.getParaName()));
                            // 截取ID之后的字符串
                            ruleDesc = ruleDesc.substring(idIndex);
                            int valIndex = ruleDesc.indexOf(parVal) + parVal.length();
                            // value 之前的字符串
                            String apendValStr = ruleDesc.substring(0, valIndex);
//                            apendValStr = StringUtil.getExpressionDesc(apendValStr);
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

                }
                rule.setParamIdList(paramIdList);
                if (StringUtils.isNotEmpty(ruleDesc)) {
                    calcDesc.append(ruleDesc);
                }
                String showMsg = calcDesc.toString();
                RelationalOperatorsEnum[] replaceEnum = {RelationalOperatorsEnum.AND, RelationalOperatorsEnum.OR};
                for (RelationalOperatorsEnum rEnum : replaceEnum) {
                    showMsg = showMsg.replaceAll(rEnum.getReplaceExp(), "<br/>".concat(rEnum.getDesc()));
                }
                msg.setDescription(String.format(EVAL_CALC_MSG_FORMAT, showMsg, rule.getExpectResult()));
                msg.setJudgeStatus(InsJudgeStatusEnum.WAIT.getStatus());
                msgList.add(msg);
            } else {
                BParam bParam = ServiceUtil.util.instructionValidateService.getParamByCache(rule.getParamId());
                if (null == bParam) {
                    log.error("{} ## 查找param失败，id为{}", common.getDescription(), rule.getParamId());
                    return;
                }
                InstructionMessageDetailVo msg = new InstructionMessageDetailVo();
                msg.setId(bParam.getId());
                msg.setDescription(bParam.getParaCode() + StringUtils.SPACE + bParam.getParaName());
                msg.setJudgeStatus(InsJudgeStatusEnum.WAIT.getStatus());
                msgList.add(msg);
            }
            if (CollectionUtil.isNotEmpty(rule.getAssInsList())) {
                judgeMsgDetail(common, msgList, rule.getAssInsList());
            }
        });
    }

    /**
     * 通知信息交互微服务，发送指令
     *
     * @return
     * @throws InstructionLockException
     */
    private boolean notifyInformationSendInstruction() throws InstructionLockException {
        /*map 清空和缓存
        this.beforeDataCacheMap.clear();
        this.pushBeforeDataToMap(currInsRuleList);*/

        InstructionDataMessage sendData = new InstructionDataMessage();
        BeanUtils.copyProperties(currInstruction, sendData);
        String contentBlock = ServiceUtil.util.instructionService.generateInstruction(instructionData.getSatelliteId(), currInstruction.getContent(), currInstruction.getInstructionType().getType());
        sendData.setRawContent(contentBlock);
        sendData.setSatelliteId(instructionData.getSatelliteId());
        sendData.setProviderId(instructionData.getProviderId());
        sendData.setTelemetryPlanInstructionId(instructionData.getTelemetryPlanInstructionId());
        sendData.setTelemetryPlanId(instructionData.getTelemetryPlanId());
        sendData.setIsUploadFlag(isUploadFlag);
        // 获取对地面站发送信息失败的重发次数
        // 目标地址
        String statcionKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION, instructionData.getSatelliteId());
        Object obj = ServiceUtil.util.redisService.get(statcionKey.concat("send"));
        stationName = "地面站";
        if (null != obj) {
            BStation curStation = ServiceUtil.util.stationService.lambdaQuery().eq(BStation::getBitMark, String.valueOf(obj)).one();
            if (null != curStation) {
                stationName = "【" + curStation.getName() + "】";
                sendData.setProviderId(curStation.getProviderId());
            }
        }

        for (int index = 0; index < resendCount; index++) {
            if (isStop || isSuspend) {
                String excStr = "队列暂停当前指令的判读 msgType = sendToStation || isStop= %s || isSuspend = %s";
                throw new InstructionLockException(String.format(excStr, isStop, isSuspend));
            }
            try {
                log.info("开始调用信息交互微服务>>>{}", JacksonUtil.toJsonString(sendData));
                CommonResponse<Object> ret = ServiceUtil.util.informationFeignService.sendInstruction(sendData);
                log.info("返回结果为::: {}", JacksonUtil.toJsonString(ret));
                /*成功，更改指令圈次状态，生成指令日志*/
                if (ret.isStatus()) {
                    setInstructionStatus(InstructionStatusEnum.SEND_SUCCESS, "发送至" + stationName + "成功");
                    pushInstructionData(InsJudgeStatusEnum.SUCCESS, "指令发往" + stationName);
                    try {
                        currInstruction.setContentBlock(contentBlock);
                        notifyHy(currInstruction, satellite);
                    } catch (Exception e) {
                        log.error(e.getMessage(), e);
                    }
                    return true;
                }
                if (skipJudge) {
                    log.info("发送至{}地面站失败,直接跳过", stationName);
                    setInstructionStatus(InstructionStatusEnum.SEND_ERROR, "发送至" + stationName + "失败");
                    pushInstructionData(InsJudgeStatusEnum.FAIL, "指令发往" + stationName);
                }
                pushInstructionData(InsJudgeStatusEnum.WAIT, "指令发往" + stationName);
            } catch (Exception e) {
                log.error(e.getMessage(), e);
            }
            // 失败等待在发送
            ThreadUtil.safeSleep(resendToStationSleepMillis);
        }
        pushInstructionData(InsJudgeStatusEnum.FAIL, "指令发往" + stationName);
        DingTalkMessage dingMsg = new DingTalkMessage(instructionData.getSatelliteId(), "指令发往" + stationName + "异常",
                "圈次【" + currInstruction.getId() + "】,指令发往" + stationName + "出现异常，详情请查看日志", DingTalkLogEnum.SEND_TO_STATION.getValue());
        dingMsg.setLevel(1);
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(dingMsg.getSatelliteId())), dingMsg);
        suspendThread(dingMsg.getContent());
        return false;
    }

    /**
     * @param isAfterJudge   是否为后判
     * @param common         公共判断类型【公共前判，公共后判】
     * @param other          其他判断类型【私有前判，私有后判】
     * @param resendCountKey 重试判断次数的缓存KEY
     * @param sleepMillis    每次重试的时间间隔
     * @return 校验当前指令是否符合规则
     * @throws InstructionLockException
     */
    private boolean queryRuleLink(boolean isAfterJudge, InstructionStageTypeEnum common,
                                  InstructionStageTypeEnum other, String resendCountKey, Long sleepMillis) throws InstructionLockException {
        String msgType = getMsgType(isAfterJudge);
        log.info("{}=>> {} 指令 {}....", currInstruction.getDescription(), msgType, currInstruction.getId());
        /* 指令规则获取 */
        LinkedList<BInstructionRule> ruleList = getInstructionRule(common, other);
        TimeInterval timer = DateUtil.timer();
        boolean isSuccess = this.validateRuleList(isAfterJudge, resendCountKey, sleepMillis, ruleList);
        log.info("type#{},圈次指令ID#{} 耗时# {} ms", msgType, currInstruction.getId(), timer.interval());
        return isSuccess;
    }

    private String getMsgType(boolean isAfterJudge) {
        return isAfterJudge ? StringUtil.AFTER_JUDGE : StringUtil.BEFOR_JUDGE;
    }


    /**
     * @param isAfterJudge   是否为后判
     * @param resendCountKey 重试判断次数的缓存KEY
     * @param sleepMillis    每次重试的时间间隔
     * @param rulesList      待校验规则List
     * @return
     * @throws InstructionLockException
     */
    private Boolean validateRuleList(boolean isAfterJudge, String resendCountKey, Long sleepMillis, LinkedList<BInstructionRule> rulesList) throws InstructionLockException {
        /* 指令规则获取 */
        if (CollectionUtil.isEmpty(rulesList)) {
            return true;
        }
        String msgType = getMsgType(isAfterJudge);
        // 如果有判端次数限制，则获取
        int resendCount = 999999;
        if (StringUtils.isNotBlank(resendCountKey)) {
            // 获取判断失败 重试次数
            resendCount = Integer.parseInt(ServiceUtil.util.enumerateService.getEntityByCache(resendCountKey).getValue());
        }
        // 尝试次数
        int tryResendCount = 0;
        // 缓存dataMap
        Map<Long, BParamData> dataMap = new HashMap<>();
        startValidate:
        for (; ; ) {
            Iterator<BInstructionRule> iterator = rulesList.iterator();
            while (iterator.hasNext()) {
                BInstructionRule rule = iterator.next();
                if (isStop || isSuspend) {
                    String excStr = "队列状态异常,暂停当前指令的判读 msgType = %s || isStop= %s || isSuspend = %s";
                    throw new InstructionLockException(String.format(excStr, msgType, isStop, isSuspend));
                }
                BParamData paramData = null;
                BParam bParam = null;
                // 表达式计算类型，不需要data 和 param
                if (RuleTypeConstant.EXPRESSION_CALC != rule.getRuleType()) {
                    // 查询出Param判读是否取上一圈次作为历史值
                    bParam = ServiceUtil.util.instructionValidateService.getParamByCache(rule.getParamId());
                    if (null == bParam) {
                        return false;
                    }
                    /* 没有缓存data就去数据库取最新的 */
                    if (null == dataMap.get(bParam.getId())) {
                        try {
                            paramData = ServiceUtil.util.instructionValidateService.getHistoryParamData(currInstruction.getTelemetryPlanId(), bParam);
                        } catch (Exception e) {
                            log.error(e.getMessage(), e);
                            continue;
                        }
                    } else {
                        paramData = dataMap.get(bParam.getId());
                    }
                }
                // 确保前判拿最新的值
                if (!isAfterJudge && null != paramData && !paramData.getTaskId().equals(instructionData.getTelemetryPlanId())) {
                    continue;
                }
                /* 校验数据 */
                boolean isSuccess = validateInstructionRule(paramData, bParam, rule, msgType);
                /* 如果校验成功，移除缓存data */
                if (isSuccess) {
                    if (null != bParam) {
                        dataMap.remove(bParam.getId());
                    }
                    /*关联规则校验*/
                    isSuccess = validateRuleList(isAfterJudge, resendCountKey, sleepMillis, rule.getAssInsList());
                    if (isSuccess) {
                        iterator.remove();
                    }
                } else if (skipJudge) {
                    skipJudge = false;
                    log.info("校验参数 #{} 失败,直接跳过", paramData.getParamId());
                    if (null != bParam) {
                        dataMap.remove(bParam.getId());
                    }
                    iterator.remove();
                } else {
                   /*
                    * 4判断随时间无变化
                      5判断随时间递减
                      6判断随时间递增
                      8模加  以上判读类型，如果判断失败，保留上一帧的数据
                    */
                    boolean needSavePreData = rule.getRuleType().equals(RuleTypeConstant.NO_CHANGE_OVER_TIME)
                            || rule.getRuleType().equals(RuleTypeConstant.DECREASE_WITH_TIME)
                            || rule.getRuleType().equals(RuleTypeConstant.INCREASE_WITH_TIME)
                            || rule.getRuleType().equals(RuleTypeConstant.MODULAR_ADDITION);
                    if (isAfterJudge && needSavePreData) {
                        dataMap.put(bParam.getId(), paramData);
                    }
                }
            }
            if (CollectionUtil.isNotEmpty(rulesList)) {
                ThreadUtil.safeSleep(sleepMillis);
                getCurrentInsMsgVo().setUpdateTime(LocalDateTime.now());
                pushCurrentQueueMessage();
                tryResendCount++;
                if (tryResendCount > resendCount) {
                    return false;
                }
                continue startValidate;
            } else {
                return true;
            }
        }
    }

    private boolean validateInstructionRule(BParamData paramData, BParam bParam, BInstructionRule rule, String msgType) {
        /* 校验并获取规则描述 */
        String ruleDesc = null;
        try {
            ruleDesc = ServiceUtil.util.instructionValidateService.validateParamInfo(paramData, rule);
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            return false;
        }
        boolean isSuccess = StringUtil.isNotEmpty(ruleDesc);
        Long paramId = null;
        if (null != bParam) {
            // 如果失败直接跳出循环
            String parseDesc = bParam.getParaName();
            log.info("{}## ParamId【{}】 {}【{}】,校验结果：{} ", msgType, rule.getParamId(), bParam.getParaCode(),
                    bParam.getParaName(), isSuccess);
            if (isSuccess) {
                parseDesc = StringUtil.parseProcDesc(bParam.getParaName(), bParam.getProcDesc(), ruleDesc);
            }
            ruleDesc = bParam.getParaCode().concat(StringUtils.SPACE).concat(parseDesc);
            paramId = bParam.getId();
        } else {
            // 表达式类型，不需要修改描述
            ruleDesc = null;
        }
        // 描述解析处理
        InsJudgeStatusEnum sendStatus = isSuccess ? InsJudgeStatusEnum.SUCCESS : InsJudgeStatusEnum.FAIL;
        pushInstructionData(msgType, sendStatus, ruleDesc, paramId, rule.getId());
        return isSuccess;
    }


    /**
     * 设置判据状态，并推送至前台
     *
     * @param msgType     消息类型
     * @param judgeStatus 判据状态枚举
     * @param parseDesc   源码值描述
     * @param paramId     参数ID
     * @param paramId     参数ID
     */
    private void pushInstructionData(String msgType, InsJudgeStatusEnum judgeStatus, String parseDesc, Long paramId, Long ruleId) {
        InstructionMessageHeaderVo curInsMsg = getCurrentInsMsgVo();
        currInstruction.setUpdateTime(LocalDateTime.now());
        InstructionMessageDetailVo curMsgVo = getJudgeMsgVo(curInsMsg.getJudgeLog().get(msgType), paramId, ruleId);
        curMsgVo.setJudgeStatus(judgeStatus.getStatus());
        if (StringUtils.isNotEmpty(parseDesc)) {
            curMsgVo.setDescription(parseDesc);
        }
//        pushCurrentQueueMessage();
    }

    private InstructionMessageDetailVo getJudgeMsgVo(List<InstructionMessageDetailVo> judgeMsgList, Long paramId, Long ruleId) {
        for (InstructionMessageDetailVo msgVo : judgeMsgList) {
            if (msgVo.getId().equals(paramId)
                    || msgVo.getId().equals(ruleId)) {
                return msgVo;
            }
        }
        return null;
    }

    private void pushInstructionData(InsJudgeStatusEnum judgeStatus, String parseDesc) {
        InstructionMessageHeaderVo curInsMsg = getCurrentInsMsgVo();
        currInstruction.setUpdateTime(LocalDateTime.now());
        curInsMsg.setUpdateTime(LocalDateTime.now());
        InstructionMessageDetailVo curMsgVo = curInsMsg.getJudgeLog().get(StringUtil.SEND_STATION).get(0);
        curMsgVo.setJudgeStatus(judgeStatus.getStatus());
        curMsgVo.setDescription(parseDesc);
//        pushCurrentQueueMessage();
    }

    private void pushBlindInstructionData(RTelemetryPlanInstruction currInstruction, String lockKey, InstructionMessageHeaderVo insMsg, InsJudgeStatusEnum judgeStatus) {
        currInstruction.setUpdateTime(LocalDateTime.now());
        InstructionMessageDetailVo curMsgVo = insMsg.getJudgeLog().get(StringUtil.SEND_STATION).get(0);
        curMsgVo.setJudgeStatus(judgeStatus.getStatus());
        curMsgVo.setDescription("发送至" + stationName);
        insMsg.setUpdateTime(currInstruction.getUpdateTime());
        insMsg.setSendStatus(currInstruction.getSendStatus());
        pushCurrentQueueMessage();
        ServiceUtil.util.redisService.del(lockKey);
        currInstruction = null;
    }

    /**
     * @param common 公共判断类型【公共前判，公共后判】
     * @param other  其他判断类型【私有前判，私有后判】
     * @return 指令校验规则列表
     */
    private LinkedList<BInstructionRule> getInstructionRule(InstructionStageTypeEnum common, InstructionStageTypeEnum other) {
        /* 指令规则 */
        LinkedList<BInstructionRule> rules = new LinkedList<>();
        /* 公共前后判规则获取 */
        List<BInstructionRule> commonAfterRules =
                ServiceUtil.util.instructionRuleService.getEntityByCache(common, instructionData.getSatelliteId(), null, currInstruction.getInstructionType().getType());
        ruleDataArrange(rules, commonAfterRules);
        /* 若为直接/间接指令，需要去找指令对应的指令判断规则 */
        if (InstructionTypeEnum.DIRECT_INSTRUCTION.getType().equals(currInstruction.getInstructionType())
                || InstructionTypeEnum.INDIRECT_INSTRUCTION.getType().equals(currInstruction.getInstructionType())) {
            List<BInstructionRule> beforRules = ServiceUtil.util.instructionRuleService.getEntityByCache(other,
                    instructionData.getSatelliteId(), currInstruction.getInstructionId(), currInstruction.getInstructionType().getType());
            ruleDataArrange(rules, beforRules);
        }
        return rules;
    }

    /**
     * 关联规则ID排序和节点移除
     *
     * @param addRuleList   待加入的List对象
     * @param queyrRuleList 从数据库查询出来的List
     */
    private void ruleDataArrange(List<BInstructionRule> addRuleList, List<BInstructionRule> queyrRuleList) {
        if (CollectionUtil.isNotEmpty(queyrRuleList)) {
            addRuleList.addAll(queyrRuleList);
            /*开始关联规则ID排序和节点移除*/
            for (BInstructionRule dbRule : queyrRuleList) {
                if (StringUtils.isNotEmpty(dbRule.getAssociatedRuleId())) {
                    Set<Long> assIdSet = Stream.of(dbRule.getAssociatedRuleId().split(",")).map(Long::valueOf).collect(Collectors.toSet());
                    List<BInstructionRule> assInsList = queyrRuleList.stream().sorted(Comparator.comparing(BInstructionRule::getSort)).filter(e -> assIdSet.contains(e.getId())).collect(Collectors.toList());
                    dbRule.setAssInsList(new LinkedList<>(assInsList));
                    assInsList.forEach(item -> {
                        addRuleList.remove(item);
                    });
                }
            }
        }
    }


    private void setInstructionStatus(InstructionStatusEnum statusEnum, String desc) {
        setInstructionStatus(this.currInstruction, statusEnum, desc, true);
    }

    private void setInstructionStatus(RTelemetryPlanInstruction currInstruction, InstructionStatusEnum statusEnum, String desc) {
        setInstructionStatus(currInstruction, statusEnum, desc, true);
    }

    /**
     * 更新圈次状态，插入指令变更日志
     *
     * @param currInstruction 圈次指令
     * @param statusEnum      状态枚举
     * @param desc            描述
     */
    private void setInstructionStatus(RTelemetryPlanInstruction currInstruction, InstructionStatusEnum statusEnum, String desc, Boolean updateTime) {
        Integer newStatus = statusEnum.getStatus();
        Long instructionId = currInstruction.getId();
        LocalDateTime currentSatelliteTime = ServiceUtil.getSatelliteTime(satellite.getId(), currInstruction.getTelemetryPlanId(), false);
        if (null != currentSatelliteTime) {
            /* 获取指令原始状态 */
            RTelemetryPlanInstruction oldInstruction =
                    ServiceUtil.util.telemetryPlanInstructionService.getById(instructionId);
            Integer oldStatus =
                    ObjectUtils.isEmpty(oldInstruction.getSendStatus()) ? 0 : oldInstruction.getSendStatus();
            String oldStatusDesc =
                    ObjectUtils.isEmpty(oldInstruction.getSendDesc()) ? StringUtil.EMPTY : oldInstruction.getSendDesc();
            if (!newStatus.equals(oldStatus)) {
                /* 插入指令变更日志 */
                STelemetryPlanInstructionLog instructionLog = new STelemetryPlanInstructionLog();
                instructionLog.setOldValue(oldStatus);
                instructionLog.setOldDesc(oldStatusDesc);
                instructionLog.setNewValue(newStatus);
                instructionLog.setNewDesc(desc);
                try {
                    instructionLog.setSatelliteTime(currentSatelliteTime);
                } catch (Exception e) {
                    log.error(e.getMessage(), e);
                    instructionLog.setInsertTime(LocalDateTime.now());
                }
                instructionLog.setInsertTime(LocalDateTime.now());
                instructionLog.setInstructionId(instructionId);
                instructionLog.setSatelliteId(instructionData.getSatelliteId());
                ServiceUtil.util.instructionLogService.save(instructionLog);
            }
        }
        LocalDateTime now = LocalDateTime.now();
        if (updateTime) {
            currInstruction.setUpdateTime(now);
        }
        currInstruction.setSendStatus(newStatus);

        if (!messageHeader.getMessageList().isEmpty()
                && !InsSendTypeEnum.BLIND_SEND.getType().equals(currInstruction.getInstructionSendType())) {
            InstructionMessageHeaderVo curInsMsg = getCurrentInsMsgVo();
            curInsMsg.setUpdateTime(currInstruction.getUpdateTime());
            curInsMsg.setSendStatus(currInstruction.getSendStatus());
        }
        /* 变更指令表中当前指令状态 */
        ServiceUtil.util.telemetryPlanInstructionService.lambdaUpdate()
                .eq(RTelemetryPlanInstruction::getId, instructionId)
                .set(RTelemetryPlanInstruction::getSendStatus, newStatus)
                .set(RTelemetryPlanInstruction::getUpdateTime, now)
                .set(RTelemetryPlanInstruction::getSendDesc, desc).update();
    }

    /**
     * 移除队列中的指令
     *
     * @param instruction 指令
     * @return
     */
    public void removeInstruction(RTelemetryPlanInstruction instruction) {
        int curInsIndex = instructionList.indexOf(instruction);
        /*计算指令信息的下标*/
        int curInsMsgIndex = 0;
        for (int index = 0; index < messageHeader.getMessageList().size(); index++) {
            InstructionMessageHeaderVo item = messageHeader.getMessageList().get(index);
            if (item.getId().equals(instruction.getId())) {
                curInsMsgIndex = index;
                break;
            }
        }
        /*移除指令信息*/
        messageHeader.getMessageList().remove(curInsMsgIndex);
        /*从队列中移除指令*/
        instructionList.remove(curInsIndex);
        pushCurrentQueueMessage();
    }

    /**
     * @param insertType 1队列当前位置 2队列尾部
     * @return 返回对应的元素
     */
    public RTelemetryPlanInstruction getNodeInstruction(InsInsertTypeEnum insertType) {
        if (instructionList.isEmpty()) {
            return null;
        }
        switch (insertType) {
            case FIRST_NODE:
                return instructionList.peekFirst();
            case LAST_NODE:
                return instructionList.peekLast();
            default:
                return null;
        }
    }

    /**
     * 在待发送指令队列末尾添加新指令
     */
    public void addInstructionToLast(List<RTelemetryPlanInstruction> data) {
        if (!this.instructionList.isEmpty()) {
            currInstruction = this.instructionList.element();
        }
        messageHeader.getMessageList().addAll(getInsMsgList(data));
        this.instructionList.addAll(data);
        pushCurrentQueueMessage();
    }

    /**
     * 根据指令列表生成对应的指令消息列表
     *
     * @param data 指令列表
     * @return
     */
    private String DESC_FMT = "[%s] ";

    private LinkedList<InstructionMessageHeaderVo> getInsMsgList(List<RTelemetryPlanInstruction> data) {
        LinkedList<InstructionMessageHeaderVo> addInsMsgList = new LinkedList<>();
        data.forEach(ins -> {
            addInsMsgList.add(getInsMsg(ins));
        });
        return addInsMsgList;
    }

    private InstructionMessageHeaderVo getInsMsg(RTelemetryPlanInstruction ins) {
        String desc = "Block";
        if (StrUtil.isNotEmpty(ins.getInsCodeType())) {
            desc = ins.getInsCodeType();
        } else if (ObjectUtils.isNotEmpty(ins.getInstructionId())) {
            Object valObj = ServiceUtil.util.redisService.hGet(RedisGlobalConstant.HASH_SMC_INSTRUCTION_INSTRUCTIONID_BINSTRUCTION, ins.getInstructionId().toString());
            if (ObjectUtils.isNotEmpty(valObj)) {
                BInstruction dbIns = JacksonUtil.parseObject(valObj.toString(), BInstruction.class);
                if (ObjectUtils.isNotEmpty(dbIns)) {
                    desc = dbIns.getCode();
                }
            }
        }
        InstructionMessageHeaderVo insMsg = new InstructionMessageHeaderVo(ins.getId(), String.format(DESC_FMT, desc).concat(ins.getDescription()), ins.getSendStatus());
        insMsg.setInstructionSendType(ins.getInstructionSendType());
        insMsg.setResendCount(ins.getResendCount());
        insMsg.setSort(ins.getSort());
        return insMsg;
    }

    /**
     * 在待发送指令队列最前端添加新指令
     */
    public void addInstructionToFirst(List<RTelemetryPlanInstruction> data) {
        // 计算出当前的节点位置
        int curInsIndex = getMsgHeaderIndex() + 1;
        messageHeader.getMessageList().addAll(curInsIndex, getInsMsgList(data));
        this.instructionList.addAll(null == currInstruction ? 0 : 1, data);
        pushCurrentQueueMessage();
    }

    private int geBlindIndex(RTelemetryPlanInstruction currIns) {
        int curInsIndex = -1;
        for (int index = 0; index < blindMessageList.size(); index++) {
            InstructionMessageHeaderVo item = blindMessageList.get(index);
            if (null != currIns && item.getId().equals(currIns.getId())) {
                curInsIndex = index;
                break;
            }
        }
        return curInsIndex;
    }

    private int getMsgHeaderIndex() {
        RTelemetryPlanInstruction checkCurIns = getNodeInstruction(InsInsertTypeEnum.FIRST_NODE);
        if (checkCurIns == null && CollectionUtil.isNotEmpty(messageHeader.getMessageList())) {
            return messageHeader.getMessageList().size() - 1;
        }
        for (int index = 0; index < messageHeader.getMessageList().size(); index++) {
            InstructionMessageHeaderVo item = messageHeader.getMessageList().get(index);
            if (null != checkCurIns && item.getId().equals(checkCurIns.getId())) {
                return index;
            }
        }
        return -1;
    }

    public void blindAddTelemetryPlanIns(RTelemetryPlanInstruction ins, BStation curStation) {
        InstructionDataMessage sendData = new InstructionDataMessage();
        BeanUtils.copyProperties(ins, sendData);
        String lockKey = "blindAddTelemetryPlanIns" + ins.getTelemetryPlanId();
        ServiceUtil.util.redisService.set(lockKey, lockKey, 30);
        sendData.setProviderId(instructionData.getProviderId());
        stationName = "地面站";
        if (null != curStation) {
            stationName = "【" + curStation.getName() + "】";
            sendData.setProviderId(curStation.getProviderId());
        }
        InstructionMessageHeaderVo insMsg = getInsMsg(ins);
        Map<String, List<InstructionMessageDetailVo>> insJudeLogMap = new HashMap<>(); // 批量放入redis的历史数据
        insJudeLogMap.put(StringUtil.BEFOR_JUDGE, new ArrayList<>());
        insJudeLogMap.put(StringUtil.AFTER_JUDGE, new ArrayList<>());
        List<InstructionMessageDetailVo> msgList = new ArrayList<>();
        insMsg.setJudgeLog(insJudeLogMap);
        msgList.add(new InstructionMessageDetailVo(ins.getId(), "指令发往" + stationName, InsJudgeStatusEnum.WAIT.getStatus()));
        insJudeLogMap.put(StringUtil.SEND_STATION, msgList);
        instructionData.setTelemetryPlanInstructionId(ins.getId());
        // 通知 信息交互微服务， 尝试发送指令到地面站
        setInstructionStatus(ins, InstructionStatusEnum.SEND_WAITING, "待发送至" + stationName);
        insMsg.setUpdateTime(ins.getUpdateTime());
        insMsg.setSendStatus(ins.getSendStatus());
        blindMessageList.add(insMsg);
        insMsg.setProcessing(true);
        pushCurrentQueueMessage();
        try {
            String contentBlock = ServiceUtil.util.instructionService.generateInstruction(instructionData.getSatelliteId(), ins.getContent(), ins.getInstructionType().getType());
            sendData.setRawContent(contentBlock);
            sendData.setSatelliteId(instructionData.getSatelliteId());
            sendData.setTelemetryPlanInstructionId(instructionData.getTelemetryPlanInstructionId());
            log.info("blindAddTelemetryPlanIns 开始调用信息交互微服务>>>{}", ins.getId());
            CommonResponse<Object> ret = ServiceUtil.util.informationFeignService.sendInstruction(sendData);
            log.info("blindAddTelemetryPlanIns 返回结果为::: {}", JacksonUtil.toJsonString(ret));
            /*成功，更改指令圈次状态，生成指令日志*/
            if (ret.isStatus()) {
                setInstructionStatus(ins, InstructionStatusEnum.HANDLE_SUCCESS, "发送至" + stationName + "成功");
                int afterResendCount = 1;
                boolean updateSuccess = ServiceUtil.util.telemetryPlanInstructionService.lambdaUpdate()
                        .eq(RTelemetryPlanInstruction::getId, ins.getId())
                        .set(RTelemetryPlanInstruction::getResendCount, afterResendCount).update();
                if (updateSuccess) {
                    blindMessageList.get(geBlindIndex(ins)).setResendCount(afterResendCount);
                }
                ins.setContentBlock(contentBlock);
                pushBlindInstructionData(ins, lockKey, insMsg, InsJudgeStatusEnum.SUCCESS);
                ServiceUtil.util.redisService.del(lockKey);
                blindMessageList.get(geBlindIndex(ins)).setProcessing(false);
                try {
                    notifyHy(ins, satellite);
                } catch (Exception e) {
                    log.error(e.getMessage(), e);
                }
                return;
            }
            blindMessageList.get(geBlindIndex(ins)).setProcessing(false);
            setInstructionStatus(ins, InstructionStatusEnum.SEND_ERROR, "发送至" + stationName + "失败");
            pushBlindInstructionData(ins, lockKey, insMsg, InsJudgeStatusEnum.FAIL);
            DingTalkMessage dingMsg = new DingTalkMessage(instructionData.getSatelliteId(), "指令发往" + stationName + "异常",
                    "圈次【" + ins.getId() + "】,指令发往" + stationName + "出现异常，详情请查看日志", DingTalkLogEnum.SEND_TO_STATION.getValue());
            dingMsg.setLevel(1);
            ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(dingMsg.getSatelliteId())), dingMsg);
        } catch (Exception e) {
            blindMessageList.get(geBlindIndex(ins)).setProcessing(false);
            ServiceUtil.util.redisService.del(lockKey);
            log.error(e.getMessage(), e);
        }
    }


    public void addHuanYuInsLogs(RTelemetryPlanInstruction ins, String desc, InsJudgeStatusEnum status) {
        InstructionMessageHeaderVo insMsg = getInsMsg(ins);
        List<InstructionMessageDetailVo> msgList = new ArrayList<>();
        msgList.add(new InstructionMessageDetailVo(ins.getId(), desc, status.getStatus()));
        Map<String, List<InstructionMessageDetailVo>> insJudeLogMap = new HashMap<>(); // 批量放入redis的历史数据
        insJudeLogMap.put(StringUtil.SEND_STATION, msgList);
        insJudeLogMap.put(StringUtil.BEFOR_JUDGE, new ArrayList<>());
        insJudeLogMap.put(StringUtil.AFTER_JUDGE, new ArrayList<>());
        insMsg.setJudgeLog(insJudeLogMap);
        insMsg.setUpdateTime(ins.getUpdateTime());
        insMsg.setSendStatus(ins.getSendStatus());
        insMsg.setProcessing(false);
        blindMessageList.add(insMsg);
        pushCurrentQueueMessage();
    }

    private void notifyEf(Long telemetryPlanId) {
        List<RTelemetryPlanInstruction> telemetryPlanInstruction = ServiceUtil.util.telemetryPlanInstructionService.lambdaQuery().eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlanId)
                .isNotNull(RTelemetryPlanInstruction::getApplicationId).list();
        log.info("8511关联指令数：{}", telemetryPlanInstruction.size());
        if (ObjectUtil.isNotNull(telemetryPlanInstruction)) {
            List<Long> applicationIdList = telemetryPlanInstruction.stream().map(RTelemetryPlanInstruction::getApplicationId).collect(Collectors.toList());
            ServiceUtil.util.getInstructionApplicationService().lambdaQuery().in(BInstructionApplication::getId, applicationIdList).list()
                    .stream().collect(Collectors.groupingBy(BInstructionApplication::getApplicationId)).forEach((applicationId, sendInsList) -> {
                        Set<Long> sendAppIdSet = sendInsList.stream().map(BInstructionApplication::getId).collect(Collectors.toSet());
                        List<RTelemetryPlanInstruction> planInstructionList = telemetryPlanInstruction.stream().filter(item -> sendAppIdSet.contains(item.getApplicationId()))
                                .collect(Collectors.toList());
                        log.info("指令上住回调，{}@共计{}条", applicationId, sendInsList.size());
                        SatHttpUtil.execute(ServiceUtil.util.getInsUploadNotify(), AppSendResultVo.makeResult(applicationId, planInstructionList), null);
                    });
        }
    }

    private void notifyHy(RTelemetryPlanInstruction planIns, BSatellite satellite) {
        log.info("关闭HY指令推送#{}", satellite.getCnName());
//        if (this.instructionData.getProviderId().equals(3L)) {
//            if (service == null) {
//                service = ServiceUtil.util.providerServiceNotifyService.lambdaQuery().eq(com.ht.cloud.model.entity.BProviderServiceNotify::getProviderId, this.instructionData.getProviderId())
//                        .eq(BProviderServiceNotify::getFunCode, HuanYuApiEnum.INSTRUCTION_RECORD.getFunCode()).one();
//            }
//            CachedThreadPoolSingleton.getInstance().execute(() -> {
//                List<String> urlParam = new ArrayList<>();
//                urlParam.add(satellite.getStationCatalogNumber());
//                Duration dur = Duration.between(DateUtil.toLocalDateTime("2000-01-01 00:00:00"), planIns.getInsertTime());
//                // 发令日期，相对于2000年1月1日的积日，量化单位1天
//                urlParam.add(String.valueOf(dur.toDays() + 1));
//                LocalDateTime satrt = LocalDateTimeUtil.parse(LocalDateTimeUtil.format(planIns.getInsertTime(), "yyyy-MM-dd"), "yyyy-MM-dd");
//                Duration duration = Duration.between(satrt, planIns.getInsertTime());
//                // 相应与当日零时的积秒，单位s
//                urlParam.add(String.valueOf(duration.getSeconds()));
//                // 指令类型
//                int type = planIns.getInstructionType().getType();
//                // 寰宇要求指令块和数据块都给0
//                if (type > 2) {
//                    type = 0;
//                }
//                urlParam.add(String.valueOf(type));
//                // 状态
//                urlParam.add(String.valueOf("1"));
//                ReqInsApplyHeaderVo hdr = new ReqInsApplyHeaderVo();
//                ReqInsApplyVo insVo = new ReqInsApplyVo();
//                ReqInsApplyDetailVo insDtl = new ReqInsApplyDetailVo();
//                insDtl.setStart(LocalDateTime.now());
//                insDtl.setEnd(LocalDateTime.now());
//                insVo.setSatelliteCatlogNum(satellite.getStationCatalogNumber());
//                insVo.setToken(planIns.getId().toString());
//                insVo.getConstraints().put("args1", planIns.getContentBlock());
//                hdr.getApplications().add(insVo);
//                SatHttpUtil.executeUrlJson(service, urlParam, hdr, String.class);
//            });
//        }
    }

    public boolean isCanBlindSend() {
        return InstructionQueueStatusEnum.UN_START.getStatus().equals(this.messageHeader.getQueueStatus());
    }

    public void setProId(Long proId) {
        this.instructionData.setProviderId(proId);
    }

    public void updateSort(int insSize, boolean isBlindSend) {
        if (CollectionUtil.isNotEmpty(instructionList)) {
            int startIndex = 0;
            if (!isBlindSend && null != currInstruction) {
                startIndex = 1;
            }
            for (int insIndex = startIndex; insIndex < instructionList.size(); insIndex++) {
                RTelemetryPlanInstruction ins = instructionList.get(insIndex);
                int beforSort = ins.getSort();
                ins.setSort(beforSort + insSize);
                log.info("{} Sort Change  {} ===>>> {}", ins.getDescription(), beforSort, ins.getSort());
            }
        }
    }

    public BSatellite getSatellite() {
        return satellite;
    }

    public InstructionDataMessage getInstructionData() {
        return instructionData;
    }

    public Boolean getIsUploadFlag() {
        return isUploadFlag;
    }

}
