package com.ht.cloud.consumer.processing;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.RemovalCause;
import com.ht.cloud.cache.CacheManager;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.factory.TelemetryFrameFactory;
import com.ht.cloud.model.bo.TelemetryFrameDataMessage;
import com.ht.cloud.model.vo.FrameUnpackResult;
import com.ht.cloud.model.vo.TelemetryParseConfig;
import com.ht.cloud.telemetry.frame.BaseTelemetryFrame;
import com.ht.cloud.utils.CollectionUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerOrderly;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * @program: sat-manager-cloud
 * @description: TcpData消费类
 * @author: JiachengLai
 * @create: 2021-03-31
 **/

@Slf4j
@Order()
@Component
@ConditionalOnProperty(name = "consumer.persistence.enabled", havingValue = "true", matchIfMissing = true)
public class FrameDataMsgConsumer implements CommandLineRunner {

    @Autowired
    private RocketMQProperties properties;

    private final AtomicInteger activeTaskCount = new AtomicInteger(0);
    private final Cache<Long, Boolean> taskIdCache = Caffeine.newBuilder()
            .expireAfterWrite(10, TimeUnit.SECONDS)  // 10s后未写入过期
            .removalListener((Long key, Boolean value, RemovalCause cause) -> {
                activeTaskCount.decrementAndGet();
            })
            .build();

    @Override
    public void run(String... args) {
        // 建立测控圈次遥测数据消费者
        try {
            buildConsumer(RocketMQGlobalConstant.TOPIC_TELEMETRY_TASK_TELEMETRY_FRAME, RocketMQGlobalConstant.CONSUMER_GROUP_TELEMETRY_TASK_TELEMETRY_FRAME);
            log.info("[测控任务]遥测帧消费者[启动]...");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        // 建立CAN遥测数据消费者
        try {
            buildConsumer(RocketMQGlobalConstant.TOPIC_CAN_TELEMETRY_FRAME, RocketMQGlobalConstant.CONSUMER_GROUP_CAN_TELEMETRY_FRAME);
            log.info("[数传CAN]遥测帧消费者[启动]...");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * 创建并配置消息消费器
     * <p>
     * 该方法用于构建和配置一个 RocketMQ 消费者实例，订阅指定的主题并设置消费参数。
     * 消费者启动后会监听消息队列，并对接收到的消息进行处理。
     *
     * @param topic 消费者订阅的主题
     * @param group 消费者所属的消费组
     * @throws Exception 配置或启动消费者时可能抛出的异常
     */
    private void buildConsumer(String topic, String group) throws Exception {
        DefaultMQPushConsumer consumer = new DefaultMQPushConsumer(group);
        consumer.setNamesrvAddr(properties.getNameServer());
        consumer.setPullBatchSize(20); // consumer去broker中拉取的消费条数，[1,1024]
        consumer.setConsumeMessageBatchMaxSize(1); // 批量消费消息最大条数，[1,1024],默认1
        consumer.setConsumeThreadMin(1); // 最小消费线程数
        consumer.setConsumeThreadMax(1); // 最大消费线程数
        consumer.setPullThresholdForTopic(2000); // 拉消息本地队列缓存消息最大数
        consumer.setPullInterval(0); // 单位：毫秒，默认值为0
        consumer.subscribe(topic, "*");
        consumer.setMessageListener((MessageListenerOrderly) (list, consumeConcurrentlyContext) -> {
            for (MessageExt messageExt : list) {
                TelemetryFrameDataMessage frameDataMessage = JacksonUtil.parseObject(new String(messageExt.getBody()), TelemetryFrameDataMessage.class);
                if (frameDataMessage == null) {
                    return ConsumeOrderlyStatus.SUCCESS;
                }

                String mqMsgId = messageExt.getMsgId();
                log.info("-------------------------------------\n 正在解析MQMessageId[{}]遥测帧..", mqMsgId);

                // 校验遥测帧是否重复
                Long satelliteId = frameDataMessage.getSatelliteId();
                if (BaseTelemetryFrame.isDuplicated(satelliteId, frameDataMessage.getData())) {
                    log.info("[{}]遥测帧重复已抛弃，MQ MessageID[{}]！", CacheManager.getBSatellite(satelliteId).getCnName(), mqMsgId);
                    return ConsumeOrderlyStatus.SUCCESS;
                }

                // 根据数据类型进行不同处置
                TelemetryParseConfig parseConfig = frameDataMessage.getParseConfig();
                String messageExtTopic = messageExt.getTopic();
                if (RocketMQGlobalConstant.TOPIC_CAN_TELEMETRY_FRAME.equals(messageExtTopic)) {
                    // 打上 CAN 标记，表示当前是 CAN 数据
                    parseConfig.setCanFlag(true);
                    // 对于CAN数据进行自适应流控制
                    long activeTaskNum = this.activeTaskCount.get();
                    if (activeTaskNum > 0) {
                        long sleepTime = activeTaskNum << 1;
                        ThreadUtil.safeSleep(sleepTime);
                        log.info("CAN数据流控 - 当前过境测控任务数:{}, 休眠时间:{}ms", activeTaskCount, sleepTime);
                    }
                } else {
                    // 获取当前解析配置中的任务 ID
                    Long taskId = frameDataMessage.getParseConfig().getTelemetryPlanId();
                    // 如果任务 ID 为 null，赋值为卫星 ID，避免处理数据时出现空任务 ID
                    if (taskId == null) {
                        taskId = satelliteId;
                    }
                    // 如果任务 ID 不为空，并且缓存中没有该任务 ID，说明这是一个新的任务
                    if (taskId != null && taskIdCache.getIfPresent(taskId) == null) {
                        taskIdCache.put(taskId, Boolean.TRUE);
                        activeTaskCount.incrementAndGet();
                    }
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
                    log.error(String.format("[%s]解析遥测帧异常！MQ MessageId[%s]", CacheManager.getBSatelliteCnName(satelliteId), mqMsgId), e);
                }
            }
            return ConsumeOrderlyStatus.SUCCESS;
        });

        String tag = CollectionUtil.toList(topic.split("_")).getLast();
        String topicLabel = "msg".equals(tag) ? "CAN" : CacheManager.getBSatelliteCnName(Long.parseLong(tag)) + "星";
        log.info("[{}]遥测解析订阅创建完成...", topicLabel);
        consumer.start();
    }
}
