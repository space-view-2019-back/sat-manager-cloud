package com.ht.cloud.rocketmq;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.factory.TelemetryFrameFactory;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.SatLogUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;

/**
 * @program: sat-manager-cloud
 * @description: TcpData消费类
 * @author: JiachengLai
 * @create: 2021-03-31
 **/

@Slf4j
@Component
@Profile("!testMode")
public class TcpDataMsgConsumer {
    @Autowired
    private RocketMQProperties properties;

    @PostConstruct
    public void consume() throws Exception {
        DefaultMQPushConsumer consumer = new DefaultMQPushConsumer(RocketMQGlobalConstant.CONSUMER_TCP_DATA_MSG_GROUP);
        consumer.setNamesrvAddr(properties.getNameServer());
        consumer.setPullBatchSize(1024); // consumer去broker中拉取的消费条数，[1,1024]
        consumer.setConsumeMessageBatchMaxSize(1); // 批量消费消息最大条数，[1,1024],默认1
        consumer.setConsumeThreadMin(1); // 最小消费线程数
        consumer.setConsumeThreadMax(1); // 最大消费线程数
        consumer.setConsumeConcurrentlyMaxSpan(5000); // 单队列并行消费允许的最大跨度
        consumer.setPullThresholdForTopic(3000); // 拉消息本地队列缓存消息最大数
        consumer.subscribe(RocketMQGlobalConstant.TOPIC_TCP_DATA_MSG, "*");
        consumer.setMessageListener((MessageListenerConcurrently) (list, consumeConcurrentlyContext) -> {
            for (MessageExt messageExt : list) {
                if (messageExt == null) {
                    return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
                }
                TcpDataMessage tcpDataMessage = JacksonUtil.parseObject(new String(messageExt.getBody()), TcpDataMessage.class);
                if (ObjectUtil.isNull(tcpDataMessage)) {
                    return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
                }

                /* 获取对应卫星 */
                Long satelliteId = tcpDataMessage.getSatelliteId();
                BSatellite satellite = JacksonUtil.parseObject(
                        ServiceUtil.serviceUtil.redisService.hGet(RedisGlobalConstant.HASH_SMC_TELEMETRY_BSATELLITE, String.valueOf(satelliteId)).toString(),
                        BSatellite.class);
                /* 遥测帧解析 */
                try {
                    TelemetryFrameFactory.makeTelemetryFrame(tcpDataMessage).unpack();
                } catch (Exception e) {
                    /* 记录解析异常日志 */
                    String logInfo = String.format("%s解析遥测帧%s异常，原因：%s", satellite.getCnName(), tcpDataMessage.getMessage(), e.getMessage());
                    log.info(logInfo);
                    SatLogUtil.sendTelemetryUnpackLog(logInfo, satelliteId);
                }
            }
            return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
        });
        consumer.start();
    }
}
