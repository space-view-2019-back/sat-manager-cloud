package com.ht.cloud.lifecycle;

import cn.hutool.extra.spring.SpringUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.entity.BInstruction;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.InstructionAddStatusEnum;
import com.ht.cloud.service.IBInstructionService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISUserService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-07-03
 **/

@Profile("!test")
@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {
    @Autowired
    IBInstructionService instructionService;
    @Autowired
    IRedisService redisService;
    @Autowired
    ISUserService userService;

    @Override
    public void run(ApplicationArguments args) {
        this.cacheInstructionIdBInstructionMap();
        this.initSystemUser();
        SpringUtil.getBean("sat-telemetry");
    }

    private void initSystemUser() {
        ServiceUtil.util.setSystemUser(userService.lambdaQuery().eq(SUser::getUsername,"system").last(SystemGlobalConstant.LAST_ONE).one());
        log.info("初始化系统用户{}",ServiceUtil.util.getSystemUser().getUsername());
    }

    /**
     * 缓存圈次 key satelliteId  HASH_SMC_INSTRUCTION_SATELLITE_ID
     */
//    public void cacheSatelliteIdInstruction() {
//        List<BInstruction> list = instructionService.list();
//        Map<Long, List<BInstruction>> instructionMap = list.stream().collect(Collectors.groupingBy(BInstruction::getSatelliteId));
//        Map<String, String> satelliteInsMap = new HashMap<>();
//        instructionMap.forEach((key, Ins) -> {
//            satelliteInsMap.put(String.valueOf(key), JacksonUtil.toJsonString(Ins));
//        });
//        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_INSTRUCTION_SATELLITE_ID, satelliteInsMap);
//    }

    /**
     * 缓存key-instructionId,value-BInstruction的Map
     */
    public void cacheInstructionIdBInstructionMap() {
        Map<String, String> IdBInstructionMap = instructionService.lambdaQuery().eq(BInstruction::getStatus, InstructionAddStatusEnum.APPLY_SUCCESS)
                .eq(BInstruction::getIsDisable,false).list().stream().collect(Collectors.toMap(e -> e.getId().toString(), e -> JacksonUtil.toJsonString(e)));
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_INSTRUCTION_INSTRUCTIONID_BINSTRUCTION, IdBInstructionMap);
    }
}



