package com.ht.cloud.sender;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.*;
import com.ht.cloud.bo.instruction.QueueCacheInfo;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.*;
import com.ht.cloud.enums.hy.HuanYuApiEnum;
import com.ht.cloud.exception.InstructionLockException;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.utils.*;
import com.ht.cloud.vo.*;
import com.ht.cloud.vo.hy.ReqInsApplyDetailVo;
import com.ht.cloud.vo.hy.ReqInsApplyHeaderVo;
import com.ht.cloud.vo.hy.ReqInsApplyVo;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-25
 **/

@Slf4j
public class InstructionSendThread extends Thread {

    /**
     * 发送配置
     */
    private volatile InstructionSendConfigVo sendConfig;

    private String stationName = "地面站";

    /**
     * 优先级
     */
    private Integer priority;

    /**
     * 数据体
     */
    @Getter
    private InstructionDataMessage instructionData;

    @Getter
    private volatile QueueStatusEnum queueStatus;
    @Getter
    private volatile QueueTypeEnum queueType;

    private volatile InstructionStatusEnum insSendStatus;

    /**
     * 当前圈次指令
     */
    private RTelemetryPlanInstruction currInstruction;

    /**
     * 当前圈次指令的所有规则
     */
    @Getter
    private InstructionQueuerVo messageHeader = new InstructionQueuerVo();

    private Map<Long, InstructionMessageHeaderVo> insMsgMap = new HashMap<>();
    private Map<Long, InstructionMessageHeaderGroupVo> insMsgGroupMap = new HashMap<>();

    @Getter
    private BSatellite satellite;

    /**
     * 待发送的指令List
     */
    @Getter
    private volatile LinkedList<RTelemetryPlanInstruction> instructionList = new LinkedList<>();



    @Getter
    private volatile

    /**
     * 是否上注指令
     */
    Boolean  isUploadFlag = false,


    isHandleSuccess = false,

    /**
     * 是否为故障队列
     */
    isErrorQueue = false;

    private Long lastLockId;
    private int maxListSize = 200,insSendInterval= 500;

    @Getter
    private String queueName;

    /**
     * 描述格式
     */
    private final String DESC_FMT = "[%s] ";
    private BProviderServiceNotify service;

    public InstructionSendThread(InstructionDataMessage data) {
        this.instructionData = data;
        this.queueName = data.getQueueType().getName();
        this.queueType = data.getQueueType();
        this.priority = data.getPriority();
        if(QueueTypeEnum.ERROR.equals(data.getQueueType())){
            this.queueName = data.getQueueName();
            isErrorQueue = true;
        }
    }

    @Override
    public void run() {
        log.info("{} 线程开始执行",getName());
        while (true) {
            /*暂停线程 */
            if (isSuspend()) {
                ThreadUtil.safeSleep(100);
                continue;
            }
            /* 中止线程 */
            if (isStop()) {
                log.info("{}指令发送线程，已结束！", getName());
                break;
            }
            /*执行线程内容 */
            try {
                this.onRunning();
            } catch (Exception e) {
                log.info(e.getMessage(), e);
            }
            /* 指令发送间隔 */
            ThreadUtil.safeSleep(insSendInterval);
        }
    }


    /**
     * 队列初始化
     */
    private void initInstructionList() {
        log.info("{} 初始化上注指令列表", getName());
        if (ObjectUtil.isEmpty(instructionData.getTelemetryPlanId())) {
            log.error("{} 上注指令的遥测圈次id 为空！暂停线程继续运行", getName());
            operationQueue(QueueStatusEnum.SUSPEND,"圈次id为空,暂停队列");
            return;
        }
        /* 获取当前圈次指令 */
        List<RTelemetryPlanInstruction> insList = ServiceUtil.util.telemetryPlanInstructionService.lambdaQuery()
                .eq(isUploadFlag, RTelemetryPlanInstruction::getInstructionSendType, InsSendTypeEnum.UPLOAD_SEND.getType())
                .eq(!isUploadFlag, RTelemetryPlanInstruction::getTelemetryPlanId, instructionData.getTelemetryPlanId())
                .eq(!isUploadFlag, RTelemetryPlanInstruction::getQueueName, this.queueName)
                .notIn(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.HANDLE_SUCCESS.getStatus(), InstructionStatusEnum.REMOVE.getStatus(), InstructionStatusEnum.STOP_SEND.getStatus())
                .notIn(RTelemetryPlanInstruction::getInstructionSendType, InsSendTypeEnum.UN_SEND.getType())
                .last(isUploadFlag, "limit 3000 offset 0")
                .orderByAsc(RTelemetryPlanInstruction::getSort).list();
        if (CollectionUtil.isEmpty(insList)) {
            operationQueue(QueueStatusEnum.SUSPEND,"##上注指令列表为空！暂停线程继续运行");
            return;
        }
        insList.stream().filter(item-> ObjectUtil.isNotEmpty(item.getInstructionId())).forEach(item->{
            item.setBeforeWatchType(String.format(StringUtil.RULE_KEY_FMT,WatchTypeEnum.DIRECT_INS_PRI_BEFORE.getType(),item.getInstructionId()));
            item.setAfterWatchType(String.format(StringUtil.RULE_KEY_FMT,WatchTypeEnum.DIRECT_INS_PRI_AFTER.getType(),item.getInstructionId()));
        });
        /*初始化指令队列*/
        this.instructionList = new LinkedList<>(insList);
        initInsMessageList(maxListSize);
        return;
    }

    /**
     * 基础信息加载
     *
     * @param autoStart
     */
    public void init(boolean autoStart) {
        this.queueStatus = !autoStart ? QueueStatusEnum.UN_START : QueueStatusEnum.NORMAL;
        messageHeader.setQueueStatus(queueStatus.getStatus());
        messageHeader.setQueueName(queueName);
        satellite = ServiceUtil.util.satelliteService.getById(instructionData.getSatelliteId());
        setName(this.satellite.getCnName() +"【"+ queueName+"】"+instructionData.getTelemetryPlanId());
        log.info("{} 线程已创建！状态 {},类型{} ",  getName(),this.queueStatus.getDesc(),instructionData.getQueueType().getName());
        /*根据圈次响应类型,设置不同的指令发送间隔,及其响应方式,主要是指令上注*/
        sendConfig = JacksonUtil.parseObject(satellite.getInsSendConfig(), InstructionSendConfigVo.class);
        BTelemetryPlan currentPlan = ServiceUtil.util.telemetryPlanService.getById(instructionData.getTelemetryPlanId());
        isUploadFlag = currentPlan.getUploadFlag();
        insSendInterval = sendConfig.getInsSendInterval().getOrDefault(instructionData.getQueueType().getType(),500);
        InstructionSendCenter.addThread(this);
        /* 初始化指令队列*/
        this.initInstructionList();
        // 首次初始化需要推送
        pushCurrentQueueMessage();
        if (autoStart) {
            suspendOtherThread();
            super.start();
        }else{
            InstructionSendCenter.removeThread(this);
        }
    }

    /**
     * 线程暂停
     *
     * @param desc
     */
    private void suspendThread(String desc) {
//        log.info("{} 线程已暂停",getName());
    }

    /**
     * 是否暂停
     *
     * @return
     */
    public boolean isSuspend() {
        return QueueStatusEnum.SUSPEND.equals(queueStatus);
    }

    private void clearSendCount() {
        sendConfig.getBeforeJudge().setSendCount(0);
        sendConfig.getSendStation().setSendCount(0);
        sendConfig.getAfterJudge().setSendCount(0);
    }

    private void skipIns(String desc) {
        if (null != currInstruction) {
            InstructionMessageHeaderVo curMsgVo = getCurrentInsMsgVo();
            String[] logArray = {SystemGlobalConstant.BEFORE_JUDGE, SystemGlobalConstant.AFTER_JUDGE, SystemGlobalConstant.SEND_STATION};
            for (String logType : logArray) {
                curMsgVo.getJudgeLog().get(logType).forEach(msgVo->{
                    if (InstructionHandleResultEnum.WAIT.getStatus().equals(msgVo.getJudgeStatus())) {
                        msgVo.setJudgeStatus(InstructionHandleResultEnum.FAIL);
                    }
                });
            }
            setInstructionStatus(InstructionStatusEnum.SKIP_SEND, desc);
            instructionList.poll();
            // 推送信息，告诉前台，可以正常操作
            currInstruction = null;
        }
        clearSendCount();
    }

    /**
     * 线程继续
     *
     */
    private void resumeThread() {
        if(QueueStatusEnum.UN_START.equals(queueStatus)){
            super.start();
        }
        suspendOtherThread();
    }

    /**
     * 线程中止
     *
     * @param desc
     */
    private void stopThread(String desc) {
        InstructionSendCenter.stopThread(instructionData.getTelemetryPlanId());
    }


    public void operationQueue(QueueStatusEnum statusEnum,String desc) {
        if(queueStatus.equals(QueueStatusEnum.UN_START)){
            return;
        }
        //状态一致或者队列已经中止，无需改变
        if(queueStatus.equals(statusEnum) || QueueStatusEnum.STOP.equals(queueStatus)){
            log.info("状态一致或者队列已经中止，无需改变【】", desc, this.queueStatus.getDesc());
            return;
        }
        log.info("描述：{} ，队列状态切换 【{}】 ==>>> 【{}】", desc, this.queueStatus.getDesc(), statusEnum.getDesc());
        this.queueStatus = statusEnum;
        messageHeader.setQueueStatus(statusEnum.getStatus());
        messageHeader.setQueueStatusDesc(desc);
        switch (statusEnum) {
            case STOP:
                stopThread(desc);
                break;
            case SUSPEND:
                suspendThread(desc);
                break;
            case NORMAL:
                resumeThread();
                break;
            case SKIP_INS:
                skipIns(desc);
                break;
        }
        pushCurrentQueueMessage();
    }

    private boolean needAfterJudge() {
        return InsSendTypeEnum.AUTO.equals(currInstruction.getInstructionSendType());
    }

    private boolean needBeforeJudge() {
        return InsSendTypeEnum.AUTO.equals(currInstruction.getInstructionSendType()) || CollectionUtil.isNotEmpty(currInstruction.getGroupPlanInsList());
    }

    /**
     * 外部改变指令状态
     *
     * @return
     */
    public void changeInsStatus(InstructionStatusEnum statusEnum) {
        this.insSendStatus = statusEnum;
        unLock();
    }

    /**
     * 消息列表剪切
     */
    private void cutInsMessageList(){
        //如果是最后一个，并且队列不是空的
        int showSize = maxListSize/4*3,cutSize = maxListSize-showSize;
//        messageHeader.getGroupMessageList()
//        if(currInstruction.getId().equals(messageHeader.getMessageList().get(messageHeader.getMessageList().size()-1))){
//            messageHeader.getMessageList().subList(0,maxListSize/2).clear();
//            initInsMessageList(halfSize);
//        }
    }

    private void initInsMessageList(int size){
        int endIndex = size > this.instructionList.size() ? this.instructionList.size() : size;
        initInsMessageList(this.instructionList.subList(0, endIndex),0);
    }

    private void initInsMessageList(List<RTelemetryPlanInstruction> instructionList,int index){
        List<InstructionMessageHeaderGroupVo> groupMessageList = new LinkedList<>();
        List<RTelemetryPlanInstruction> groupList = new ArrayList<>();
        instructionList.stream().filter(item->CollectionUtil.isEmpty(item.getGroupPlanInsList())).forEach(ins -> {
            if(ObjectUtil.isEmpty(ins.getGroupId())){
                groupMessageList.add(createGroupMsg(Arrays.asList(ins)));
            }else{
                if(CollectionUtil.isNotEmpty(groupList) && !groupList.get(0).getGroupId().equals(ins.getGroupId())){
                    groupMessageList.add(createGroupMsg(groupList));
                    groupList.clear();
                }
                groupList.add(ins);
            }
        });
        if(CollectionUtil.isNotEmpty(groupList)){
            groupMessageList.add(createGroupMsg(groupList));
        }
        if(index < 0){
            index = messageHeader.getGroupMessageList().size();
        }
        messageHeader.getGroupMessageList().addAll(index,groupMessageList);
    }

    public void initWatchRule(WatchTypeEnum comWatch,WatchTypeEnum priWatch,boolean isBefore,long timeout) {
        InstructionSendCenter.getQueueCache(instructionData.getTelemetryPlanId()).getQueueHeaderVo().getParamList().clear();
        AtomicInteger lockSize = new AtomicInteger(0);
        String desc="故障队列出现分支！！";
        if(CollectionUtil.isNotEmpty(currInstruction.getGroupPlanInsList()) && isBefore){
            currInstruction.getGroupPlanInsList().forEach(item->{
                BWatchRule comWatchRule = ServiceUtil.util.getWatchRule(satellite.getId(),item.getBeforeWatchType());
                addParam(lockSize,item.getId(), WatchTypeEnum.ERROR_RULE,comWatchRule,true, timeout);
            });
        }else{
            BWatchRule comWatchRule = ServiceUtil.util.getWatchRule(satellite.getId(),comWatch.getType().toString());
            addParam(lockSize,currInstruction.getId(),comWatch,comWatchRule,isBefore, timeout);
            BWatchRule priWatchRule = ServiceUtil.util.getWatchRule(satellite.getId(),isBefore?currInstruction.getBeforeWatchType(): currInstruction.getAfterWatchType());
            addParam(lockSize,currInstruction.getId(), priWatch,priWatchRule,isBefore, timeout);
            desc =currInstruction.getInstructionType().getDesc();
        }
        if(lockSize.get()>0){
            this.isHandleSuccess = false;
            //！！！！！！表达式订阅，等通知继续操作!!!!!
            lock(desc+"【锁定】，等待通知继续 故障队列："+isErrorQueue);
        }
    }

    private void addParam(AtomicInteger lockSize,Long insId, WatchTypeEnum watchType,BWatchRule watchRule,boolean isBefore,long timeout){
        if (ObjectUtil.isNotEmpty(watchRule)) {
            lockSize.getAndIncrement();
            List<String> paramCodes = RegexUtil.getSnowflakeIds(watchRule.getFormula());
            InstructionQueueHeaderVo queueHeaderVo = InstructionSendCenter.getQueueCache(instructionData.getTelemetryPlanId()).getQueueHeaderVo();
            paramCodes.forEach(paramCode -> {
                BParam paramInfo = ServiceUtil.util.getParamInfo(Long.valueOf(paramCode));
                queueHeaderVo.getParamList().add(new InstructionParamVo(paramInfo.getParaCode(),paramInfo.getParaName(),paramInfo.getId(),watchType.getSort()));
            });
            InstructionMessageHeaderVo curMsgVo = insMsgMap.get(currInstruction.getId());
            curMsgVo.getJudgeLog().get(isBefore?SystemGlobalConstant.BEFORE_JUDGE:SystemGlobalConstant.AFTER_JUDGE)
                    .add( new InstructionMessageDetailVo(watchRule.getId(), watchRule.getFormula(),InstructionHandleResultEnum.WAIT));
            String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INSTRUCTION_WATCH_RULE_MONITOR, currInstruction.getId());
            Object redisWatch = ServiceUtil.util.redisService.hGet(redisKey, watchRule.getId().toString());
            if (ObjectUtil.isEmpty(redisWatch)) {
                CheckSubscribe subscribe= CheckSubscribe.makeSubscribe(watchRule.getTarget().toString() + insId,
                        watchRule.getFormula(),
                        CheckSubscribe.Callback.builder().type(CheckSubscribe.CallbackTypeEnum.JSON)
                                .url("sat-instruction/instructionQueue/subscribeResult")
                                .param( JacksonUtil.toJsonString(new FormulaHandleBO(instructionData.getSatelliteId(),queueName,insId,true,isBefore))).build(),
                        CheckSubscribe.Callback.builder().type(CheckSubscribe.CallbackTypeEnum.JSON)
                                .url("sat-instruction/instructionQueue/subscribeResult")
                                .param( JacksonUtil.toJsonString(new FormulaHandleBO(instructionData.getSatelliteId(),queueName, insId,false,isBefore))).build(),
                        timeout
                );
                CommonResponse<Long> suspendRet = ServiceUtil.util.healthMonitorFeignService.subscribe(subscribe);
                watchRule.setSubscribeId(suspendRet.getInfo());
                ServiceUtil.util.redisService.hSet(redisKey, watchRule.getId().toString(), JacksonUtil.toJsonString(watchRule));
            }
        }
    }

    public void notifySubscribeResult(FormulaHandleBO formulaHandle){
        isHandleSuccess = formulaHandle.isSuccess();
        if(formulaHandle.isSuccess()){
            unLock();
            if(CollectionUtil.isNotEmpty(currInstruction.getGroupPlanInsList())){
                List<RTelemetryPlanInstruction> removeList = new ArrayList<>();
                currInstruction.getGroupPlanInsList().forEach(item->{
                    if(!item.getId().equals(formulaHandle.getInsId())){
                        removeList.add(item);
                    }
                });
                //这里可能要打XX，先留着
                instructionList.removeAll(removeList);
            }
            sendNextInstruction();
        }else{
            /** 前判:  什么都不做,等待成功才继续
             *  后判：  失败累计次数，并失败重连 */
            if(!formulaHandle.isBefore()){
                sendConfig.getAfterJudge().setSendCount(sendConfig.getAfterJudge().getSendCount() + 1);
                // 通知信息交互，断线重连
                ServiceUtil.util.informationFeignService.reconnectServer(instructionData);
                ThreadUtil.safeSleep(sendConfig.getAfterJudge().getReSendInterval());
                log.info("后判含有异常，已端口重连TCP，重新进行前判，当前累计错误次数{}", sendConfig.getAfterJudge().getSendCount());
            }
        }
    }


    /**
     * 线程工作时执行的内容
     */
    private void onRunning() {
        /*队列里还有指令未发送*/
        if (ObjectUtil.isNotEmpty(instructionList)) {
            /* 获取当前指令*/
            currInstruction = instructionList.element();
            lastLockId = currInstruction.getId();
            clearSendCount();
            insMsgGroupMap.get(lastLockId).setProcessing(true);
            insMsgMap.get(lastLockId).setProcessing(true);
            /* 先按类型看是否需要前判 */
            if (needBeforeJudge() ) {
                if(sendConfig.getAfterJudge().getSendCount() >= sendConfig.getAfterJudge().getReSendCount()){
                    /* 超过重试次数，直接跳过当前指令*/
                    log.info("{} ## {} 超过重试次数，直接跳过当前指令", currInstruction.getId(), currInstruction.getDescription());
                    operationQueue(sendConfig.getAfterJudge().getOperation(),"超过重试次数，直接跳过当前指令");
                    sendNextInstruction(InstructionStatusEnum.SKIP_SEND);
                    return;
                }
                setInstructionStatus(InstructionStatusEnum.PREJUDGE_GOING);
                initWatchRule(currInstruction.getInstructionType().getBeforeWatch(),WatchTypeEnum.DIRECT_INS_PRI_BEFORE,true,sendConfig.getBeforeJudge().getReSendInterval());
            }else{
                this.isHandleSuccess = true;
            }
            //发送到地面站
            try {
                if(CollectionUtil.isEmpty(currInstruction.getGroupPlanInsList())){
                    sendToStation();
                }
            } catch (InstructionLockException e) {
                getCurrentInsMsgVo().setProcessing(false);
                operationQueue( QueueStatusEnum.SUSPEND,"强制暂停");
                return;
            }
            if(QueueTypeEnum.BLIND.equals(queueType)){
                sendNextInstruction(isHandleSuccess?InstructionStatusEnum.SEND_SUCCESS: InstructionStatusEnum.SEND_ERROR);
                return;
            }
            //地面站发送成功，进行下一步
            if(isHandleSuccess){
                if(needAfterJudge()){
                    /*后判校验成功，移除元素并更新状态*/
                    setInstructionStatus(InstructionStatusEnum.AFTERJUDGE_GOING);
                    initWatchRule(currInstruction.getInstructionType().getAfterWatch(),WatchTypeEnum.DIRECT_INS_PRI_AFTER,false,sendConfig.getAfterJudge().getReSendInterval());
                }else{
                    sendNextInstruction();
                    return;
                }
            }
        } else {
            operationQueue(QueueStatusEnum.SUSPEND,"指令队列为空");
            AtomicBoolean hasErrorQueue = new AtomicBoolean(false);
            /* 看是否有待发送的故障队列，如果有的话，按照优先级依次发送 */
            QueueCacheInfo queueCacheInfo = InstructionSendCenter.getQueueCache(instructionData.getTelemetryPlanId());
            List<InstructionSendThread> errorList =  queueCacheInfo.getThreadListCacheMap().get(QueueTypeEnum.ERROR);
            if(CollectionUtil.isNotEmpty(errorList)){
                errorList.forEach(thread->{
                    if(!this.queueName.equals(thread.getName())
                            && CollectionUtil.isNotEmpty(thread.getInstructionList())){
                        hasErrorQueue.set(true);
                        thread.operationQueue(QueueStatusEnum.NORMAL,"故障队列"+getQueueName()+"运行完毕，自动唤醒");
                        return;
                    }
                });
            }
            /* 不存在故障队列，看主队列是否有指令，存在指令，推送websocket消息指发令员，使前端继续发送 */
            if(!hasErrorQueue.get()){
                List<InstructionSendThread> telList =  queueCacheInfo.getThreadListCacheMap().get(QueueTypeEnum.TELEMETRY);
                if(CollectionUtil.isNotEmpty(telList)){
                    errorList.forEach(thread->{
                        if(CollectionUtil.isNotEmpty(thread.getInstructionList())){
                            log.error(">>>>>>>>>>> 推送@@@");
                            return;
                        }
                    });
                }
            }
        }
    }

    private void sendNextInstruction(){
        sendNextInstruction(InstructionStatusEnum.HANDLE_SUCCESS);
    }

    private void sendNextInstruction(InstructionStatusEnum statusEnum){
        insMsgGroupMap.get(currInstruction.getId()).setProcessing(false);
        insMsgMap.get(currInstruction.getId()).setProcessing(false);
        if(isHandleSuccess){
            updateResendCount();
        }
        setInstructionStatus(statusEnum);
        clearSendCount();
        instructionList.poll();
        currInstruction = null;
        return;
    }

    private void lock(String desc){
        log.info("lock :{}",desc);
        try {
            synchronized (instructionData) {
                instructionData.wait();
            }
        } catch (InterruptedException e) {
            ThreadUtil.safeSleep(200);
            lock(desc);
        }
    }

    private void unLock(){
        synchronized (instructionData) {
            instructionData.notify();
        }
    }

    private void updateResendCount() {
        int afterResendCount = currInstruction.getResendCount() + 1;
        boolean updateSuccess = ServiceUtil.util.telemetryPlanInstructionService.lambdaUpdate()
                .eq(RTelemetryPlanInstruction::getId, currInstruction.getId())
                .eq(RTelemetryPlanInstruction::getResendCount, currInstruction.getResendCount())
                .set(RTelemetryPlanInstruction::getResendCount, afterResendCount).update();
        if (updateSuccess) {
            insMsgMap.get(currInstruction.getId()).setResendCount(afterResendCount);
            currInstruction.setResendCount(afterResendCount);
        }
    }

    public void pushCurrentQueueMessage() {
        InstructionSendCenter.pushThreadMessage(instructionData.getTelemetryPlanId());
    }

    private InstructionMessageHeaderVo getCurrentInsMsgVo() {
        return insMsgMap.get(currInstruction.getId());
    }

    /**
     * 通知信息交互微服务，发送指令
     *
     * @return
     * @throws InstructionLockException
     */
    private void sendToStation() throws InstructionLockException {
        isHandleSuccess = false;
        InstructionSendDataMessage sendData = new InstructionSendDataMessage();
        BeanUtils.copyProperties(currInstruction, sendData);
        BeanUtils.copyProperties(instructionData, sendData);
        String contentBlock = ServiceUtil.util.instructionService.generateInstruction(instructionData.getSatelliteId(), currInstruction.getContent(), currInstruction.getInstructionType());
        sendData.setRawContent(contentBlock);
        sendData.setInsId(currInstruction.getId());
        sendData.setIsUploadFlag(isUploadFlag);
        // 获取对地面站发送信息失败的重发次数
        // 目标地址
        String stationKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION, instructionData.getSatelliteId());
        Object obj = ServiceUtil.util.redisService.get(stationKey.concat("send"));
        stationName = "地面站";
        if (ObjectUtil.isNotEmpty(obj)) {
            BStation curStation = ServiceUtil.util.stationService.lambdaQuery().eq(BStation::getBitMark, String.valueOf(obj)).last(SystemGlobalConstant.LAST_ONE).one();
            if (ObjectUtil.isNotEmpty(curStation)) {
                stationName = "【" + curStation.getName() + "】";
                sendData.setProviderId(curStation.getProviderId());
            }
        }
        for (int index = 0; index < sendConfig.getSendStation().getReSendCount(); index++) {
            setInstructionStatus(InstructionStatusEnum.SEND_WAITING, "待发送至" + stationName);
            if (isStop() || isSuspend()) {
                String excStr = "发送地面站是被强制操作 队列状态 %s";
                throw new InstructionLockException(String.format(excStr, queueStatus.getDesc()));
            }
            try {
                log.info("开始调用信息交互微服务>>>{}", JacksonUtil.toJsonString(sendData));
                CommonResponse<Object> ret = ServiceUtil.util.informationFeignService.sendInstruction(sendData);
                log.info("返回结果为::: {}", JacksonUtil.toJsonString(ret));
                /*成功，更改指令圈次状态，生成指令日志*/
                if (ret.isStatus()) {
                    setInstructionStatus(InstructionStatusEnum.SEND_SUCCESS, "发送至" + stationName + "成功");
                    try {
                        currInstruction.setContentBlock(contentBlock);
                        notifyHy(currInstruction, satellite);
                    } catch (Exception e) {
                        log.error(e.getMessage(), e);
                    }
                    this.isHandleSuccess = true;
                    return;
                }
                if (InstructionStatusEnum.SKIP_SEND.equals(insSendStatus)) {
                    log.info("发送至{}地面站失败,直接跳过", stationName);
                    setInstructionStatus(InstructionStatusEnum.SEND_ERROR, "发送至" + stationName + "失败");
                }
            } catch (Exception e) {
                log.error(e.getMessage(), e);
            }
            if(sendConfig.getSendStation().getReSendCount() > 1){
                // 失败等待在发送
                ThreadUtil.safeSleep(sendConfig.getSendStation().getReSendInterval());
            }
        }
        setInstructionStatus(InstructionStatusEnum.SEND_ERROR, "指令发往" + stationName);
        DingTalkMessage dingMsg = new DingTalkMessage(instructionData.getSatelliteId(), "指令发往" + stationName + "异常",
                "圈次【" + currInstruction.getId() + "】,指令发往" + stationName + "出现异常，详情请查看日志", DingTalkLogEnum.SEND_TO_STATION.getValue());
        dingMsg.setLevel(1);
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(dingMsg.getSatelliteId())), dingMsg);
        operationQueue(QueueStatusEnum.SUSPEND,dingMsg.getContent());
    }

    private void setInstructionStatus(InstructionStatusEnum statusEnum, String desc) {
        this.insSendStatus = statusEnum;
        setInstructionStatus(this.currInstruction, statusEnum, desc);
        pushCurrentQueueMessage();
    }

    private void setInstructionStatus(InstructionStatusEnum statusEnum) {
        this.insSendStatus = statusEnum;
        setInstructionStatus(this.currInstruction, statusEnum, statusEnum.getDesc());
        pushCurrentQueueMessage();
    }

    /**
     * 更新圈次状态，插入指令变更日志
     *
     * @param currInstruction 圈次指令
     * @param statusEnum      状态枚举
     * @param desc            描述
     */
    private void setInstructionStatus(RTelemetryPlanInstruction currInstruction, InstructionStatusEnum statusEnum, String desc) {
        Integer newStatus = statusEnum.getStatus();
        Long instructionId = currInstruction.getId();
        Object currentSatelliteTime = ServiceUtil.util.redisService.hGet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, instructionData.getSatelliteId()),
                "satelliteTime");
        /*获取指令原始状态*/
        RTelemetryPlanInstruction oldInstruction = ServiceUtil.util.telemetryPlanInstructionService.getById(instructionId);
        Integer oldStatus =
                ObjectUtil.isEmpty(oldInstruction.getSendStatus()) ? InstructionStatusEnum.HANDLE_WAITING.getStatus() : oldInstruction.getSendStatus().getStatus();
        String oldStatusDesc =
                ObjectUtil.isEmpty(oldInstruction.getSendDesc()) ? StringUtil.EMPTY : oldInstruction.getSendDesc();
        if (!newStatus.equals(oldStatus)) {
            /*插入指令变更日志*/
            STelemetryPlanInstructionLog instructionLog = new STelemetryPlanInstructionLog();
            instructionLog.setOldValue(oldStatus);
            instructionLog.setOldDesc(oldStatusDesc);
            instructionLog.setNewValue(newStatus);
            instructionLog.setNewDesc(desc);
            if(ObjectUtil.isNotEmpty(currentSatelliteTime)){
                instructionLog.setSatelliteTime(DateUtil.toLocalDateTime(currentSatelliteTime.toString(), "yyyy-MM-dd HH:mm:ss.SSS"));
            }else{
                instructionLog.setInsertTime(LocalDateTime.now());
            }
            instructionLog.setInsertTime(LocalDateTime.now());
            instructionLog.setInstructionId(instructionId);
            instructionLog.setSatelliteId(instructionData.getSatelliteId());
            ServiceUtil.util.instructionLogService.save(instructionLog);
        }
        LocalDateTime now = LocalDateTime.now();
        currInstruction.setUpdateTime(now);
        currInstruction.setSendStatus(statusEnum);
        if (!InsSendTypeEnum.BLIND_SEND.getType().equals(currInstruction.getInstructionSendType())) {
            InstructionMessageHeaderVo curInsMsg = getCurrentInsMsgVo();
            curInsMsg.setUpdateTime(currInstruction.getUpdateTime());
            curInsMsg.setSendStatus(currInstruction.getSendStatus().getStatus());
            if(StrUtil.isNotBlank(statusEnum.getHandleType())){
                if(SystemGlobalConstant.SEND_STATION.equals(statusEnum.getHandleType())){
                    curInsMsg.getJudgeLog().put(statusEnum.getHandleType(),Arrays.asList(new InstructionMessageDetailVo(currInstruction.getId(), desc, statusEnum.getHandleResult())));
                }else{
                    //前后判

                }
            }
        }
        /*  变更指令表中当前指令状态*/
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
        /*从队列中移除指令*/
        instructionList.remove(instruction);
        /* 移除指令信息*/
        messageHeader.getGroupMessageList().remove(insMsgGroupMap.get(instruction.getId()));
        pushCurrentQueueMessage();
    }

    /*
     * @param insertType 1队列当前位置 2队列尾部
     * @return 返回对应的元素
     */
    public RTelemetryPlanInstruction getNodeInstruction(InsInsertTypeEnum insertType) {
        if (CollectionUtil.isEmpty(instructionList)) {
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
     * 在待发送指令队列最前端添加新指令
     */
    public void addInstructionToFirst(List<RTelemetryPlanInstruction> data) {
        //需要计算出当前的节点位置
        AtomicInteger index = new AtomicInteger(0);
        if(ObjectUtil.isNotEmpty(lastLockId)){
            InstructionMessageHeaderGroupVo checkGroup =  insMsgGroupMap.get(lastLockId);
            messageHeader.getGroupMessageList().forEach(item->{
                if(item.getId().equals(checkGroup.getId())){
                    return;
                }
                index.getAndIncrement();
            });
        }
        initInsMessageList(data,index.get());
        this.instructionList.addAll(null == currInstruction ? 0 : 1, data);
        pushCurrentQueueMessage();
    }

    /*
     *
     * 在待发送指令队列末尾添加新指令
     */
    public void addInstructionToLast(List<RTelemetryPlanInstruction> data) {
        if (!this.instructionList.isEmpty()) {
            currInstruction = this.instructionList.element();
        }
        initInsMessageList(data,-1);
        this.instructionList.addAll(data);
        pushCurrentQueueMessage();
    }

    /**
     *
     * @param insList
     * @return
     */
    private InstructionMessageHeaderGroupVo createGroupMsg(List<RTelemetryPlanInstruction> insList){
        boolean isGroupIns = ObjectUtil.isNotEmpty(insList.get(0).getGroupId());
        InstructionMessageHeaderGroupVo addVo = InstructionMessageHeaderGroupVo.builder()
                .isGroup(isGroupIns)
                .id(IdUtil.getSnowflake(0, 0).nextId())
                .groupInfo(insList.get(0).getGroupInfo()).build();
        insList.forEach(ins->{
            String desc = "Block";
            if (StrUtil.isNotEmpty(ins.getHyCodeType())) {
                desc = ins.getHyCodeType();
            } else if (ObjectUtil.isNotEmpty(ins.getInstructionId())) {
                Object valObj = ServiceUtil.util.redisService.hGet(RedisGlobalConstant.HASH_SMC_INSTRUCTION_INSTRUCTIONID_BINSTRUCTION, ins.getInstructionId().toString());
                if (ObjectUtil.isNotEmpty(valObj)) {
                    desc = JacksonUtil.parseObject(valObj.toString(),BInstruction.class).getCode() ;
                }
            }
            InstructionMessageHeaderVo msgVo = new InstructionMessageHeaderVo(ins.getId(), String.format(DESC_FMT, desc).concat(ins.getDescription()), ins.getSendStatus().getStatus());
            msgVo.setResendCount(ins.getResendCount());
            Map<String, List<InstructionMessageDetailVo>> insJudeLogMap = new HashMap<>();
            insJudeLogMap.put(SystemGlobalConstant.AFTER_JUDGE, new ArrayList<>());
            insJudeLogMap.put(SystemGlobalConstant.BEFORE_JUDGE, new ArrayList<>());
            insJudeLogMap.put(SystemGlobalConstant.SEND_STATION, new ArrayList<>());
            msgVo.setJudgeLog(insJudeLogMap);
            insMsgMap.put(msgVo.getId(), msgVo);
            insMsgGroupMap.put(msgVo.getId(), addVo);
            addVo.getMessageList().add(msgVo);
        });
        return addVo;
    }

    public void addHuanYuInsLogs(RTelemetryPlanInstruction ins, String desc, InstructionHandleResultEnum status) {
        InstructionMessageHeaderGroupVo groupVo = createGroupMsg(Arrays.asList(ins));
        InstructionMessageHeaderVo insMsg = groupVo.getMessageList().get(0);
        insMsg.getJudgeLog().put(SystemGlobalConstant.SEND_STATION,Arrays.asList(new InstructionMessageDetailVo(ins.getId(), desc, status)));
        insMsg.setUpdateTime(ins.getUpdateTime());
        insMsg.setSendStatus(ins.getSendStatus().getStatus());
        insMsg.setProcessing(false);
        messageHeader.getGroupMessageList().add(groupVo);
        pushCurrentQueueMessage();
    }

    private void notifyHy(RTelemetryPlanInstruction planIns, BSatellite satellite) {
        if (this.instructionData.getProviderId().equals(3L)) {
            if (service == null) {
                service = ServiceUtil.util.providerServiceNotifyService.lambdaQuery().eq(BProviderServiceNotify::getProviderId, this.instructionData.getProviderId())
                        .eq(BProviderServiceNotify::getFunCode, HuanYuApiEnum.INSTRUCTION_RECORD.getFunCode()).one();
            }
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                List<String> urlParam = new ArrayList<>();
                urlParam.add(satellite.getStationCatalogNumber());
                Duration dur = Duration.between(DateUtil.toLocalDateTime("2000-01-01 00:00:00"), planIns.getInsertTime());
                //发令日期，相对于2000年1月1日的积日，量化单位1天
                urlParam.add(String.valueOf(dur.toDays() + 1));
                LocalDateTime satrt = LocalDateTimeUtil.parse(LocalDateTimeUtil.format(planIns.getInsertTime(), "yyyy-MM-dd"), "yyyy-MM-dd");
                Duration duration = Duration.between(satrt, planIns.getInsertTime());
                //相应与当日零时的积秒，单位s
                urlParam.add(String.valueOf(duration.getSeconds()));
                //指令类型
                int type = planIns.getInstructionType().getType();
                //寰宇要求指令块和数据块都给0
                if (type > 2) {
                    type = 0;
                }
                urlParam.add(String.valueOf(type));
                //状态
                urlParam.add(String.valueOf("1"));
                ReqInsApplyHeaderVo hdr = new ReqInsApplyHeaderVo();
                ReqInsApplyVo insVo = new ReqInsApplyVo();
                ReqInsApplyDetailVo insDtl = new ReqInsApplyDetailVo();
                insDtl.setStart(LocalDateTime.now());
                insDtl.setEnd(LocalDateTime.now());
                insVo.setSatelliteCatlogNum(satellite.getStationCatalogNumber());
                insVo.setToken(planIns.getId().toString());
                insVo.getConstraints().put("args1", planIns.getContentBlock());
                hdr.getApplications().add(insVo);
                SatHttpUtil.executeUrlJson(service, urlParam, hdr, String.class);
            });
        }
    }

    public void setProId(Long proId) {
        this.instructionData.setProviderId(proId);
    }

    /**
     * 是否停止
     *
     * @return
     */
    public boolean isStop() {
        return QueueStatusEnum.STOP.equals(queueStatus);
    }

    public boolean isNormal() {
        return QueueStatusEnum.NORMAL.equals(queueStatus);
    }

    public void suspendOtherThread(){
        AtomicBoolean hasErrorQueue = new AtomicBoolean(false);
        QueueCacheInfo queueCacheInfo = InstructionSendCenter.getQueueCache(instructionData.getTelemetryPlanId());
        List<InstructionSendThread> errorList =  queueCacheInfo.getThreadListCacheMap().get(QueueTypeEnum.ERROR);
        if(CollectionUtil.isNotEmpty(errorList)){
            errorList.forEach(thread->{
                /* 判断是否有其他故障队列，正在发送指令 */
                if(!this.queueName.equals(thread.getName())
                        && QueueStatusEnum.NORMAL.equals(thread.getQueueStatus())){
                    hasErrorQueue.set(true);
                    return;
                }
            });
        }
        /* 没有其他优先级队列高的 */
        if(!hasErrorQueue.get()){
            queueCacheInfo.getThreadCacheMap().forEach((threadName, threadInfo)->{
                /* 判断是否有其他故障队列，正在发送指令 */
                if(!this.queueName.equals(threadName)){
                    if(!this.queueName.equals(threadName)){
                        threadInfo.operationQueue(QueueStatusEnum.SUSPEND,"执行 "+queueName+",其他队列暂停");
                    }
                }
            });
            queueCacheInfo.getQueueHeaderVo().getQueueLabelList().forEach(item->{
                item.setProcessing(this.queueType.getLabelName().equals(item.getLabelName()));
                item.getQueueList().forEach(subItem->{
                    subItem.setProcessing(this.queueName.equals(subItem.getQueueName()));
                });
            });
        }
    }

}
