package com.ht.cloud.config.rocketmq;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.annotation.PostConstruct;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyContext;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerOrderly;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.ht.cloud.bo.DataTransFileInfo;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.handle.ImageProcessor;
import com.ht.cloud.handle.ImageProcessorFactory;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;

import cn.hutool.core.util.ObjectUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * 
 * @author AA
 * @date 2021/05/19
 */
@Slf4j
@Component
public class ImageProcessorFileConsumer {

    @Autowired
    private IBSatelliteService satelliteService;
    
    @Autowired
    private IRedisService redisService;
    
    @Autowired
    private RocketMQProperties rocketMqProperties;

    private ExecutorService executor = Executors.newSingleThreadExecutor();
    
    public void start() throws Exception {
        
        DefaultMQPushConsumer consumer = new DefaultMQPushConsumer(RocketMQGlobalConstant.CONSUMER_IMAGE_PROCESSOR_FILE);
        consumer.setNamesrvAddr(rocketMqProperties.getNameServer());
        // 消费者去broker拉取消息时，一次拉取多少条
        consumer.setPullBatchSize(1024);
        // 消费线程数最小大值
        consumer.setConsumeThreadMin(1);
        // 消费线程数最大值
        consumer.setConsumeThreadMax(2);
        // 单队列并行消费允许的最大跨度取值范围
        consumer.setConsumeConcurrentlyMaxSpan(5000);
        // 是拉消息本地队列缓存消息最大数
        consumer.setPullThresholdForQueue(2500);
        consumer.subscribe(RocketMQGlobalConstant.TOPIC_IMAGE_PROCESSOR_FILE,"*");

        consumer.setMessageListener(new MessageListenerOrderly() {
            @Override
            public ConsumeOrderlyStatus consumeMessage(List<MessageExt> msgs, ConsumeOrderlyContext context) {
                for (Message msg : msgs) {
                    // 返回失败消息会自行重发
                    if (null == msg) {
                        log.info("消息体为空直接返回成功，不做处理");
                        return ConsumeOrderlyStatus.SUCCESS;
                    }
                    String msgBody = new String(msg.getBody());
                    DataTransFileInfo imageDataFile = JacksonUtil.parseObject(msgBody, DataTransFileInfo.class);
                    if(ObjectUtils.isNotEmpty(imageDataFile)) {
                        startHandle(imageDataFile);
                    }
                }
                return ConsumeOrderlyStatus.SUCCESS;
            }
        });
        consumer.start();
    }

    @PostConstruct
    public void init() throws Exception {
        start();
        log.info("DataTransmissionFileConsumer start");
    }
    
    private void startHandle(DataTransFileInfo fileInfo) {
        if(StringUtils.isEmpty(fileInfo.getSroucePath())) {
           log.error("getSroucePath 必填");
           return;
        }
        BSatellite sat =  satelliteService.getById(fileInfo.getSatelliteId());
        if(null == sat) {
            log.error("getSatelliteId 错误");
            return;
        }
        ImageProcessor util = ImageProcessorFactory.getImageProcessorUtil(sat,fileInfo.getSroucePath(),fileInfo.getOutPath());
        if(ObjectUtil.isNotEmpty(util)) {
            String redisKey = util.getRedisKey();
            if(redisService.hasKey(redisKey)) {
                log.info("{} 已添加至队列,请等待处理完成",fileInfo.getSroucePath());
                return;
            }
            redisService.set(redisKey, true);
            log.info("{}#添加至队列，等待处理",util.getFilePath());
            executor.execute(util);
        }
        
    }

}
