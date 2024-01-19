package com.ht.cloud.consumer;

import com.ht.cloud.cache.CacheManager;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.factory.TelemetryFrameFactory;
import com.ht.cloud.model.bo.TelemetryFrameDataMessage;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.vo.FrameUnpackResult;
import com.ht.cloud.model.vo.TelemetryParseConfig;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.telemetry.frame.BaseTelemetryFrame;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerOrderly;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description: TcpData消费类
 * @author: JiachengLai
 * @create: 2021-03-31
 **/

@Slf4j
@Order(999)
@Component
@Profile("!testMode")
public class FrameDataMsgConsumer implements CommandLineRunner {

    @Value("${spring.application.name}")
    private String applicationName;

    @Autowired
    private RocketMQProperties properties;

    @Autowired
    private IRedisService redisService;

    private DefaultMQPushConsumer canFrameConsumer;

    @Autowired
    private IBSatelliteService satelliteService;

    private boolean canFrameConsumeSuspended = false;

    @Override
    public void run(String... args) throws Exception {
        if (CacheManager.isParamQuery(applicationName)) {
            log.info("当前[sat-telemetry服务]用于[参数查询]，消费线程[关闭]...");
            return;
        }
        log.info("当前[sat-telemetry服务]用于[遥测解析]，消费线程[启动]...");

        List<BSatellite> satelliteList = satelliteService.lambdaQuery().eq(BSatellite::getStatus, true).list();
        satelliteList.forEach(satellite -> {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                try {
                    String satelliteId = satellite.getId().toString();
                    buildConsumer(RocketMQGlobalConstant.TOPIC_TELEMETRY_FRAME_DATA_MSG.concat(satelliteId), RocketMQGlobalConstant.CONSUMER_TELEMETRY_FRAME_DATA_MSG_GROUP.concat(satelliteId));
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
        });

        CachedThreadPoolSingleton.getInstance().execute(() -> {
            try {
                canFrameConsumer = buildConsumer(RocketMQGlobalConstant.TOPIC_TCP_CAN_DATA_MSG, RocketMQGlobalConstant.CONSUMER_TCP_CAN_DATA_MSG_GROUP);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        this.scheduleConsumer();
    }

    /**
     * 对消费器进行调度
     */
    public void scheduleConsumer() {
        final int interval = 5000;

        new Thread(() -> {
            while (true) {
                if (canFrameConsumer == null) {
                    ThreadUtil.safeSleep(interval);
                    continue;
                }

                try {
                    if (redisService.hasKey(RedisGlobalConstant.HASH_SMC_INFORMATION_RECEIVE_TELEMETRY)) {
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
                    BSatellite satellite = CacheManager.getSatellite(satelliteId);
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
                        HealthCheckConsumer.consume(frameHandler.makeHealthCheckMessageBO(frameUnpackResult));
                    }
                } catch (Exception e) {
                    log.error(String.format("[%s]解析遥测帧异常！MQ MessageId[%s]", CacheManager.getSatellite(satelliteId).getCnName(), mqMsgId), e);
                }
            }
            return ConsumeOrderlyStatus.SUCCESS;
        });
        log.info(" 遥测解析订阅创建 {}", topic);
        consumer.start();
        return consumer;
    }
}
