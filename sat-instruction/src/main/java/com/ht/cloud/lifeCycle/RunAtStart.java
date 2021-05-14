package com.ht.cloud.lifeCycle;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BInstruction;
import com.ht.cloud.service.IBInstructionService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.log4j.Log4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-07-03
 **/

@Profile("!test")
@Log4j
@Component
public class RunAtStart implements ApplicationRunner {
    @Autowired
    IBInstructionService instructionService;
    @Autowired
    IRedisService redisService;

    @Override
    public void run(ApplicationArguments args) {
        this.cacheIntruction();
    }

    /**
     * 缓存圈次 key satelliteId  HASH_SMC_INSTRUCTION_SATELLITE_ID
     */
    public void cacheIntruction() {
        List<BInstruction> list = instructionService.list();
        Map<Long, List<BInstruction>> instructionMap = list.stream().collect(Collectors.groupingBy(BInstruction::getSatelliteId));
        Map<String, String> satelliteInsMap = new HashMap<>();
        instructionMap.forEach((key, Ins) -> {
            satelliteInsMap.put(String.valueOf(key), JacksonUtil.toJsonString(Ins));
        });
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_INSTRUCTION_SATELLITE_ID, satelliteInsMap);
    }
}



