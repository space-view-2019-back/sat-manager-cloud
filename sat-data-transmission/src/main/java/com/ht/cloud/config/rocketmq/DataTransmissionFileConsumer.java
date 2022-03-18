package com.ht.cloud.config.rocketmq;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

import javax.annotation.PostConstruct;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyContext;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerOrderly;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.DataTransFileInfo;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.controller.DataTransmissionController;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.service.feign.SatInformationService;
import com.ht.cloud.utils.JacksonUtil;

import cn.hutool.core.io.FileUtil;
import cn.hutool.extra.pinyin.PinyinUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * 
 * @author AA
 * @date 2021/05/19
 */
@Slf4j
@Component
public class DataTransmissionFileConsumer {

    @Autowired
    public DataTransmissionController dataTransmissionController;
    
    @Autowired
    public RocketMQService rocketMQService;
    
    @Autowired
    public  SatInformationService satInformationService;
    
    @Autowired
    private RocketMQProperties rocketMqProperties;
    
    public void start() throws Exception {
        
        DefaultMQPushConsumer consumer = new DefaultMQPushConsumer(RocketMQGlobalConstant.CONSUMER_DATA_TRANS_FILE);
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

        consumer.subscribe(RocketMQGlobalConstant.TOPIC_DATA_TRANS_FILE,"*");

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
                    DataTransFileInfo transFileInfo = JacksonUtil.parseObject(msgBody, DataTransFileInfo.class);
                    if(ObjectUtils.isNotEmpty(transFileInfo)) {
                        CachedThreadPoolSingleton.getInstance().execute(()->{
                            log.info("{} 开始处理 {}",transFileInfo.getSatelliteId(),transFileInfo.getSroucePath());
                            CommonResponse<Object> handleRet = dataTransmissionController.handleDataTransmissionFile(transFileInfo.getSatelliteId(), null, transFileInfo.getSroucePath(), transFileInfo.getOutPath());
                            log.info("{} 完成处理 {}",transFileInfo.getSatelliteId(),transFileInfo.getSroucePath());
                            if(handleRet.isStatus()) {
                                Map<String,Object> retMap = JacksonUtil.parseObject(handleRet.getInfo().toString(),new TypeReference<Map<String,Object>>(){});
                                String taskId = retMap.get("dataId").toString();
                                CachedThreadPoolSingleton.getInstance().execute(()->{
                                    satInformationService.dataTransmissionEndNotify(Long.valueOf(taskId));
                                });
                                //相机数据
                                List<String> imageDataFileList =  FileUtil.listFileNames(transFileInfo.getOutPath()).stream().filter(fileInfo -> fileInfo.indexOf("载荷") > -1).collect(Collectors.toList());
                                imageDataFileList.forEach(fileName->{
                                    String filePath = transFileInfo.getOutPath()+File.separator+fileName;
                                    if(FileUtil.size(new File(filePath)) > 0) {
                                        log.info("{} 推送至MQ {}",transFileInfo.getSatelliteId(),filePath);
                                        String subPath = fileName.substring(0, fileName.length()-4);
                                        subPath = PinyinUtil.getPinyin(subPath,"_");
                                        DataTransFileInfo pushInfo = new DataTransFileInfo(transFileInfo.getSatelliteId(),filePath,fileName,transFileInfo.getOutPath()+subPath,taskId);
                                        pushInfo.setDownloadPath(transFileInfo.getDownloadPath());
                                        pushInfo.setStation(retMap.get("station").toString());
                                        rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_IMAGE_PROCESSOR_FILE, pushInfo);
                                    }else {
                                        log.info("{} #{}文件大小为0，跳过",transFileInfo.getSatelliteId(),filePath);
                                    }
                                });
                                notifyMoveDat(transFileInfo.getDataId());
                            }
                        
                        });
                    }
                }
                return ConsumeOrderlyStatus.SUCCESS;
            }

            private void notifyMoveDat(Long dataId) {
                if(ObjectUtils.isNotEmpty(dataId)) {
                    log.info("通知移动Dat {}",dataId);
                    rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_MOVE_DAT_FILE, dataId.toString());
                }
            }
        });
        consumer.start();
    }

    @PostConstruct
    public void init() throws Exception {
        start();
        log.info("DataTransmissionFileConsumer start");
    }

}
