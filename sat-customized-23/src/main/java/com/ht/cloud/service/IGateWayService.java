package com.ht.cloud.service;

import com.ht.cloud.bo.CommonResponse;

import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud
 * @description: 走网关进行远程调用
 * @author: JiachengLai
 * @create: 2021-04-19
 **/
public interface IGateWayService {

    /**
     * 通知信息交互微服务，数传任务已结束
     */
    CommonResponse<Object> notifyDataTransmissionTaskEnd(Long dataTransmissionId);

    /**
     * 通知信息交互微服务，数传随路遥测已开始
     */
    CommonResponse<Object> notifyTelemetryPlanStart(Long satelliteId);

    /**
     * 遥测帧回放
     */
    CommonResponse<Object> playBackObsDat(Long satelliteId, String obsFilePath, Long telemetryPlanId, Integer interval);

    /**
     * 遥测帧回放
     */
    CommonResponse<Object> playBackString(Long satelliteId, String frameData, Long telemetryPlanId,
                                          LocalDateTime insertTime, Integer interval,
                                          Boolean needCorrectTime, Boolean needHealthCheck, Boolean needPushByWebSocket);
}
