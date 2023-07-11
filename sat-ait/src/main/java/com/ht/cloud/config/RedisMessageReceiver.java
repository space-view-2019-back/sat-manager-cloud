package com.ht.cloud.config;

import com.ht.cloud.bo.RedisMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.service.IRedisService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class RedisMessageReceiver {

    @Autowired
    private IRedisService redisService;

    public void receiveMessage(RedisMessage message , String channel) {
        // 接收的topic
        log.info("channel {} 收到信息： {}" , channel,message);
        redisService.hSet(RedisGlobalConstant.STRING_AIT_DATA_STORAGE, message.getMessageId(),message);

    }


}
