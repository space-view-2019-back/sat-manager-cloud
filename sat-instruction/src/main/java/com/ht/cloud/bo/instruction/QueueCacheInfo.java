package com.ht.cloud.bo.instruction;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.enums.QueueTypeEnum;
import com.ht.cloud.sender.InstructionSendThread;
import com.ht.cloud.vo.InstructionQueueHeaderVo;
import com.ht.cloud.vo.InstructionQueueLabelVo;
import com.ht.cloud.vo.InstructionQueuerVo;
import lombok.Data;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.util.*;


@Slf4j
@Data
public class QueueCacheInfo {

    private Long telemetryPlanId;

    private boolean isStartPush = false;

    @Getter
    private InstructionQueueHeaderVo queueHeaderVo =  new InstructionQueueHeaderVo();

    private Map<String,InstructionQueueLabelVo> queueLabelVoMap = new HashMap<>();

    private Map<String,InstructionQueuerVo> queueVoMap = new HashMap<>();

    /**
     * 队列名称-》队列
     */
    private Map<String, InstructionSendThread> threadCacheMap = new HashMap<>();

    /**
     * 队列类型：队列List
     */
    private Map<QueueTypeEnum, List<InstructionSendThread>> threadListCacheMap = new HashMap<>();

    public QueueCacheInfo(Long telemetryPlanId) {
        this.telemetryPlanId = telemetryPlanId;
        initQueue();
    }

    public boolean haveRunQueue() {
        return  threadCacheMap.values().stream().filter(item-> item.isStop()).count() > 0;
    }

    public InstructionSendThread getMainQueue() {
       return getQueue(QueueTypeEnum.TELEMETRY);
    }

    public InstructionSendThread getQueue(String queueName) {
        return threadCacheMap.get(queueName);
    }

    public String[] getOtherQueue(String queueName) {
        return  threadCacheMap.keySet().stream().filter(item->!item.equals(queueName)).toArray(String[]::new);
    }

    public String[] getOtherQueue(QueueTypeEnum queueType) {
        return getOtherQueue(queueType.getName());
    }

    /**
     * 不适用故障队列
     * @param queueType
     * @return
     */
    public InstructionSendThread getQueue(QueueTypeEnum queueType) {
        return threadCacheMap.get(queueType.getName());
    }

    public void addThreadQueue(InstructionSendThread thread) {
        InstructionQueueLabelVo queueLabelVo = queueLabelVoMap.get(thread.getQueueType().getLabelName());
        if(ObjectUtil.isEmpty(queueLabelVo)){
            queueLabelVo =InstructionQueueLabelVo.builder()
                    .labelName(thread.getQueueType().getLabelName())
                    .isProcessing(false)
                    .build();
            queueLabelVoMap.put(queueLabelVo.getLabelName(),queueLabelVo);
            queueHeaderVo.getQueueLabelList().add(queueLabelVo);
        }
        queueVoMap.put(thread.getQueueName(),thread.getMessageHeader());
        queueLabelVo.getQueueList().add(thread.getMessageHeader());
        threadCacheMap.put(thread.getQueueName(),thread);
        List<InstructionSendThread>  threadList =  threadListCacheMap.getOrDefault(thread.getQueueType(),new ArrayList<>());
        threadList.add(thread);
        Collections.sort(threadList, Comparator.comparing(InstructionSendThread::getPriority));
        threadListCacheMap.put(thread.getQueueType(),threadList);
    }

   /* public void removeThreadQueue(InstructionSendThread thread) {
        InstructionQueueLabelVo queueLabelVo =   queueLabelVoMap.get(thread.getQueueType().getLabelName());
        if(ObjectUtil.isEmpty(queueLabelVo)){
            InstructionQueuerVo queuerVo = queueVoMap.get(thread.getQueueName());
            if(ObjectUtil.isEmpty(queuerVo)){
                queueLabelVo.getQueueList().remove(queuerVo);
                queueVoMap.remove(thread.getQueueName());
            }
            queueHeaderVo.getQueueLabelList().remove(queueLabelVo);
            queueLabelVoMap.remove(queueLabelVo.getLabelName());
        }
        threadCacheMap.remove(thread.getQueueName());
    }*/

    public void initQueue() {
//        log.info("初始化指令队列缓存信息：{},并自动推送", telemetryPlanId);
    }

}
