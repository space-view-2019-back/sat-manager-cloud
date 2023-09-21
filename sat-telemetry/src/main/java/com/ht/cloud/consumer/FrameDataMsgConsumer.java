package com.ht.cloud.consumer;

import com.ht.cloud.bo.HealthCheckMessageBO;
import com.ht.cloud.bo.TelemetryFrameDataMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.factory.TelemetryFrameFactory;
import com.ht.cloud.telemetry.frame.BaseTelemetryFrame;
import com.ht.cloud.utils.*;
import com.ht.cloud.vo.FrameUnpackResult;
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerOrderly;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;

/**
 * @program: sat-manager-cloud
 * @description: TcpData消费类
 * @author: JiachengLai
 * @create: 2021-03-31
 **/

@Slf4j
@Order(3)
@Component
@Profile("!testMode")
public class FrameDataMsgConsumer {

    @Value("${spring.application.name}")
    private String applicationName;

    @Autowired
    private RocketMQProperties properties;

    private DefaultMQPushConsumer normalFrameConsumer;

    private DefaultMQPushConsumer canFrameConsumer;

    private boolean canFrameConsumeSuspended = false;

    /**
     * 对消费器进行调度
     */
    public void scheduleConsumer() {
        final int interval = 5000;

        new Thread(() -> {
            while (true) {
                if (normalFrameConsumer == null || canFrameConsumer == null) {
                    ThreadUtil.safeSleep(interval);
                    continue;
                }

                try {
                    if (ServiceUtil.getRedisService().hasKey(RedisGlobalConstant.HASH_SMC_INFORMATION_RECEIVE_TELEMETRY)) {
                        if (!canFrameConsumeSuspended) {
                            log.info("实时遥测过境，CAN数据消费暂停...");
                            canFrameConsumer.suspend();
                            canFrameConsumeSuspended = true;
                        }
                    } else {
                        if (canFrameConsumeSuspended) {
                            log.info("实时遥测出境，CAN数据消费恢复...");
                            canFrameConsumer.resume();
                            canFrameConsumeSuspended = false;
                        }
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }

                ThreadUtil.safeSleep(interval);
            }
        }).start();
    }

    @PostConstruct
    public void consume() {
        if (!"sat-telemetry-consumer".equals(applicationName)) {
            log.info("当前[sat-telemetry服务]用于[参数查询]，消费线程[关闭]...");
            return;
        }

        log.info("当前[sat-telemetry服务]用于[遥测解析]，消费线程[启动]...");
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            try {
                CacheService.checkReady();
                normalFrameConsumer = buildConsumer(RocketMQGlobalConstant.TOPIC_TELEMETRY_FRAME_DATA_MSG, RocketMQGlobalConstant.CONSUMER_TELEMETRY_FRAME_DATA_MSG_GROUP);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        CachedThreadPoolSingleton.getInstance().execute(() -> {
            try {
                CacheService.checkReady();
                canFrameConsumer = buildConsumer(RocketMQGlobalConstant.TOPIC_TCP_CAN_DATA_MSG, RocketMQGlobalConstant.CONSUMER_TCP_CAN_DATA_MSG_GROUP);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        this.scheduleConsumer();
    }

    private DefaultMQPushConsumer buildConsumer(String topic, String group) throws Exception {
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
                TelemetryFrameDataMessage frameDataMessage = JacksonUtil.parseObject(new String(messageExt.getBody()), TelemetryFrameDataMessage.class);
                if (frameDataMessage == null) {
                    return ConsumeOrderlyStatus.SUCCESS;
                }

                String mqMsgId = messageExt.getMsgId();
                log.info("-------------------------------------");
                log.info("正在解析MQMessageId[{}]遥测帧..", mqMsgId);

                /* 校验遥测帧是否重复 */
                Long satelliteId = frameDataMessage.getSatelliteId();
                if (BaseTelemetryFrame.isDuplicated(satelliteId, frameDataMessage.getData())) {
                    BSatellite satellite = CacheService.getSatellite(satelliteId);
                    log.info("[{}]遥测帧重复已抛弃，MQ MessageID[{}]！", satellite.getCnName(), mqMsgId);
                    return ConsumeOrderlyStatus.SUCCESS;
                }

                /* 实时遥测过境时自动暂停CAN数据解析 */
                TelemetryParseConfig parseConfig = frameDataMessage.getParseConfig();
                if (RocketMQGlobalConstant.TOPIC_TCP_CAN_DATA_MSG.equals(messageExt.getTopic())) {
                    parseConfig.setCanFlag(true);
                }

                try {
                    BaseTelemetryFrame frameHandler = TelemetryFrameFactory.makeTelemetryFrame(frameDataMessage);
                    /* 遥测帧解析 */
                    FrameUnpackResult frameUnpackResult = frameHandler.unpack();
                    /* 遥测数据健康判读 */
                    if (parseConfig.getSendToHealthCheckQueue() && frameUnpackResult != null) {
                        sendHealthCheckMessage(frameHandler.makeHealthCheckMessageBO(frameUnpackResult));
                    }
                } catch (Exception e) {
                    log.error(String.format("[%s]解析遥测帧异常！MQ MessageId[%s]", CacheService.getSatellite(satelliteId).getCnName(), mqMsgId), e);
                }
            }
            return ConsumeOrderlyStatus.SUCCESS;
        });
        consumer.start();
        return consumer;
    }

    /**
     * 发送健康判读消息
     *
     * @param frameMessage 用于健康判读的参数/遥测帧消息
     */
    public static void sendHealthCheckMessage(HealthCheckMessageBO frameMessage) {
        TimerUtil.begin("发送健康判读消息");
        ServiceUtil.getRocketMQService().syncSendOrderly(RocketMQGlobalConstant.TOPIC_PARAM_DATA_HEALTH_MSG + frameMessage.getSatelliteId(), frameMessage);
        TimerUtil.finish("发送健康判读消息");
    }
}
