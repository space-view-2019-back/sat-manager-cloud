package com.ht.cloud.rocketmq;

import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.bo.frame.SuSatTypeTelemetryFrame;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

/**
 * @program: sat-manager-cloud
 * @description: TcpData消费类
 * @author: JiachengLai
 * @create: 2021-03-31
 **/

@Slf4j
@Component
@RocketMQMessageListener(consumerGroup = RocketMQGlobalConstant.CONSUMER_TCP_DATA_MSG_GROUP, topic = RocketMQGlobalConstant.TOPIC_TCP_DATA_MSG)
public class TcpDataMsgConsumer implements RocketMQListener<TcpDataMessage> {
    @Override
    public void onMessage(TcpDataMessage tcpDataMessage) {
        try {
            new SuSatTypeTelemetryFrame(tcpDataMessage.getSatelliteId(), tcpDataMessage.getMessage())
                    .unpack();
        } catch (Exception e) {
            log.info("TcpDataMsgConsumer消费遥测帧错误！", e);
        }
    }
}
