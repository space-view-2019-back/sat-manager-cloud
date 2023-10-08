package com.ht.cloud.rocketmq;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.controller.DataTransmissionController;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.ChannelDatPushInfo;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.utils.*;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerOrderly;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.File;

/**
 * @program: sat-manager-cloud
 * @description: 数传数据接收
 * @author: JiachengLai
 * @create: 2022-05-30
 **/
@Slf4j
@Component
public class ChannelDataMsgConsumer {

    @Autowired
    private RocketMQProperties properties;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private DataTransmissionController dataTransmissionController;

    @PostConstruct
    public void init() {
        /* 获取已启用的卫星id与已有数传配置的卫星取交集 */
//        List<BSatellite> satellites = this.satelliteService
//                .lambdaQuery()
//                .isNotNull(BSatellite::getDatNotifyUrl)
//                .eq(BSatellite::getStatus,Boolean.TRUE)
//                .list();
        /* 创建卫星topic订阅 */
//        satellites.forEach(satellite -> {
//            CachedThreadPoolSingleton.getInstance().execute(() -> {
//                try {
//                    makeConsumer(satellite);
//                } catch (Exception e) {
//                    log.error(satellite.getCnName() + "虚拟信道Consumer创建失败！", e);
//                }
//            });
//        });
    }

    public void makeConsumer(BSatellite satellite) throws Exception {
        DefaultMQPushConsumer consumer = new DefaultMQPushConsumer(RocketMQGlobalConstant.CONSUMER_CHANNEL_DATA_MSG_GROUP.concat(String.valueOf(satellite.getId())));
        consumer.setNamesrvAddr(properties.getNameServer());
        consumer.setPullBatchSize(1024);
        consumer.setConsumeMessageBatchMaxSize(1);
        consumer.setConsumeThreadMin(1);
        consumer.setConsumeThreadMax(1);
        consumer.subscribe(RocketMQGlobalConstant.TOPIC_CHANNEL_DATA_MSG.concat(String.valueOf(satellite.getId())), "*");
        consumer.setMessageListener((MessageListenerOrderly) (msgList, context) -> {
            for (Message msg : msgList) {
                /* 消息体为空直接返账 */
                if (ObjectUtil.isNull(msg)) {
                    return ConsumeOrderlyStatus.SUCCESS;
                }
                ChannelDatPushInfo pushInfo = JacksonUtil.parseObject(new String(msg.getBody()), ChannelDatPushInfo.class);
                /* 处理数传消息 */
                CachedThreadPoolSingleton.getInstance().execute(() -> {
                    handleMessage(pushInfo);
                });
            }
            return ConsumeOrderlyStatus.SUCCESS;
        });
        log.info("启动{}虚拟信道处理器》》》", satellite.getCnName());
        consumer.start();
    }

    /**
     * 处理数传消息
     */
    public void handleMessage(ChannelDatPushInfo pushInfo) {
        // 文件下载
        String outputFolderPath = String.format(CacheUtil.getEnum23Value("DataTransmissionOutputFolderPath"), pushInfo.getSatelliteName(), DateUtil.format(pushInfo.getTime(), "yyyyMMdd"));
        File outputFolder = new File(outputFolderPath);
        if (!outputFolder.exists()) {
            outputFolder.mkdirs();
        }
        pushInfo.getPushPathList().forEach(url -> {
            log.info("开始下载》》》 {}", url);
            HttpUtil.downloadFile(url, new File(outputFolderPath + FileUtil.getName(url)));
        });
        log.info("下载完成，调用虚拟信道处理服务");
        dataTransmissionController.changeNameAndNotify(pushInfo.getSatelliteId(), pushInfo.getTaskId());
    }


}
