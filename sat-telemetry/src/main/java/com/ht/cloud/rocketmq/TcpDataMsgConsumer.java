package com.ht.cloud.rocketmq;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.bo.frame.SuSatTypeTelemetryFrame;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.factory.TelemetryFrameFactory;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.TelemetryCacheUtil;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerOrderly;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.HashMap;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description: TcpData消费类
 * @author: JiachengLai
 * @create: 2021-03-31
 **/

@Slf4j
@Component
@Order(2)
@Profile("!testMode")
public class TcpDataMsgConsumer {
    @Autowired
    private RocketMQProperties properties;

    @PostConstruct
    public void consume() throws Exception {
        Map<String, String> topicMap = new HashMap<>();
        topicMap.put(RocketMQGlobalConstant.TOPIC_TCP_DATA_MSG, RocketMQGlobalConstant.CONSUMER_TCP_DATA_MSG_GROUP);
        topicMap.put(RocketMQGlobalConstant.TOPIC_TCP_CAN_DATA_MSG, RocketMQGlobalConstant.CONSUMER_TCP_CAN_DATA_MSG_GROUP);

        topicMap.forEach((topic, group) -> {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                while (!TelemetryCacheUtil.ready) {
                    ThreadUtil.safeSleep(500);
                }
                try {
                    startConsumer(topic, group);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
        });

    }

    private void startConsumer(String topic, String group) throws Exception {
        DefaultMQPushConsumer consumer = new DefaultMQPushConsumer(group);
        consumer.setNamesrvAddr(properties.getNameServer());
        consumer.setPullBatchSize(1024); // consumer去broker中拉取的消费条数，[1,1024]
        consumer.setConsumeMessageBatchMaxSize(1); // 批量消费消息最大条数，[1,1024],默认1
        consumer.setConsumeThreadMin(1); // 最小消费线程数
        consumer.setConsumeThreadMax(1); // 最大消费线程数
        consumer.setConsumeConcurrentlyMaxSpan(5000); // 单队列并行消费允许的最大跨度
        consumer.setPullThresholdForTopic(5000); // 拉消息本地队列缓存消息最大数
        consumer.subscribe(topic, "*");
        consumer.setMessageListener((MessageListenerOrderly) (list, consumeConcurrentlyContext) -> {
            for (MessageExt messageExt : list) {
                if (messageExt == null) {
                    return ConsumeOrderlyStatus.SUCCESS;
                }
                TcpDataMessage tcpDataMessage = JacksonUtil.parseObject(new String(messageExt.getBody()), TcpDataMessage.class);
                if (ObjectUtil.isNull(tcpDataMessage)) {
                    return ConsumeOrderlyStatus.SUCCESS;
                }
                /* 非实时数据 */
                if (!tcpDataMessage.getRealtimeData()) {
                    while (ServiceUtil.serviceUtil.redisService.hasKey(RedisGlobalConstant.HASH_SMC_INFORMATION_RECEIVE_TELEMETRY)) {
                        log.info("实时遥测过境！！！！ 回放数据暂停，实时遥测{}", tcpDataMessage.getRealtimeData());
                        ThreadUtil.safeSleep(5 * 1000);
                    }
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
                    log.error(e.getMessage(), e);
                    /* 记录解析异常日志 */
                    String logInfo = String.format("%s解析遥测帧%s异常，原因：%s", satellite.getCnName(), tcpDataMessage.getMessage(), e.getMessage());
                    log.info(logInfo);
                }
            }
            return ConsumeOrderlyStatus.SUCCESS;
        });
        consumer.start();
    }
}
