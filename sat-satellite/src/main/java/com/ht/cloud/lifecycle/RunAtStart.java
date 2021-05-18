package com.ht.cloud.lifecycle;

import com.ht.cloud.service.IBTleService;
import com.ht.cloud.service.IRedisService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {
    @Autowired
    IRedisService redisService;
    @Autowired
    IBTleService tleService;

    @Override
    public void run(ApplicationArguments args) {

    }
}
