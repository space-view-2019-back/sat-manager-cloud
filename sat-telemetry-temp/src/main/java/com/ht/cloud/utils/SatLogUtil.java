package com.ht.cloud.utils;

import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.ServiceLogTypeEnum;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-30
 **/

public class SatLogUtil {

    /**
     * 发送遥测解析中产生的日志到MQ
     *
     * @param logInfo     日志信息
     * @param satelliteId 卫星id
     */
    public static void sendTelemetryUnpackLog(Object logInfo, Long satelliteId) {
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.TELEMETRY_UNPACK, logInfo, null, satelliteId);
        ServiceUtil.serviceUtil.rocketMQTemplate.sendOneWay(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, JacksonUtil.toJsonString(log));
    }
}
