package com.ht.cloud.rocketmq;

import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.controller.CheckController;
import com.ht.cloud.entity.BParamData;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

/**
 * @program: sat-manager-cloud
 * @description: BParamData健康判读数据消费类
 * @author: JiachengLai
 * @create: 2021-03-31
 **/

@Slf4j
@Component
@RocketMQMessageListener(consumerGroup = RocketMQGlobalConstant.CONSUMER_PARAM_DATA_HEALTH_MSG_GROUP, topic = RocketMQGlobalConstant.TOPIC_PARAM_DATA_HEALTH_MSG)
public class ParamDataHealthMsgConsumer implements RocketMQListener<BParamData> {
    @Override
    public void onMessage(BParamData paramData) {
        // 接收到消息后进行健康状态判读
        try {
            new CheckController().healthCheck(paramData);
        } catch (Exception e) {
            log.info("参数健康状态判读失败",e);
        }
    }
}