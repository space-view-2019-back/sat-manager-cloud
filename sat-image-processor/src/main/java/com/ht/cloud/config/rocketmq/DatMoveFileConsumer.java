package com.ht.cloud.config.rocketmq;

import java.io.File;
import java.io.IOException;
import java.util.List;

import javax.annotation.PostConstruct;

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

import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BFileHistory;
import com.ht.cloud.entity.BFtpConfig;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.service.IBFileHistoryService;
import com.ht.cloud.service.IBFtpConfigService;
import com.ht.cloud.service.IBStationService;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.ftp.Ftp;
import lombok.extern.slf4j.Slf4j;

/**
 * 
 * @author AA
 * @date 2021/05/19
 */
@Slf4j
@Component
public class DatMoveFileConsumer {

    @Autowired
    private IBFtpConfigService ftpConfigService;
    
    @Autowired
    private IBFileHistoryService fileHistoryService;
    
    @Autowired
    private IBStationService stationService;
    
    @Autowired
    private RocketMQProperties rocketMqProperties;

    public void start() throws Exception {
        
        DefaultMQPushConsumer consumer = new DefaultMQPushConsumer(RocketMQGlobalConstant.CONSUMER_MOVE_DAT_FILE);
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
        consumer.subscribe(RocketMQGlobalConstant.TOPIC_MOVE_DAT_FILE,"*");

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
                    if(StringUtils.isNotBlank(msgBody)) {
                        BFileHistory history =  fileHistoryService.getById(Long.valueOf(msgBody));
                        if(ObjectUtil.isNotEmpty(history)) {
                            BFtpConfig ftpConfig =  ftpConfigService.getById(history.getFtpId());
                            if(ObjectUtil.isNotEmpty(ftpConfig)) {
                                Ftp ftp = new Ftp(ftpConfig.getHost(), ftpConfig.getPort(), ftpConfig.getFtpUser(), ftpConfig.getFtpPwd());
                                ftp.getClient().enterLocalPassiveMode();
                                handleDataTransCopy(ftp, ftpConfig, history);
                            }
                        }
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
        log.info("DatMoveFileConsumer start");
    }
    
    private void handleDataTransCopy(Ftp ftp,BFtpConfig ftpConfig, BFileHistory ety) {
        String filePath = ftpConfig.getUploadPath() + File.separator+ ety.getFileName();
        if(ftp.existFile(filePath)) {
            String copyPath = ftpConfig.getCopyPath();
            log.info("{} 移动文件至>>> {} ",ety.getFileName(),copyPath);
            String[] fileNameArray =  ety.getFileName().split("_");
            List<BStation> satList =  stationService.lambdaQuery().eq(BStation::getBitMark,fileNameArray[1]).list();
            if(CollectionUtil.isEmpty(satList)) {
                log.error("{} 地面站标识错误!!",fileNameArray[1]);
                return;
            }
            ftp.cd(ftpConfig.getUploadPath());
            //"XMU_2022_01_24_13_14_48_JH"
            String fileName = String.format( "XMU_%s_%s_%s_%s_%s_%s_%s.dat", 
                fileNameArray[3].substring(0, 4),
                fileNameArray[3].substring(4, 6),
                fileNameArray[3].substring(6, 8),
                fileNameArray[4].substring(0, 2),
                fileNameArray[4].substring(2, 4),
                fileNameArray[3].substring(4, 6),
                satList.get(0).getEnName());
            try {
                ftp.getClient().rename(ety.getFileName(), copyPath+File.separator+fileName);
            } catch (IOException e) {
                 log.error("移动失败>>> ",e);
            }
            log.info("{} 移动并重命名为 {} ",ety.getFileName(), fileName);
        }else {
            log.info("{} 文件不存在。。 ",filePath);
        } 
    }

}
