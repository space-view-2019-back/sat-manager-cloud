package com.ht.cloud.sender;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.bo.instruction.QueueCacheInfo;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.STelemetryPlanQueueLog;
import com.ht.cloud.enums.QueueStatusEnum;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-25
 **/

@Slf4j
public class InstructionSendCenter {

    /**
     * 圈次id->圈次ID下所有的队列
     */
    private static Map<Long, QueueCacheInfo> queueCacheMap = new HashMap<>();

    /**
     * 圈次队列缓存
     * @param key
     * @return
     */
    public static QueueCacheInfo getQueueCache(Long key) {
        return queueCacheMap.get(key);
    }

    public static void addThread(InstructionSendThread thread) {
        Long telemetryPlanId = thread.getInstructionData().getTelemetryPlanId();
        QueueCacheInfo queueCacheInfo = queueCacheMap.get(telemetryPlanId);
        if (ObjectUtil.isEmpty(queueCacheInfo)) {
            queueCacheInfo = new QueueCacheInfo(telemetryPlanId);
            queueCacheMap.put(telemetryPlanId, queueCacheInfo);
            if(!QueueStatusEnum.UN_START.equals(thread.getQueueStatus())){
                startPushThreadMessage(queueCacheInfo);
            }
        }
        queueCacheInfo.addThreadQueue(thread);
    }

    public static void removeThread(InstructionSendThread thread) {
        Long telemetryPlanId = thread.getInstructionData().getTelemetryPlanId();
        queueCacheMap.remove(telemetryPlanId);
//        QueueCacheInfo queueCacheInfo = queueCacheMap.get(telemetryPlanId);
//        if (ObjectUtil.isNotEmpty(queueCacheInfo)) {
//            queueCacheInfo.removeThreadQueue(thread);
//            queueCacheMap.remove(telemetryPlanId);
//        }
    }

    /**
     * 队列信息推送，只会有一个队列去推送队列信息
     *
     * @param telemetryPlanId
     */
    public static boolean pushThreadMessage(Long telemetryPlanId) {
        QueueCacheInfo queueCacheInfo = queueCacheMap.get(telemetryPlanId);
        if(ObjectUtil.isNotEmpty(queueCacheInfo)){
            WebSocketMessage webSocketMsg = new WebSocketMessage(WebSocketPushEnum.INSTRUCTION, telemetryPlanId.toString(), JacksonUtil.toJsonString(queueCacheInfo.getQueueHeaderVo()));
            ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, webSocketMsg);
            return true;
        }
       return false;
    }

    public static void startPushThreadMessage(QueueCacheInfo queueCacheInfo) {
        Long telemetryPlanId = queueCacheInfo.getTelemetryPlanId();
        if(queueCacheInfo.isStartPush()){
            log.info(" {} 已开启实时推送参数》》》》》{}", telemetryPlanId);
            return;
        }
        queueCacheInfo.setStartPush(true);
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            log.info("开启实时推送参数》》》》》{}", telemetryPlanId);
            QueueCacheInfo curQueueCacheInfo = queueCacheMap.get(telemetryPlanId);
            AtomicInteger count = new AtomicInteger(0);
            while (count.get() < 30) {
                if(!curQueueCacheInfo.haveRunQueue()){
                    ThreadUtil.safeSleep(1000);
                    count.getAndIncrement();
                    return;
                }
                count.set(0);
                /*推送实时遥测参数*/
                try {
                    curQueueCacheInfo.getQueueHeaderVo().getParamList().forEach(paramVo -> {
                        try {
                            BParamData paramData = ServiceUtil.util.instructionValidateService.getNewParamData(paramVo.getParamId());
                            paramVo.setInsertTime(paramData.getInsertTime());
                            paramVo.setParamValue(paramData.getParamValue());
                            paramVo.setRawValue(paramData.getRawValue());
                            paramVo.setSatelliteTime(paramData.getSatelliteTime());
                        } catch (Exception e) {
                            log.error("startPushThreadMessage ## 查找param失败，id为{}", paramVo.getParamId());
                        }
                    });
                    pushThreadMessage(telemetryPlanId);
                    ThreadUtil.safeSleep(1000);
                } catch (Exception e) {
                    log.info(e.getMessage(), e);
                }
            }
            log.info("{}出境，实时推送关闭《《《《《《", telemetryPlanId);
        });
    }

    public static void stopThread(Long telemetryPlanId) {
        QueueCacheInfo queueCacheInfo = queueCacheMap.get(telemetryPlanId);
        saveQueueLog(telemetryPlanId, queueCacheInfo);
        /*更新对应的任务的上注状态*/
        ServiceUtil.util.telemetryPlanInstructionService.updateSendFlag(telemetryPlanId);
    }

    private static void saveQueueLog(Long telemetryPlanId, QueueCacheInfo queueCacheInfo) {
        STelemetryPlanQueueLog queueLog = new STelemetryPlanQueueLog();
        queueLog.setTelemetryPlanId(telemetryPlanId);
        queueLog.setInsertTime(LocalDateTime.now());
        queueLog.setQueueLog(JacksonUtil.toJsonString(queueCacheInfo.getQueueHeaderVo()));
        ServiceUtil.util.telemetryPlanQueueLogService.save(queueLog);
    }

    public static void checkThread(InstructionDataMessage message){
        QueueCacheInfo queueCacheInfo =  InstructionSendCenter.getQueueCache(message.getTelemetryPlanId());
        if(ObjectUtil.isEmpty(queueCacheInfo)){
            new InstructionSendThread(message).init(true);
        }
        InstructionSendThread thread = queueCacheInfo.getQueue(message.getQueueName());
        thread.operationQueue(message.getQueueStatus(),message.getQueueDesc());
    }

}
