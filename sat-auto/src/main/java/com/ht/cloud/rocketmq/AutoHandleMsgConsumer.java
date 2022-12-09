package com.ht.cloud.rocketmq;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.AutoHandleInfo;
import com.ht.cloud.bo.AutoHandleMessage;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.IWatchRuleTransService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.service.feign.SatInstructionFeignService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerOrderly;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.autoconfigure.RocketMQProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;


@Slf4j
@Component
@Order(2)
public class AutoHandleMsgConsumer implements ApplicationRunner {

    @Autowired
    private RocketMQProperties properties;

    @Autowired
    private IRedisService redisService;

    @Autowired
    public SatInstructionFeignService satInstructionFeignService;

    @Autowired
    private RocketMQService rocketMQService;

    @Override
    public void run(ApplicationArguments args) {
        try {
            this.startConsumer();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }


    public void startConsumer() throws Exception {
        DefaultMQPushConsumer consumer = new DefaultMQPushConsumer(RocketMQGlobalConstant.CONSUMER_AUTO_MESSAGE_MSG_GROUP);
        consumer.setNamesrvAddr(properties.getNameServer());
        consumer.setPullBatchSize(1024); // consumer去broker中拉取的消费条数，[1,1024]
        consumer.setConsumeMessageBatchMaxSize(1); // 批量消费消息最大条数，[1,1024],默认1
        consumer.setConsumeThreadMin(1); // 最小消费线程数
        consumer.setConsumeThreadMax(1); // 最大消费线程数
        consumer.setConsumeConcurrentlyMaxSpan(5000); // 单队列并行消费允许的最大跨度
        consumer.setPullThresholdForTopic(3000); // 拉消息本地队列缓存消息最大数
        consumer.subscribe(RocketMQGlobalConstant.TOPIC_AUTO_MESSAGE_MSG, "*");
        consumer.setMessageListener((MessageListenerOrderly) (msgs, consumeConcurrentlyContext) -> {
            ConsumeOrderlyStatus status;
            try {
                status = this.consume(msgs);
            } catch (Exception e) {
                status = ConsumeOrderlyStatus.SUCCESS;
                log.error("自动处置消费启动失败！", e);
            }
            return status;
        });
        log.info("自动处置消费启动成功！");
        consumer.start();
    }

    /**
     * 消息消费
     */
    public ConsumeOrderlyStatus consume(List<MessageExt> msgs) {
        if (CollectionUtil.isEmpty(msgs)) {
            return ConsumeOrderlyStatus.SUCCESS;
        }
        try {
            String message = new String(msgs.get(0).getBody());
            log.info("message===>>>{}",message);
            AutoHandleMessage autoHandleMessage = JacksonUtil.parseObject(message, AutoHandleMessage.class);
            /* 处理消息体 */
            this.handleMessage(autoHandleMessage);
        } catch (Exception e) {
            log.error("处置失败",e);
            throw new RuntimeException("参数健康判读消息体反序列化失败！");
        }
        return ConsumeOrderlyStatus.SUCCESS;
    }


    public void handleMessage(AutoHandleMessage healthCheckMessage) throws Exception {
        List<AutoHandleInfo> autoHandleInfoList  = JacksonUtil.parseObject(healthCheckMessage.getHandleConfig(), new TypeReference<List<AutoHandleInfo>>() {
        });
        autoHandleInfoList.forEach(item->{
            if(item.isSelected()){
                switch (item.getTitle()){
                    case "钉钉报警":
                        dingWarn(item,healthCheckMessage);
                        break;
                    case "暂停指令队列":
                        suspendQueue(healthCheckMessage);
                        break;
                    case "自动处置":
                        initErrorQueue(healthCheckMessage);
                        break;
                    default:break;
                }
            }
        });
    }

    private void initErrorQueue(AutoHandleMessage healthCheckMessage) {
        log.info("sat-auto initErrorQueue {} ",healthCheckMessage.getHandleId());
        satInstructionFeignService.instructionQueue(healthCheckMessage.getHandleId());
    }

    private void suspendQueue( AutoHandleMessage healthCheckMessage) {
        log.info("sat-auto suspendQueue {} ",healthCheckMessage.getSatelliteId());
        satInstructionFeignService.suspendBySatellite(healthCheckMessage.getSatelliteId());
    }

    private void dingWarn(AutoHandleInfo item, AutoHandleMessage healthCheckMessage) {
       Object satObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, healthCheckMessage.getSatelliteId().toString());
       BSatellite satellite = JacksonUtil.parseObject(satObj.toString(),BSatellite.class);
       String message = item.getChildren().getJSONObject(0).getString("message");
       String mobileList = item.getChildren().getJSONObject(0).getString("persons");
       if(StrUtil.isEmpty(message)){
           message = healthCheckMessage.getErrorMsg();
       }
       DingTalkMessage dingTalkMessage = new DingTalkMessage(satellite.getId(), satellite.getCnName(), message,
                DingTalkLogEnum.PARAM_ERROR.getValue());
        if(StrUtil.isNotEmpty(mobileList)){
            dingTalkMessage.setMobileList(Arrays.asList(mobileList.split(",")));
        }
       rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(satellite.getId())),dingTalkMessage);
    }


    /**
     * 根据卫星对象，消息内容，手机号生成钉钉对象
     *
     * @param satellite 卫星对象
     * @param message   消息内容
     * @return 钉钉对象
     */
    private DingTalkMessage transToDingTalkMessage(BSatellite satellite, String message,List<String> mobileList) {
        DingTalkMessage msg = new DingTalkMessage(satellite.getId(), satellite.getCnName(), message,
                DingTalkLogEnum.PARAM_ERROR.getValue());
        return msg;
    }
}